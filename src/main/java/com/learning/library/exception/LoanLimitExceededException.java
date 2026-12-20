package com.learning.library.exception;

/** A patron already holds the maximum number of active loans. */
public class LoanLimitExceededException extends InvalidInputException {
    public LoanLimitExceededException(String message) {
        super(message);
    }
}
