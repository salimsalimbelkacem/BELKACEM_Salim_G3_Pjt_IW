package com.revisia.course.dto;

import com.revisia.course.entity.Course;

import java.util.UUID;

public record CourseTextResponse(
        UUID courseId,
        UUID ownerId,
        String title,
        int pageCount,
        String text
) {

    public static CourseTextResponse from(Course course) {
        return new CourseTextResponse(
                course.getId(),
                course.getOwnerId(),
                course.getTitle(),
                course.getPageCount(),
                course.getExtractedText()
        );
    }
}
