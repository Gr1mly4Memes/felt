package gr1mly4memes.felt.installer;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Supplier;

public record FileDownloader(String url, String target, String hash) implements Supplier<Path> {

    @Override
    public Path get() {
        Path path = Path.of(target);
        if (Util.matchesHash(path, hash)) {
            return path;
        }
        try {
            Path directory = path.toAbsolutePath().getParent();
            Files.createDirectories(directory);
            Path staged = Files.createTempFile(directory, ".felt-download-", ".tmp");
            try {
                try (InputStream stream = read(url)) {
                    Files.copy(stream, staged, StandardCopyOption.REPLACE_EXISTING);
                }
                String actual = Util.hash(staged);
                if (!actual.equalsIgnoreCase(hash)) {
                    throw new IOException("Checksum mismatch for " + url + ": expected " + hash + ", got " + actual);
                }
                try {
                    Files.move(staged, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(staged, path, StandardCopyOption.REPLACE_EXISTING);
                }
                return path;
            } finally {
                Files.deleteIfExists(staged);
            }
        } catch (IOException failure) {
            throw new UncheckedIOException("Could not download " + url + " to " + target, failure);
        }
    }

    static InputStream read(String url) throws IOException {
        URL current = URI.create(url).toURL();
        for (int redirects = 0; redirects <= 10; redirects++) {
            if (!(current.openConnection() instanceof HttpURLConnection connection)) {
                throw new IOException("Unsupported download URL: " + current);
            }
            connection.setInstanceFollowRedirects(false);
            connection.setReadTimeout(15000);
            connection.setConnectTimeout(15000);
            boolean streaming = false;
            try {
                int status = connection.getResponseCode();
                if (status == HttpURLConnection.HTTP_OK) {
                    var stream = new FilterInputStream(connection.getInputStream()) {
                        @Override
                        public void close() throws IOException {
                            try {
                                super.close();
                            } finally {
                                connection.disconnect();
                            }
                        }
                    };
                    streaming = true;
                    return stream;
                }
                if (status != 301 && status != 302 && status != 303 && status != 307 && status != 308) {
                    throw new IOException("HTTP " + status + " from " + current);
                }
                String location = connection.getHeaderField("Location");
                if (location == null || location.isBlank()) {
                    throw new IOException("Redirect without Location from " + current);
                }
                current = URI.create(current.toString()).resolve(location).toURL();
            } finally {
                if (!streaming) {
                    connection.disconnect();
                }
            }
        }
        throw new IOException("Too many redirects from " + url);
    }
}
