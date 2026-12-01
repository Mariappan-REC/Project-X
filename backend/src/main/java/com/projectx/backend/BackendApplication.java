package com.projectx.backend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;

@SpringBootApplication
public class BackendApplication {

    private static final Logger log = LoggerFactory.getLogger(BackendApplication.class);

    public static void main(String[] args) {
        loadEnv();
        SpringApplication.run(BackendApplication.class, args);
    }

    /**
     * Explicitly loads environment variables from .env if present.
     * Searches in current working directory, backend/, and ../backend/.
     * Sets system properties without logging sensitive values or passwords.
     */
    public static void loadEnv() {
        File[] candidatePaths = new File[]{
                new File(".env"),
                new File("backend/.env"),
                new File("../backend/.env")
        };

        for (File envFile : candidatePaths) {
            if (envFile.exists() && envFile.isFile()) {
                log.info("Loading environment configuration from: {}", envFile.getName());
                try (BufferedReader reader = new BufferedReader(new FileReader(envFile))) {
                    String line;
                    int loadedCount = 0;
                    while ((line = reader.readLine()) != null) {
                        line = line.trim();
                        if (line.isEmpty() || line.startsWith("#")) {
                            continue;
                        }
                        int eqIdx = line.indexOf('=');
                        if (eqIdx > 0) {
                            String key = line.substring(0, eqIdx).trim();
                            String value = line.substring(eqIdx + 1).trim();
                            if ((value.startsWith("\"") && value.endsWith("\"")) ||
                                    (value.startsWith("'") && value.endsWith("'"))) {
                                value = value.substring(1, value.length() - 1);
                            }
                            if (System.getProperty(key) == null && System.getenv(key) == null) {
                                System.setProperty(key, value);
                            }
                            // Also bridge SPRING_PROFILES_ACTIVE to spring.profiles.active
                            if ("SPRING_PROFILES_ACTIVE".equalsIgnoreCase(key)
                                    && System.getProperty("spring.profiles.active") == null
                                    && System.getenv("SPRING_PROFILES_ACTIVE") == null) {
                                System.setProperty("spring.profiles.active", value);
                            }
                            loadedCount++;
                        }
                    }
                    log.info("Loaded {} environment variables from .env successfully (secrets protected).", loadedCount);
                    return;
                } catch (IOException e) {
                    log.warn("Could not read .env file at {}: {}", envFile.getName(), e.getMessage());
                }
            }
        }
    }
}
