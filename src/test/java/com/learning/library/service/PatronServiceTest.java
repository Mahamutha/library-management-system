package com.learning.library.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.learning.library.entity.Loan;
import com.learning.library.entity.Patron;
import com.learning.library.entity.Person;
import com.learning.library.enums.LoanStatus;
import com.learning.library.enums.MembershipType;
import com.learning.library.exception.EntityNotFoundException;
import com.learning.library.exception.InvalidInputException;
import com.learning.library.support.Lib;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PatronServiceTest {
    private final Lib lib = new Lib();

    // PAT-01
    @Test
    void allowsDuplicateNamesWithDistinctIdsAndTrimsFields() {
        Patron firstPatron = lib.patrons.registerPatron(" Ada ", " Lee ", MembershipType.BASIC, " 555-0100 ");
        Patron secondPatron = lib.patrons.registerPatron(" Ada ", " Lee ", MembershipType.PREMIUM, null);

        assertTrue(firstPatron.id() > 0 && secondPatron.id() > 0);
        assertNotEquals(firstPatron.id(), secondPatron.id());
        assertEquals("Ada", firstPatron.firstName());
        assertEquals("Lee", firstPatron.lastName());
        assertEquals("555-0100", firstPatron.phone());
        assertTrue(firstPatron.active());
        assertNull(secondPatron.phone());
        assertEquals(List.of(Lib.describe(firstPatron), Lib.describe(secondPatron)),
                lib.patrons.listPatrons().stream().map(Lib::describe).toList());
        assertEquals(Lib.describe(firstPatron), Lib.describe(lib.patrons.findPatronById(firstPatron.id())));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void blankPhoneIsAbsent(String phone) {
        assertNull(lib.patrons.registerPatron("Ada", "Lee", MembershipType.BASIC, phone).phone());
    }

    @Test
    void displayNameThroughPersonReference() {
        Person person = lib.patrons.registerPatron("Ada", "Lee", MembershipType.BASIC, null);
        assertTrue(person.getDisplayName().contains("Ada"));
        assertTrue(person.getDisplayName().contains("Lee"));
    }

    // PAT-02
    static Stream<Arguments> invalidProfiles() {
        return Stream.of(
                Arguments.of(null, "Lee", MembershipType.BASIC),
                Arguments.of("  ", "Lee", MembershipType.BASIC),
                Arguments.of("Ada", null, MembershipType.BASIC),
                Arguments.of("Ada", " ", MembershipType.BASIC),
                Arguments.of("Ada", "Lee", null));
    }

    @ParameterizedTest
    @MethodSource("invalidProfiles")
    void registerRejectsInvalidProfile(String first, String last, MembershipType type) {
        lib.patron(MembershipType.BASIC);
        lib.assertRejected(InvalidInputException.class,
                () -> lib.patrons.registerPatron(first, last, type, "555"));
    }

    @ParameterizedTest
    @MethodSource("invalidProfiles")
    void updateRejectsInvalidProfile(String first, String last, MembershipType type) {
        Patron patron = lib.patron(MembershipType.BASIC);
        lib.assertRejected(InvalidInputException.class,
                () -> lib.patrons.updatePatron(patron.id(), first, last, type, "555"));
    }

    @Test
    void unknownPatronFailsLookupEditAndDeactivation() {
        lib.patron(MembershipType.BASIC);
        lib.assertRejected(EntityNotFoundException.class, () -> lib.patrons.findPatronById(999));
        lib.assertRejected(EntityNotFoundException.class,
                () -> lib.patrons.updatePatron(999, "Ada", "Lee", MembershipType.BASIC, null));
        lib.assertRejected(EntityNotFoundException.class, () -> lib.patrons.deactivatePatron(999));
    }

    // PAT-03
    @Test
    void editDuringLoanKeepsIdentityActivityAndHistory() {
        Patron old = lib.patrons.registerPatron("Pat", "Tester", MembershipType.BASIC, "555-0100");
        int copy = lib.addA().firstCopy().copyId();
        Loan loan = lib.checkout(old, copy);

        Patron updated = lib.patrons.updatePatron(old.id(), " Grace ", " Hopper ", MembershipType.PREMIUM, "  ");

        assertEquals(old.id(), updated.id());
        assertEquals("Grace", updated.firstName());
        assertEquals("Hopper", updated.lastName());
        assertEquals(MembershipType.PREMIUM, updated.membershipType());
        assertNull(updated.phone());
        assertTrue(updated.active());
        assertEquals("Pat", old.firstName(), "earlier snapshot must not change");
        assertEquals(loan, lib.desk.history(old.id()).getFirst().loan());
        lib.assertConsistent();
    }

    // PAT-04 and review focus 4
    @Test
    void deactivatedPatronKeepsReturnLossEditAndHistoryButCannotBorrow() {
        var addedBook = lib.addA();
        int second = lib.books.addCopy(addedBook.book().bookId()).copyId();
        int copyB1 = lib.addB().firstCopy().copyId();
        Patron patron = lib.patron(MembershipType.BASIC);
        Loan first = lib.checkout(patron, addedBook.firstCopy().copyId());
        Loan secondLoan = lib.checkout(patron, second);

        lib.patrons.deactivatePatron(patron.id());

        assertFalse(lib.patrons.findPatronById(patron.id()).active());
        lib.assertRejected(InvalidInputException.class, () -> lib.checkout(patron, copyB1));
        lib.assertRejected(InvalidInputException.class, () -> lib.patrons.deactivatePatron(patron.id()));

        Patron edited = lib.patrons.updatePatron(patron.id(), "New", "Name", MembershipType.PREMIUM, "555");
        assertFalse(edited.active(), "edit must not reactivate");
        lib.assertRejected(InvalidInputException.class, () -> lib.checkout(patron, copyB1));

        assertEquals(LoanStatus.RETURNED, lib.desk.returnLoan(first.loanId()).status());
        assertEquals(LoanStatus.LOST, lib.desk.markLost(secondLoan.loanId()).status());
        assertEquals(2, lib.desk.history(patron.id()).size());
        assertFalse(lib.patrons.findPatronById(patron.id()).active());
        lib.assertConsistent();
    }
}
