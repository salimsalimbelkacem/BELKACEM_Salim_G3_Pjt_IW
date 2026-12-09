package com.revisia.attempt.exception;

import java.util.UUID;

public class AttemptNotFoundException extends RuntimeException {

    public AttemptNotFoundException(UUID id) {
        super("Attempt " + id + " was not found");
    }
}
