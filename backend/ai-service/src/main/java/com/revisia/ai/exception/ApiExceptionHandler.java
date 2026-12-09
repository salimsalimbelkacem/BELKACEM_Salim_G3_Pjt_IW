package com.revisia.ai.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(InvalidAiRequestException.class)
    public ProblemDetail handleInvalidRequest(InvalidAiRequestException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.BAD_REQUEST, "Invalid AI request", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(CourseNotFoundException.class)
    public ProblemDetail handleCourseNotFound(CourseNotFoundException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.NOT_FOUND, "Course not found", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(CourseServiceUnavailableException.class)
    public ProblemDetail handleCourseUnavailable(CourseServiceUnavailableException ex, HttpServletRequest request) {
        log.warn("Course service unavailable: {}", ex.getMessage());
        return ProblemDetails.of(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Course service unavailable",
                "The course content could not be loaded",
                request.getRequestURI()
        );
    }

    @ExceptionHandler(AttemptContextNotFoundException.class)
    public ProblemDetail handleAttemptNotFound(AttemptContextNotFoundException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.NOT_FOUND, "Attempt context not found", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(ExplanationUnavailableException.class)
    public ProblemDetail handleExplanationUnavailable(ExplanationUnavailableException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.CONFLICT, "Explanation unavailable", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(AttemptServiceUnavailableException.class)
    public ProblemDetail handleAttemptUnavailable(AttemptServiceUnavailableException ex, HttpServletRequest request) {
        log.warn("Attempt service unavailable: {}", ex.getMessage());
        return ProblemDetails.of(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Attempt service unavailable",
                "The attempt context could not be loaded",
                request.getRequestURI()
        );
    }

    @ExceptionHandler(AiProviderException.class)
    public ProblemDetail handleProvider(AiProviderException ex, HttpServletRequest request) {
        log.warn("AI provider failure: {}", ex.getMessage());
        return ProblemDetails.of(
                HttpStatus.BAD_GATEWAY,
                "AI provider unavailable",
                "The AI provider could not complete the request",
                request.getRequestURI()
        );
    }

    @ExceptionHandler(AiOutputException.class)
    public ProblemDetail handleOutput(AiOutputException ex, HttpServletRequest request) {
        log.warn("Invalid AI output: {}", ex.getMessage());
        return ProblemDetails.of(
                HttpStatus.BAD_GATEWAY,
                "Invalid AI output",
                "The AI provider returned an invalid response",
                request.getRequestURI()
        );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        String detail = "Invalid value for parameter " + ex.getName();
        return ProblemDetails.of(HttpStatus.BAD_REQUEST, "Invalid request parameter", detail, request.getRequestURI());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.FORBIDDEN, "Forbidden", "Access denied", request.getRequestURI());
    }

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.UNAUTHORIZED, "Unauthorized", "Authentication is required", request.getRequestURI());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.NOT_FOUND, "Not found", "The requested resource was not found", request.getRequestURI());
    }
}
