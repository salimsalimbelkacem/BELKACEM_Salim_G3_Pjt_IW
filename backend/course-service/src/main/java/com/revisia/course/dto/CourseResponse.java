package com.revisia.course.dto;

import com.revisia.course.entity.Course;

public record CourseResponse(
        String id,
        String ownerId,
        String title,
        String description,
        String originalFilename,
        long fileSize,
        int pageCount,
        String createdAt
) {

    public static CourseResponse from(Course course) {
        return new CourseResponse(
                course.getId().toString(),
                course.getOwnerId().toString(),
                course.getTitle(),
                course.getDescription(),
                course.getOriginalFilename(),
                course.getFileSize(),
                course.getPageCount(),
                course.getCreatedAt().toString()
        );
    }
}
