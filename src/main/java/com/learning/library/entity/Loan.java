package com.learning.library.entity;

import com.learning.library.enums.LoanStatus;
import com.learning.library.exception.InvalidInputException;
import java.time.LocalDate;

public record Loan(int loanId, int patronId, int copyId, LocalDate loanDate, LocalDate dueDate,
                   LocalDate returnDate, LoanStatus status) {

    public Loan markReturned(LocalDate today) {
        requireActive();
        return new Loan(loanId, patronId, copyId, loanDate, dueDate, today, LoanStatus.RETURNED);
    }

    public Loan markLost() {
        requireActive();
        return new Loan(loanId, patronId, copyId, loanDate, dueDate, null, LoanStatus.LOST);
    }

    private void requireActive() {
        if (status != LoanStatus.ACTIVE) {
            throw new InvalidInputException("Loan " + loanId + " is not active.");
        }
    }
}
