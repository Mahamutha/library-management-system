package com.learning.library.service;

import static com.learning.library.support.Lib.ISBN_A;
import static com.learning.library.support.Lib.ISBN_B;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.learning.library.entity.Loan;
import com.learning.library.entity.Patron;
import com.learning.library.enums.LoanStatus;
import com.learning.library.enums.MembershipType;
import com.learning.library.exception.EntityNotFoundException;
import com.learning.library.support.Lib;
import com.learning.library.view.HistoryEntry;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class HistoryTest {
    private final Lib lib = new Lib();

    // PAT-05
    @Test
    void historyShowsOnlyThePatronsLoansNewestFirstWithAllDetails() {
        var addedA = lib.addA();
        var addedB = lib.addB();
        int copyA1 = addedA.firstCopy().copyId();
        int copyA2 = lib.books.addCopy(addedA.book().bookId()).copyId();
        int copyB1 = addedB.firstCopy().copyId();
        Patron firstPatron = lib.patron(MembershipType.BASIC);
        Patron secondPatron = lib.patron(MembershipType.PREMIUM);

        Loan lostLoan = lib.checkout(firstPatron, copyA1);
        lib.desk.markLost(lostLoan.loanId());
        lib.clock.set(LocalDate.of(2026, 3, 3));
        Loan returnedLoan = lib.checkout(firstPatron, copyA2);
        lib.clock.set(LocalDate.of(2026, 3, 5));
        Loan returnedClosed = lib.desk.returnLoan(returnedLoan.loanId());
        Loan otherPatronLoan = lib.checkout(secondPatron, copyA2);
        lib.clock.set(LocalDate.of(2026, 3, 6));
        Loan activeLoan = lib.checkout(firstPatron, copyB1);

        List<HistoryEntry> history = lib.desk.history(firstPatron.id());

        assertEquals(3, history.size());
        assertEquals(List.of(activeLoan.loanId(), returnedLoan.loanId(), lostLoan.loanId()),
                history.stream().map(entry -> entry.loan().loanId()).toList());
        assertEquals(LoanStatus.ACTIVE, history.get(0).loan().status());
        assertEquals(copyB1, history.get(0).loan().copyId());
        assertEquals(ISBN_B, history.get(0).isbn());
        assertEquals("Clean Code", history.get(0).title());
        assertEquals(LocalDate.of(2026, 3, 6), history.get(0).loan().loanDate());
        assertEquals(LocalDate.of(2026, 3, 20), history.get(0).loan().dueDate());
        assertNull(history.get(0).loan().returnDate());
        assertEquals(returnedClosed, history.get(1).loan());
        assertEquals(LocalDate.of(2026, 3, 5), history.get(1).loan().returnDate());
        assertEquals(ISBN_A, history.get(1).isbn());
        assertEquals(LoanStatus.LOST, history.get(2).loan().status());
        assertNull(history.get(2).loan().returnDate());
        assertEquals("Effective Java", history.get(2).title());
        assertTrue(history.stream().noneMatch(entry -> entry.loan().loanId() == otherPatronLoan.loanId()));
    }

    @Test
    void knownPatronWithoutLoansGetsEmptyListButUnknownPatronFails() {
        Patron patron = lib.patron(MembershipType.BASIC);

        assertTrue(lib.desk.history(patron.id()).isEmpty());
        lib.assertRejected(EntityNotFoundException.class, () -> lib.desk.history(999));
    }

    // Review focus 5
    @Test
    void sameDayReturnAndSecondCheckoutKeepDistinctIdsInDescendingOrder() {
        int copyId = lib.addA().firstCopy().copyId();
        Patron patron = lib.patron(MembershipType.BASIC);

        Loan first = lib.checkout(patron, copyId);
        lib.desk.returnLoan(first.loanId());
        Loan second = lib.checkout(patron, copyId);

        assertNotEquals(first.loanId(), second.loanId());
        assertEquals(first.loanDate(), second.loanDate());
        List<HistoryEntry> history = lib.desk.history(patron.id());
        assertEquals(List.of(second.loanId(), first.loanId()),
                history.stream().map(entry -> entry.loan().loanId()).toList());
        assertEquals(LoanStatus.ACTIVE, history.get(0).loan().status());
        assertEquals(LoanStatus.RETURNED, history.get(1).loan().status());
    }
}
