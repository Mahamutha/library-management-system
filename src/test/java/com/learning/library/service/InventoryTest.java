package com.learning.library.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.learning.library.entity.Loan;
import com.learning.library.entity.Patron;
import com.learning.library.enums.CopyState;
import com.learning.library.enums.MembershipType;
import com.learning.library.exception.EntityNotFoundException;
import com.learning.library.exception.InvalidInputException;
import com.learning.library.strategy.TitleContains;
import com.learning.library.support.Lib;
import com.learning.library.view.EditionView;
import org.junit.jupiter.api.Test;

class InventoryTest {
    private final Lib lib = new Lib();

    // CAT-08
    @Test
    void retiresAvailableCopyAndReactivatesRetiredCopy() {
        int copyId = lib.addA().firstCopy().copyId();

        lib.desk.retireCopy(copyId);
        assertEquals(CopyState.RETIRED, lib.state(copyId));
        lib.desk.reactivateCopy(copyId);
        assertEquals(CopyState.AVAILABLE, lib.state(copyId));
    }

    @Test
    void rejectsRetireAndReactivateInWrongStateOrUnknownCopy() {
        var addedBook = lib.addA();
        int bookId = addedBook.book().bookId();
        int retiredCopy = addedBook.firstCopy().copyId();
        int availableCopy = lib.books.addCopy(bookId).copyId();
        int borrowedCopy = lib.books.addCopy(bookId).copyId();
        int lostCopy = lib.books.addCopy(bookId).copyId();
        Patron patron = lib.patron(MembershipType.PREMIUM);
        lib.desk.retireCopy(retiredCopy);
        lib.checkout(patron, borrowedCopy);
        lib.desk.markLost(lib.checkout(patron, lostCopy).loanId());

        lib.assertRejected(InvalidInputException.class, () -> lib.desk.retireCopy(retiredCopy));
        lib.assertRejected(InvalidInputException.class, () -> lib.desk.reactivateCopy(availableCopy));
        lib.assertRejected(InvalidInputException.class, () -> lib.desk.retireCopy(borrowedCopy));
        lib.assertRejected(InvalidInputException.class, () -> lib.desk.reactivateCopy(borrowedCopy));
        lib.assertRejected(InvalidInputException.class, () -> lib.desk.retireCopy(lostCopy));
        lib.assertRejected(InvalidInputException.class, () -> lib.desk.reactivateCopy(lostCopy));
        lib.assertRejected(EntityNotFoundException.class, () -> lib.desk.retireCopy(999));
        lib.assertRejected(EntityNotFoundException.class, () -> lib.desk.reactivateCopy(999));
    }

    // CAT-09
    @Test
    void removeRetiresOnlyAvailableCopiesHidesEditionButKeepsHistoryAndInventory() {
        var addedBook = lib.addA();
        int bookId = addedBook.book().bookId();
        int availableCopy = addedBook.firstCopy().copyId();
        int lostCopy = lib.books.addCopy(bookId).copyId();
        int retiredCopy = lib.books.addCopy(bookId).copyId();
        Patron patron = lib.patron(MembershipType.BASIC);
        Loan lostLoan = lib.desk.markLost(lib.checkout(patron, lostCopy).loanId());
        lib.desk.retireCopy(retiredCopy);

        lib.desk.removeBook(bookId);

        assertEquals(CopyState.RETIRED, lib.state(availableCopy));
        assertEquals(CopyState.LOST, lib.state(lostCopy));
        assertEquals(CopyState.RETIRED, lib.state(retiredCopy));
        assertTrue(lib.desk.search(new TitleContains("java"), null).isEmpty());
        assertEquals(3, lib.edition(bookId).copies().size());
        assertEquals(lostLoan, lib.desk.history(patron.id()).getFirst().loan());
        lib.assertRejected(InvalidInputException.class, () -> lib.desk.removeBook(bookId));
    }

    // CAT-10
    @Test
    void removeRejectsEditionWithBorrowedCopyWithoutRetiringOthers() {
        var addedBook = lib.addA();
        int bookId = addedBook.book().bookId();
        int availableCopy = addedBook.firstCopy().copyId();
        int borrowedCopy = lib.books.addCopy(bookId).copyId();
        lib.checkout(lib.patron(MembershipType.BASIC), borrowedCopy);

        lib.assertRejected(InvalidInputException.class, () -> lib.desk.removeBook(bookId));
        assertEquals(CopyState.AVAILABLE, lib.state(availableCopy));
    }

    @Test
    void removeRejectsUnknownEdition() {
        lib.addA();
        lib.assertRejected(EntityNotFoundException.class, () -> lib.desk.removeBook(999));
    }

    // SRC-06
    @Test
    void inventoryListsEveryEditionCopyAndState() {
        assertTrue(lib.desk.inventory().isEmpty());
        var addedBook = lib.addA();
        int bookId = addedBook.book().bookId();
        int availableCopy = addedBook.firstCopy().copyId();
        int borrowedCopy = lib.books.addCopy(bookId).copyId();
        int retiredCopy = lib.books.addCopy(bookId).copyId();
        int lostCopy = lib.books.addCopy(bookId).copyId();
        Patron firstPatron = lib.patron(MembershipType.BASIC);
        Patron secondPatron = lib.patron(MembershipType.PREMIUM);
        lib.checkout(firstPatron, borrowedCopy);
        lib.desk.markLost(lib.checkout(secondPatron, lostCopy).loanId());
        lib.desk.retireCopy(retiredCopy);

        EditionView edition = lib.edition(bookId);

        assertEquals(4, edition.copies().size());
        assertEquals(CopyState.AVAILABLE, lib.state(availableCopy));
        assertEquals(CopyState.BORROWED, lib.state(borrowedCopy));
        assertEquals(CopyState.RETIRED, lib.state(retiredCopy));
        assertEquals(CopyState.LOST, lib.state(lostCopy));
        assertEquals(2, edition.circulatingCount());
        assertEquals(1, edition.availableCount());
        assertEquals(1, lib.desk.search(new TitleContains("java"), null).size());
        lib.assertConsistent();
    }
}
