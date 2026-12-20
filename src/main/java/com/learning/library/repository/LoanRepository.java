package com.learning.library.repository;

import com.learning.library.entity.Loan;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class LoanRepository {
    private final Map<Integer, Loan> loans = new LinkedHashMap<>();
    private int lastId;

    public int nextId() {
        return ++lastId;
    }

    public void save(Loan loan) {
        loans.put(loan.loanId(), loan);
    }

    public Optional<Loan> find(int loanId) {
        return Optional.ofNullable(loans.get(loanId));
    }

    /** Returns a snapshot in ascending loan ID order. */
    public List<Loan> all() {
        return List.copyOf(loans.values());
    }
}
