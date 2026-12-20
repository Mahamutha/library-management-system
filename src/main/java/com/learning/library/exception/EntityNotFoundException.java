package com.learning.library.exception;

/** An ID does not identify any stored record. */
public class EntityNotFoundException extends RuntimeException {
    public EntityNotFoundException(String message) {
        super(message);
    }
}
