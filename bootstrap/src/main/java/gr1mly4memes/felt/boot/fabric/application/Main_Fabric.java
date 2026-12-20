package gr1mly4memes.felt.boot.fabric.application;

import java.io.PrintStream;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

public class Main_Fabric {

    public static void main(String[] args) throws Throwable {
        System.setProperty("fabric.skipMcProvider", "true");
        try {
            var install = fabricInstall();
            var ours = Main_Fabric.class.getProtectionDomain().getCodeSource().getLocation();
            var classloader = new URLClassLoader(Stream.concat(Stream.of(ours), install.getValue().stream().map(it -> {
                try {
                    return it.toUri().toURL();
                } catch (MalformedURLException e) {
                    throw new RuntimeException(e);
                }
            })).toArray(URL[]::new), ClassLoader.getPlatformClassLoader());
            Thread.currentThread().setContextClassLoader(classloader);
            var cl = Class.forName(install.getKey(), false, classloader);
            var handle = MethodHandles.lookup().findStatic(cl, "main", MethodType.methodType(void.class, String[].class));
            var output = new BundlerOutput();
            System.setOut(output);
            try {
                handle.invoke((Object) args);
            } finally {
                output.restore();
            }
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("Fail to launch Felt.");
            System.exit(-1);
        }
    }

    private static final class BundlerOutput extends PrintStream {
        private static final String UNPACK = "Unpacking %s (%s:%s) to %s%n";
        private static final String CAPTURE = "Starting net.fabricmc.loader.impl.game.minecraft.BundlerClassPathCapture";

        private final PrintStream original;
        // Fabric invokes the bundler on this thread before the server starts.
        private final Thread launchThread = Thread.currentThread();
        private boolean reported;

        private BundlerOutput() {
            this(System.out);
        }

        private BundlerOutput(PrintStream original) {
            super(original, true, original.charset());
            this.original = original;
        }

        @Override
        public PrintStream printf(String format, Object... args) {
            if (Thread.currentThread() == this.launchThread && UNPACK.equals(format)) {
                if (!this.reported) {
                    this.reported = true;
                    this.original.println("Unpacking Minecraft server files...");
                }
                return this;
            }
            return super.printf(format, args);
        }

        @Override
        public void println(String line) {
            if (Thread.currentThread() == this.launchThread && CAPTURE.equals(line)) {
                restore();
                this.original.println(line);
            } else {
                super.println(line);
            }
        }

        private void restore() {
            if (System.out == this) {
                System.setOut(this.original);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static Map.Entry<String, List<Path>> fabricInstall() throws Throwable {
        var path = Paths.get(".felt", "gson.jar");
        if (!Files.exists(path)) {
            Files.createDirectories(path.getParent());
            Files.copy(Objects.requireNonNull(Main_Fabric.class.getResourceAsStream("/gson.jar")), path);
        }
        try (var loader = new URLClassLoader(new URL[]{path.toUri().toURL(), Main_Fabric.class.getProtectionDomain().getCodeSource().getLocation()}, ClassLoader.getPlatformClassLoader())) {
            var cl = loader.loadClass("gr1mly4memes.felt.installer.FabricInstaller");
            var handle = MethodHandles.lookup().findStatic(cl, "applicationInstall", MethodType.methodType(Map.Entry.class));
            return (Map.Entry<String, List<Path>>) handle.invoke();
        }
    }
}
