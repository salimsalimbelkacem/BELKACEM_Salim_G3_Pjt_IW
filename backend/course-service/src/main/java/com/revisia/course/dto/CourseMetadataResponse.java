package com.revisia.course.dto;

import com.revisia.course.entity.Course;

import java.time.Instant;
import java.util.UUID;

public record CourseMetadataResponse(
        UUID id,
        UUID ownerId,
        String title,
        String description,
        String originalFilename,
        long fileSize,
        int pageCount,
        Instant createdAt
) {

    public static CourseMetadataResponse from(Course course) {
        return new CourseMetadataResponse(
                course.getId(),
                course.getOwnerId(),
                course.getTitle(),
                course.getDescription(),
                course.getOriginalFilename(),
                course.getFileSize(),
                course.getPageCount(),
                course.getCreatedAt()
        );
    }
}
