package com.revisia.course.service;

import com.revisia.course.config.CourseProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

@Component
public class CourseStorage {

    private static final Logger log = LoggerFactory.getLogger(CourseStorage.class);

    private final Path root;

    public CourseStorage(CourseProperties properties) {
        this.root = Path.of(properties.storageRoot()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
            log.info("Course storage initialized at {}", root);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize course storage at " + root, ex);
        }
    }

    public String store(byte[] content, UUID courseId) {
        if (courseId == null) {
            throw new IllegalArgumentException("courseId must not be null");
        }
        String storageKey = courseId + ".pdf";
        Path target = resolve(storageKey);
        try {
            Files.write(
                    target,
                    content,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE
            );
            return storageKey;
        } catch (IOException ex) {
            throw new IllegalStateException("Could not store course PDF", ex);
        }
    }

    public void delete(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(storageKey));
        } catch (IOException ex) {
            log.warn("Could not delete course PDF {}: {}", storageKey, ex.getMessage());
        }
    }

    public Path resolve(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new IllegalArgumentException("storageKey must not be blank");
        }
        Path resolved = root.resolve(storageKey).normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return resolved;
    }
}
