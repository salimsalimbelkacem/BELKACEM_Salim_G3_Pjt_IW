package com.revisia.course.dto;

import com.revisia.course.entity.Course;
import org.springframework.data.domain.Page;

import java.util.List;

public record CoursePage(
        List<CourseResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static CoursePage from(Page<Course> page) {
        return new CoursePage(
                page.getContent().stream().map(CourseResponse::from).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}
