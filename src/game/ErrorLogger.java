package game;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;

final class ErrorLogger {
    private static final Path LOG = Paths.get("data", "error.log");

    static synchronized void log(String where, Throwable error) {
        try {
            Files.createDirectories(LOG.getParent());
            String line = Instant.now() + " | " + where + " | " + error + System.lineSeparator();
            Files.write(LOG, line.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }

    static synchronized void info(String message) {
        try {
            Files.createDirectories(LOG.getParent());
            Files.write(LOG,
                    (Instant.now() + " | INFO | " + message + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }
}
