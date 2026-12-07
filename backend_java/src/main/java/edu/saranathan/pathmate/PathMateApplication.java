package edu.saranathan.pathmate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@SpringBootApplication
@EnableAsync
public class PathMateApplication {

    public static void main(String[] args) {
        loadDotEnvIfPresent();
        SpringApplication.run(PathMateApplication.class, args);
    }

    /**
     * Loads .env variables from ./ if not already set in the OS environment.
     */
    private static void loadDotEnvIfPresent() {
        List<Path> candidates = List.of(Path.of(".env"));
        for (Path p : candidates) {
            if (Files.isRegularFile(p)) {
                try {
                    for (String line : Files.readAllLines(p)) {
                        String trimmed = line.trim();
                        if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                        int eq = trimmed.indexOf('=');
                        if (eq <= 0) continue;
                        String key = trimmed.substring(0, eq).trim();
                        String val = trimmed.substring(eq + 1).trim();
                        if ((val.startsWith("\"") && val.endsWith("\"")) ||
                            (val.startsWith("'") && val.endsWith("'"))) {
                            val = val.substring(1, val.length() - 1);
                        }
                        if (System.getenv(key) == null && System.getProperty(key) == null) {
                            System.setProperty(key, val);
                        }
                    }
                    break;
                } catch (IOException ignored) {
                }
            }
        }
    }
}
