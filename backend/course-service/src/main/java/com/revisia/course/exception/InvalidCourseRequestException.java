package com.revisia.course.exception;

public class InvalidCourseRequestException extends RuntimeException {

    public InvalidCourseRequestException(String message) {
        super(message);
    }
}
