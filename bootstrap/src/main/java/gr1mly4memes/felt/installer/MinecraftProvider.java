package gr1mly4memes.felt.installer;

import com.google.gson.Gson;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.jar.JarFile;
import java.util.zip.ZipInputStream;

public class MinecraftProvider {
    static InstallInfo readInstallInfo() throws IOException {
        try (var stream = MinecraftProvider.class.getResourceAsStream("/META-INF/installer.json")) {
            if (stream == null) {
                throw new IOException("Missing META-INF/installer.json");
            }
            return new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), InstallInfo.class);
        }
    }

    public static List<Path> modInstall(Consumer<String> logger) throws Throwable {
        InstallInfo info = readInstallInfo();
        download(checkMaven(withoutSource(info.libraries)), logger);
        return info.libraries.keySet().stream().map(coordinate -> Path.of("libraries", Util.mavenToPath(coordinate))).toList();
    }

    static void download(List<Supplier<Path>> tasks, Consumer<String> logger) {
        if (tasks.isEmpty()) {
            return;
        }
        logger.accept("Downloading missing or invalid libraries ...");
        var progress = new DownloadProgress(tasks.size());
        try (var pool = Executors.newFixedThreadPool(Math.min(8, tasks.size()))) {
            var downloads = tasks.stream()
                .map(task -> CompletableFuture.runAsync(() -> {
                    task.get();
                    progress.complete();
                }, pool))
                .toArray(CompletableFuture<?>[]::new);
            CompletableFuture.allOf(downloads).join();
            progress.finish();
        }
    }

    static Map<String, Map.Entry<String, String>> withoutSource(Map<String, String> hashes) {
        var dependencies = new LinkedHashMap<String, Map.Entry<String, String>>();
        hashes.forEach((coordinate, hash) -> dependencies.put(coordinate, new AbstractMap.SimpleImmutableEntry<>(hash, null)));
        return dependencies;
    }

    static List<Supplier<Path>> checkMaven(Map<String, Map.Entry<String, String>> dependencies) {
        List<Supplier<Path>> missing = new ArrayList<>();
        dependencies.forEach((coordinate, artifact) -> {
            Path path = Path.of("libraries", Util.mavenToPath(coordinate));
            if (!Util.matchesHash(path, artifact.getKey())) {
                missing.add(new MavenDownloader(Mirrors.getMavenRepo(), coordinate,
                    path.toString(), artifact.getKey(), artifact.getValue()));
            }
        });
        return missing;
    }

    static boolean isServerBundle(Path path, String version) {
        if (!Files.isRegularFile(path)) {
            return false;
        }

        String serverEntry = "META-INF/versions/" + version + "/server-" + version + ".jar";
        try (var archive = new JarFile(path.toFile());
             var bundle = new ZipInputStream(Files.newInputStream(path))) {
            if (archive.getJarEntry(serverEntry) == null || archive.getJarEntry("META-INF/libraries.list") == null) {
                return false;
            }
            while (bundle.getNextEntry() != null) {
                // Reading every entry checks the ZIP's CRCs, including the nested server JAR.
                bundle.transferTo(OutputStream.nullOutputStream());
            }
            return true;
        } catch (IOException corrupt) {
            return false;
        }
    }

    static Path downloadServer(String version, Path path, Consumer<String> logger) {
        logger.accept("Downloading Minecraft " + version + " manifest...");
        var failure = new IOException("Could not download Minecraft server " + version);
        for (var mirror : Mirrors.getVersionManifest()) {
            try (var stream = FileDownloader.read(mirror.getValue())) {
                var manifest = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                for (var entry : manifest.getAsJsonArray("versions")) {
                    var release = entry.getAsJsonObject();
                    if (!version.equals(release.get("id").getAsString())) {
                        continue;
                    }
                    try (var versionStream = FileDownloader.read(release.get("url").getAsString())) {
                        var info = JsonParser.parseReader(new InputStreamReader(versionStream, StandardCharsets.UTF_8)).getAsJsonObject();
                        var server = info.getAsJsonObject("downloads").getAsJsonObject("server");
                        String official = server.get("url").getAsString();
                        String hash = server.get("sha1").getAsString();
                        String preferred = Mirrors.mapMojangMirror(official, mirror.getKey());
                        try {
                            return new FileDownloader(preferred, path.toString(), hash).get();
                        } catch (UncheckedIOException downloadFailure) {
                            failure.addSuppressed(downloadFailure);
                            if (!preferred.equals(official)) {
                                return new FileDownloader(official, path.toString(), hash).get();
                            }
                        }
                    }
                    break;
                }
            } catch (IOException | RuntimeException attemptFailure) {
                failure.addSuppressed(attemptFailure);
            }
        }
        throw new UncheckedIOException(failure);
    }
}
