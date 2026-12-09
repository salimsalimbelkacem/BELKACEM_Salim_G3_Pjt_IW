package com.revisia.course.controller;

import com.revisia.course.dto.CoursePage;
import com.revisia.course.dto.CourseResponse;
import com.revisia.course.exception.InvalidCourseRequestException;
import com.revisia.course.security.AuthenticatedUser;
import com.revisia.course.security.UserRole;
import com.revisia.course.service.CourseService;
import graphql.ErrorClassification;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.GraphQlExceptionHandler;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;

import java.util.UUID;

@Controller
public class CourseGraphqlController {

    private final CourseService courseService;

    public CourseGraphqlController(CourseService courseService) {
        this.courseService = courseService;
    }

    @QueryMapping
    public CoursePage myCourses(@Argument Integer page, @Argument Integer size) {
        AuthenticatedUser user = currentUser();
        if (user.role() != UserRole.TEACHER) {
            throw new AccessDeniedException("Teacher role required");
        }
        return courseService.listMine(user.id(), page == null ? 0 : page, size == null ? 20 : size);
    }

    @QueryMapping
    public CoursePage courses(
            @Argument Integer page,
            @Argument Integer size,
            @Argument String search
    ) {
        currentUser();
        return courseService.list(search, page == null ? 0 : page, size == null ? 20 : size);
    }

    @QueryMapping
    public CourseResponse course(@Argument String id) {
        currentUser();
        if (id == null) {
            return null;
        }
        try {
            return courseService.findOrNull(UUID.fromString(id));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    @GraphQlExceptionHandler
    public GraphQLError handleInvalidRequest(InvalidCourseRequestException ex) {
        return GraphqlErrorBuilder.newError()
                .message(ex.getMessage())
                .errorType(ErrorClassification.errorClassification("BAD_REQUEST"))
                .build();
    }

    private AuthenticatedUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        throw new AccessDeniedException("Authentication is required");
    }
}
