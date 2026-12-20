package gr1mly4memes.felt.installer;

import com.google.gson.JsonParser;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.function.Supplier;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.stream.Collectors;

public class FabricInstaller {

    public static Map.Entry<String, List<Path>> applicationInstall() throws Exception {
        InstallInfo info = MinecraftProvider.readInstallInfo();
        String loader = "net.fabricmc:fabric-loader:" + info.installer.fabricLoader;
        Path loaderPath = Path.of("libraries", Util.mavenToPath(loader));
        if (!Util.matchesHash(loaderPath, info.installer.fabricLoaderHash)) {
            MinecraftProvider.download(List.of(new MavenDownloader(Mirrors.getMavenRepo(), loader,
                loaderPath.toString(), info.installer.fabricLoaderHash)), System.out::println);
        }

        var loaderDeps = fabricDeps(loaderPath);
        var dependencies = MinecraftProvider.withoutSource(runtimeDeps(info));
        dependencies.putAll(loaderDeps);
        List<Supplier<Path>> missing = MinecraftProvider.checkMaven(dependencies);

        String version = info.installer.minecraft;
        Path server = Path.of("libraries", "net", "minecraft", "server", version, "server-" + version + ".jar");
        if (!MinecraftProvider.isServerBundle(server, version)) {
            missing.add(() -> MinecraftProvider.downloadServer(version, server, System.out::println));
        }
        MinecraftProvider.download(missing, System.out::println);
        return classpath(info, loaderPath, server, loaderDeps);
    }

    private static final Set<String> BUILTIN_MODS = Set.of(
        "net.fabricmc.fabric-api:fabric-api:"
    );

    private static Map<String, String> runtimeDeps(InstallInfo info) {
        var deps = info.fabricDeps();
        // Fabric's 26.1.2 intermediary jar contains only the tiny header and the
        // 0.0.0 intermediary in loader metadata is a sentinel, not a runtime jar.
        if ("26.1.2".equals(info.installer.minecraft)) {
            deps.keySet().removeIf(it -> it.startsWith("net.fabricmc:intermediary:"));
        }
        return deps;
    }

    private static Map.Entry<String, List<Path>> classpath(InstallInfo info, Path loaderPath, Path server,
            Map<String, Map.Entry<String, String>> loaderDeps) throws IOException {
        System.setProperty("fabric.gameJarPath", server.toAbsolutePath().toString());
        var loaderModules = loaderDeps.keySet().stream()
            .map(it -> it.substring(0, it.lastIndexOf(':'))).collect(Collectors.toSet());
        var gameLibs = runtimeDeps(info).keySet().stream()
            .filter(it -> !loaderModules.contains(it.substring(0, it.lastIndexOf(':'))))
            .filter(it -> BUILTIN_MODS.stream().noneMatch(it::startsWith))
            .map(it -> "libraries/" + Util.mavenToPath(it)).collect(Collectors.joining(File.pathSeparator));
        System.setProperty("felt.fabric.classpath", gameLibs);
        var builtinMods = runtimeDeps(info).keySet().stream()
            .filter(it -> BUILTIN_MODS.stream().anyMatch(it::startsWith))
            .map(it -> "libraries/" + Util.mavenToPath(it)).collect(Collectors.joining(File.pathSeparator));
        System.setProperty("felt.fabric.builtinMods", builtinMods);
        var libs = new ArrayList<Path>();
        loaderDeps.keySet().stream().map(it -> Paths.get("libraries", Util.mavenToPath(it))).forEach(libs::add);

        libs.add(loaderPath);
        try (var file = new JarFile(loaderPath.toFile())) {
            var mainClass = file.getManifest().getMainAttributes().getValue(Attributes.Name.MAIN_CLASS);
            return Map.entry(mainClass, libs);
        }
    }

    private static Map<String, Map.Entry<String, String>> fabricDeps(Path fabricLoader) throws Exception {
        var ret = new LinkedHashMap<String, Map.Entry<String, String>>();
        try (var file = new JarFile(fabricLoader.toFile())) {
            var entry = file.getJarEntry("fabric-installer.json");
            if (entry == null) {
                throw new IOException("Missing fabric-installer.json in " + fabricLoader);
            }
            try (var stream = file.getInputStream(entry)) {
                var libraries = JsonParser.parseReader(new InputStreamReader(stream)).getAsJsonObject().getAsJsonObject("libraries");
                for (var block : List.of(libraries.getAsJsonArray("common"), libraries.getAsJsonArray("server"))) {
                    for (var element : block) {
                        var obj = element.getAsJsonObject();
                        var name = obj.get("name").getAsString();
                        var url = obj.get("url").getAsString() + Util.mavenToPath(name);
                        var hash = obj.get("sha1").getAsString();
                        ret.put(name, new AbstractMap.SimpleImmutableEntry<>(hash, url));
                    }
                }
            }
        }
        return ret;
    }

}
