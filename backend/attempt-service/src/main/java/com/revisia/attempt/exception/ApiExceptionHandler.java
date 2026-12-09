package com.revisia.attempt.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(InvalidAttemptRequestException.class)
    public ProblemDetail handleInvalidRequest(InvalidAttemptRequestException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.BAD_REQUEST, "Invalid attempt request", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(AttemptNotFoundException.class)
    public ProblemDetail handleAttemptNotFound(AttemptNotFoundException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.NOT_FOUND, "Attempt not found", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(PublishedQuizNotFoundException.class)
    public ProblemDetail handleQuizNotFound(PublishedQuizNotFoundException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.NOT_FOUND, "Published quiz not found", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(QuestionContextNotFoundException.class)
    public ProblemDetail handleQuestionContextNotFound(QuestionContextNotFoundException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.NOT_FOUND, "Question context not found", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(ExplanationNotAvailableException.class)
    public ProblemDetail handleExplanationUnavailable(ExplanationNotAvailableException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.CONFLICT, "Explanation unavailable", ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(QuizServiceUnavailableException.class)
    public ProblemDetail handleQuizUnavailable(QuizServiceUnavailableException ex, HttpServletRequest request) {
        return ProblemDetails.of(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Quiz service unavailable",
                "The published quiz could not be loaded",
                request.getRequestURI()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetails.of(
                HttpStatus.BAD_REQUEST,
                "Validation failed",
                "One or more request fields are invalid",
                request.getRequestURI()
        );
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        String detail = "Invalid value for parameter " + ex.getName();
        return ProblemDetails.of(HttpStatus.BAD_REQUEST, "Invalid request parameter", detail, request.getRequestURI());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadableBody(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return ProblemDetails.of(HttpStatus.BAD_REQUEST, "Malformed request", "The request body is malformed", request.getRequestURI());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.debug("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return ProblemDetails.of(HttpStatus.CONFLICT, "Attempt conflict", "The data conflicts with an existing record", request.getRequestURI());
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
