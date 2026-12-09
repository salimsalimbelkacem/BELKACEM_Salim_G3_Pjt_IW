package com.revisia.course.exception;

public class CourseFileTooLargeException extends RuntimeException {

    public CourseFileTooLargeException(long maxBytes) {
        super("The PDF file must not exceed " + maxBytes + " bytes");
    }
}
