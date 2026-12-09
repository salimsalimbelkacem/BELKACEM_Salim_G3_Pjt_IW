package com.revisia.course.controller;

import com.revisia.course.dto.CourseMetadataResponse;
import com.revisia.course.dto.CourseTextResponse;
import com.revisia.course.service.CourseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/internal/courses")
@PreAuthorize("hasRole('INTERNAL')")
@Tag(name = "Internal courses")
public class InternalCourseController {

    private final CourseService courseService;

    public InternalCourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping("/{id}/metadata")
    @Operation(summary = "Get course metadata for another service")
    public CourseMetadataResponse metadata(@PathVariable UUID id) {
        return courseService.getMetadata(id);
    }

    @GetMapping("/{id}/text")
    @Operation(summary = "Get extracted course text for another service")
    public CourseTextResponse text(@PathVariable UUID id) {
        return courseService.getText(id);
    }
}
