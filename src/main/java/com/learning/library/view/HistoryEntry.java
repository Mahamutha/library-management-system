package com.learning.library.view;

import com.learning.library.entity.Loan;

public record HistoryEntry(Loan loan, String isbn, String title) {
}
