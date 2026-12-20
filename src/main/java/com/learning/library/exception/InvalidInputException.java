package com.learning.library.exception;

/** Invalid data or an action the current state does not allow. */
public class InvalidInputException extends RuntimeException {
    public InvalidInputException(String message) {
        super(message);
    }
}
