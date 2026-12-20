package com.learning.library.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.learning.library.entity.Loan;
import com.learning.library.entity.Patron;
import com.learning.library.enums.CopyState;
import com.learning.library.enums.LoanStatus;
import com.learning.library.enums.MembershipType;
import com.learning.library.exception.EntityNotFoundException;
import com.learning.library.exception.InvalidInputException;
import com.learning.library.exception.LoanLimitExceededException;
import com.learning.library.strategy.TitleContains;
import com.learning.library.support.Lib;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LendingDeskTest {
    private final Lib lib = new Lib();

    // LND-01
    @ParameterizedTest
    @CsvSource({
        "2026-03-02,2026-03-16",
        "2026-02-20,2026-03-06",
        "2028-02-20,2028-03-05",
        "2026-12-25,2027-01-08"
    })
    void checkoutIsDueInFourteenCalendarDays(LocalDate today, LocalDate due) {
        lib.clock.set(today);
        int copy = lib.addA().firstCopy().copyId();
        Patron patron = lib.patron(MembershipType.BASIC);

        Loan loan = lib.checkout(patron, copy);

        assertTrue(loan.loanId() > 0);
        assertEquals(patron.id(), loan.patronId());
        assertEquals(copy, loan.copyId());
        assertEquals(today, loan.loanDate());
        assertEquals(due, loan.dueDate());
        assertNull(loan.returnDate());
        assertEquals(LoanStatus.ACTIVE, loan.status());
        assertEquals(CopyState.BORROWED, lib.state(copy));
    }

    // LND-02
    @Test
    void borrowedCopyCannotBeBorrowedAgainButAnotherCopyCan() {
        var addedA = lib.addA();
        int copyA2 = lib.books.addCopy(addedA.book().bookId()).copyId();
        Patron firstPatron = lib.patron(MembershipType.BASIC);
        Patron secondPatron = lib.patron(MembershipType.PREMIUM);
        lib.checkout(firstPatron, addedA.firstCopy().copyId());

        lib.assertRejected(InvalidInputException.class, () -> lib.checkout(firstPatron, addedA.firstCopy().copyId()));
        lib.assertRejected(InvalidInputException.class, () -> lib.checkout(secondPatron, addedA.firstCopy().copyId()));
        Loan loan = lib.checkout(secondPatron, copyA2);

        assertEquals(copyA2, loan.copyId());
        lib.assertConsistent();
    }

    // LND-03
    @Test
    void rejectsUnknownInactiveRetiredAndLostTargets() {
        var addedA = lib.addA();
        int copy = addedA.firstCopy().copyId();
        int retired = lib.books.addCopy(addedA.book().bookId()).copyId();
        int lost = lib.books.addCopy(addedA.book().bookId()).copyId();
        Patron patron = lib.patron(MembershipType.BASIC);
        Patron inactive = lib.patron(MembershipType.BASIC);
        lib.desk.markLost(lib.checkout(patron, lost).loanId());
        lib.desk.retireCopy(retired);
        lib.patrons.deactivatePatron(inactive.id());

        lib.assertRejected(EntityNotFoundException.class, () -> lib.desk.checkout(999, copy));
        lib.assertRejected(EntityNotFoundException.class, () -> lib.desk.checkout(patron.id(), 999));
        lib.assertRejected(InvalidInputException.class, () -> lib.checkout(inactive, copy));
        lib.assertRejected(InvalidInputException.class, () -> lib.checkout(patron, retired));
        lib.assertRejected(InvalidInputException.class, () -> lib.checkout(patron, lost));
    }

    @Test
    void checkoutUsesCopyIdEvenWhenItEqualsAnotherEditionId() {
        var addedA = lib.addA();                                   // book 1, copy 1
        int copyA2 = lib.books.addCopy(addedA.book().bookId()).copyId(); // copy 2
        var addedB = lib.addB();                                   // book 2, copy 3
        assertEquals(addedB.book().bookId(), copyA2, "fixture: A2 copy id equals B's book id");
        Patron patron = lib.patron(MembershipType.BASIC);

        Loan loan = lib.checkout(patron, copyA2);

        assertEquals(copyA2, loan.copyId());
        assertEquals(CopyState.BORROWED, lib.state(copyA2));
        assertEquals(CopyState.AVAILABLE, lib.state(addedB.firstCopy().copyId()));
    }

    // LND-04
    @ParameterizedTest
    @CsvSource({"BASIC,false", "BASIC,true", "PREMIUM,false", "PREMIUM,true"})
    void threeLoansThenFourthRejectedUntilReturnOrLossFreesSlot(MembershipType type, boolean lose) {
        var addedA = lib.addA();
        int copyA2 = lib.books.addCopy(addedA.book().bookId()).copyId();
        int copyA3 = lib.books.addCopy(addedA.book().bookId()).copyId();
        int copyB1 = lib.addB().firstCopy().copyId();
        Patron patron = lib.patron(type);
        Loan first = lib.checkout(patron, addedA.firstCopy().copyId());
        lib.checkout(patron, copyA2);
        lib.checkout(patron, copyB1);

        lib.assertRejected(LoanLimitExceededException.class, () -> lib.checkout(patron, copyA3));

        if (lose) {
            lib.desk.markLost(first.loanId());
        } else {
            lib.desk.returnLoan(first.loanId());
        }
        assertEquals(copyA3, lib.checkout(patron, copyA3).copyId());
        lib.assertConsistent();
    }

    // LND-05 and review focus 5
    @Test
    void staleLoanIdCannotCloseNewerLoanOnSameCopy() {
        int copy = lib.addA().firstCopy().copyId();
        Patron firstPatron = lib.patron(MembershipType.BASIC);
        Patron secondPatron = lib.patron(MembershipType.PREMIUM);
        Loan old = lib.checkout(firstPatron, copy);
        lib.clock.set(LocalDate.of(2026, 3, 7));
        Loan returned = lib.desk.returnLoan(old.loanId());
        Loan next = lib.checkout(secondPatron, copy);

        assertNotEquals(old.loanId(), next.loanId());
        assertEquals(LocalDate.of(2026, 3, 7), returned.returnDate());
        lib.assertRejected(InvalidInputException.class, () -> lib.desk.returnLoan(old.loanId()));
        lib.assertRejected(InvalidInputException.class, () -> lib.desk.markLost(old.loanId()));

        assertEquals(returned, lib.desk.history(firstPatron.id()).getFirst().loan());
        assertEquals(next, lib.desk.history(secondPatron.id()).getFirst().loan());
        assertEquals(CopyState.BORROWED, lib.state(copy));
        assertEquals(LoanStatus.RETURNED, lib.desk.returnLoan(next.loanId()).status());
    }

    // LND-06
    @Test
    void lostLoanHasNoReturnDateAndLocksCopyPermanently() {
        int copy = lib.addA().firstCopy().copyId();
        Patron patron = lib.patron(MembershipType.BASIC);
        Loan loan = lib.checkout(patron, copy);

        Loan lost = lib.desk.markLost(loan.loanId());

        assertEquals(LoanStatus.LOST, lost.status());
        assertNull(lost.returnDate());
        assertEquals(CopyState.LOST, lib.state(copy));
        lib.assertRejected(InvalidInputException.class, () -> lib.desk.markLost(loan.loanId()));
        lib.assertRejected(InvalidInputException.class, () -> lib.desk.returnLoan(loan.loanId()));
        lib.assertRejected(InvalidInputException.class, () -> lib.checkout(patron, copy));
        lib.assertRejected(InvalidInputException.class, () -> lib.desk.retireCopy(copy));
        lib.assertRejected(InvalidInputException.class, () -> lib.desk.reactivateCopy(copy));
    }

    @Test
    void unknownLoanIdsFail() {
        lib.assertRejected(EntityNotFoundException.class, () -> lib.desk.returnLoan(999));
        lib.assertRejected(EntityNotFoundException.class, () -> lib.desk.markLost(999));
    }

    // LND-07
    @ParameterizedTest
    @CsvSource({"2026-03-15,false", "2026-03-16,false", "2026-03-17,true"})
    void activeLoanIsOverdueOnlyAfterDueDate(LocalDate today, boolean overdue) {
        int copy = lib.addA().firstCopy().copyId();
        Loan loan = lib.checkout(lib.patron(MembershipType.BASIC), copy);
        lib.clock.set(today);

        assertEquals(overdue ? List.of(loan) : List.of(), lib.desk.overdueLoans());
    }

    @ParameterizedTest
    @CsvSource({"false", "true"})
    void closedLoansNeverAppearOverdue(boolean lose) {
        int copy = lib.addA().firstCopy().copyId();
        Loan loan = lib.checkout(lib.patron(MembershipType.BASIC), copy);
        lib.clock.set(LocalDate.of(2026, 3, 17));
        if (lose) {
            lib.desk.markLost(loan.loanId());
        } else {
            lib.desk.returnLoan(loan.loanId());
        }

        assertTrue(lib.desk.overdueLoans().isEmpty());
    }

    // LND-08
    @Test
    void invariantsHoldAfterEveryCommandInALifecycle() {
        var addedA = lib.addA();
        int bookId = addedA.book().bookId();
        int copyA1 = addedA.firstCopy().copyId();
        Patron patron = lib.patron(MembershipType.BASIC);
        lib.assertConsistent();
        int copyA2 = lib.books.addCopy(bookId).copyId();
        lib.assertConsistent();

        Loan firstLoan = lib.checkout(patron, copyA1);
        lib.assertConsistent();
        lib.desk.returnLoan(firstLoan.loanId());
        lib.assertConsistent();
        Loan secondLoan = lib.checkout(patron, copyA1);
        lib.assertConsistent();
        lib.desk.markLost(secondLoan.loanId());
        lib.assertConsistent();
        assertTrue(secondLoan.loanId() > firstLoan.loanId());

        lib.desk.retireCopy(copyA2);
        lib.assertConsistent();
        lib.desk.reactivateCopy(copyA2);
        lib.assertConsistent();
        int copyA3 = lib.books.addCopy(bookId).copyId();
        lib.assertConsistent();
        assertTrue(copyA1 < copyA2 && copyA2 < copyA3);

        lib.desk.removeBook(bookId);
        lib.assertConsistent();
        assertEquals(CopyState.LOST, lib.state(copyA1));
        assertEquals(CopyState.RETIRED, lib.state(copyA2));
        assertEquals(CopyState.RETIRED, lib.state(copyA3));
    }

    // LND-09
    @Test
    void returnedListsAreSnapshotsUnaffectedByClientsOrLaterCommands() {
        var addedA = lib.addA();
        int bookId = addedA.book().bookId();
        int copyA2 = lib.books.addCopy(bookId).copyId();
        Patron patron = lib.patron(MembershipType.BASIC);
        Loan loan = lib.checkout(patron, addedA.firstCopy().copyId());
        lib.clock.set(LocalDate.of(2026, 3, 20));

        var inventory = lib.desk.inventory();
        var history = lib.desk.history(patron.id());
        var overdue = lib.desk.overdueLoans();
        var search = lib.desk.search(new TitleContains("java"), null);
        var patrons = lib.patrons.listPatrons();
        var patronView = lib.patrons.findPatronById(patron.id());
        String[] before = {inventory.toString(), history.toString(), overdue.toString(),
            search.toString(), patrons.stream().map(Lib::describe).toList().toString()};

        tryClear(inventory);
        tryClear(history);
        tryClear(overdue);
        tryClear(search);
        tryClear(patrons);
        assertEquals(before[0], lib.desk.inventory().toString());
        assertEquals(before[1], lib.desk.history(patron.id()).toString());
        assertEquals(before[2], lib.desk.overdueLoans().toString());
        assertEquals(before[3], lib.desk.search(new TitleContains("java"), null).toString());
        assertEquals(before[4], lib.patrons.listPatrons().stream().map(Lib::describe).toList().toString());

        lib.books.updateBook(bookId, "Changed", "Someone", 2001);
        lib.patrons.updatePatron(patron.id(), "Zed", "Zee", MembershipType.PREMIUM, "1");
        lib.desk.returnLoan(loan.loanId());
        lib.checkout(patron, copyA2);
        lib.desk.retireCopy(addedA.firstCopy().copyId());

        assertEquals(before[0], inventory.toString());
        assertEquals(before[1], history.toString());
        assertEquals(before[2], overdue.toString());
        assertEquals(before[3], search.toString());
        assertEquals("Pat", patronView.firstName());
    }

    private static void tryClear(List<?> list) {
        try {
            list.clear();
        } catch (UnsupportedOperationException expected) {
            // read-only snapshot is fine
        }
    }
}
