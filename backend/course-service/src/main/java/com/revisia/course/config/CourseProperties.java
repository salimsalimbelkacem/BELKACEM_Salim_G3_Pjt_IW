package com.revisia.course.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

@ConfigurationProperties(prefix = "app.course")
public record CourseProperties(
        String storageRoot,
        DataSize maxFileSize,
        int maxPages,
        int maxExtractedCharacters
) {

    public CourseProperties {
        if (storageRoot == null || storageRoot.isBlank()) {
            throw new IllegalArgumentException("app.course.storage-root must be configured");
        }
        if (maxFileSize == null || maxFileSize.toBytes() <= 0) {
            throw new IllegalArgumentException("app.course.max-file-size must be positive");
        }
        if (maxPages <= 0) {
            throw new IllegalArgumentException("app.course.max-pages must be positive");
        }
        if (maxExtractedCharacters <= 0) {
            throw new IllegalArgumentException("app.course.max-extracted-characters must be positive");
        }
    }
}
