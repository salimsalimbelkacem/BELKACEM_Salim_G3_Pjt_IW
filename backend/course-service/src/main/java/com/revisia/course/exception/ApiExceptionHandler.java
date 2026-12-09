package com.revisia.course.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiExceptionHandler {

    @ExceptionHandler(InvalidCourseRequestException.class)
    public ProblemDetail handleInvalidRequest(InvalidCourseRequestException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.BAD_REQUEST, "Invalid course request", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(InvalidCourseFileException.class)
    public ProblemDetail handleInvalidFile(InvalidCourseFileException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.BAD_REQUEST, "Invalid course file", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(CourseFileTooLargeException.class)
    public ProblemDetail handleFileTooLarge(CourseFileTooLargeException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.PAYLOAD_TOO_LARGE, "File too large", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail handleMaxUploadSize(MaxUploadSizeExceededException ex, HttpServletRequest request) {
        return ProblemDetails.of(
                HttpStatus.PAYLOAD_TOO_LARGE,
                "File too large",
                "The uploaded PDF exceeds the configured maximum size",
                request.getRequestURI()
        );
    }

    @ExceptionHandler(CourseNotFoundException.class)
    public ProblemDetail handleNotFound(CourseNotFoundException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.NOT_FOUND, "Course not found", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ProblemDetail handleMissingPart(MissingServletRequestPartException ex, HttpServletRequest request) {
        return ProblemDetails.of(
                HttpStatus.BAD_REQUEST,
                "Missing request part",
                "The multipart field '" + ex.getRequestPartName() + "' is required",
                request.getRequestURI()
        );
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ProblemDetail handleMissingParameter(MissingServletRequestParameterException ex, HttpServletRequest request) {
        return ProblemDetails.of(
                HttpStatus.BAD_REQUEST,
                "Missing request parameter",
                "The request parameter '" + ex.getParameterName() + "' is required",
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
