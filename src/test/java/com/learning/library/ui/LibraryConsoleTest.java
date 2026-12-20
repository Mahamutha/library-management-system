package com.learning.library.ui;

import static com.learning.library.support.ConsoleRun.addBook;
import static com.learning.library.support.ConsoleRun.addCopy;
import static com.learning.library.support.ConsoleRun.checkout;
import static com.learning.library.support.ConsoleRun.lines;
import static com.learning.library.support.ConsoleRun.overdue;
import static com.learning.library.support.ConsoleRun.patronHistory;
import static com.learning.library.support.ConsoleRun.registerPatron;
import static com.learning.library.support.ConsoleRun.returnLoan;
import static com.learning.library.support.Lib.ISBN_A;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.learning.library.entity.Loan;
import com.learning.library.entity.Patron;
import com.learning.library.enums.CopyState;
import com.learning.library.enums.LoanStatus;
import com.learning.library.enums.MembershipType;
import com.learning.library.support.ConsoleRun;
import com.learning.library.support.Lib;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import java.util.logging.Level;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class LibraryConsoleTest {
    private final Lib lib = new Lib();
    private final ConsoleRun console = new ConsoleRun(lib);

    @Test
    void menusShowOneChoicePerLineAndEmptyCheckoutExplainsWhereToStart() {
        String output = console.run(lines("3", "1", "0", "4", "0"));
        assertTrue(output.lines().anyMatch(line -> line.strip().equals("1. Patrons")));
        assertTrue(output.lines().anyMatch(line -> line.strip().equals("4. Inventory")));
        assertTrue(output.contains("Books > Add book"), output);
        assertFalse(output.contains("Patron ID:"));
        assertFalse(output.contains("Copy ID:"));
        assertTrue(output.contains("Goodbye."));
        assertEquals(0, console.count(Level.INFO));
    }

    @Test
    void checkoutStopsBeforeAskingForIdsWhenLastCopyIsBorrowed() {
        var patron = lib.patron(MembershipType.BASIC);
        lib.checkout(patron, lib.addA().firstCopy().copyId());
        String output = console.run(lines("3", "1", "0", "0"));
        assertTrue(output.contains("No copies are available"), output);
        assertFalse(output.contains("Patron ID:"));
        assertFalse(output.contains("Copy ID:"));
        assertEquals(1, lib.desk.history(patron.id()).size());
        assertEquals(0, console.count(Level.INFO));
    }

    @Test
    void checkoutListsOnlyAvailableCopiesBeforeSelectionAndNamesTheBorrower() {
        var patron = lib.patron(MembershipType.PREMIUM);
        lib.checkout(patron, lib.addA().firstCopy().copyId());
        var edition = lib.addB();
        lib.desk.retireCopy(lib.books.addCopy(edition.book().bookId()).copyId());
        lib.desk.markLost(lib.checkout(patron, lib.books.addCopy(edition.book().bookId()).copyId()).loanId());
        String output = console.run(checkout("1", "2"), "0");
        int choice = output.indexOf("Enter copy ID");
        assertTrue(choice > 0, output);
        String guidance = output.substring(0, choice);
        assertTrue(guidance.contains("Pat Tester (PREMIUM)"));
        assertTrue(guidance.contains("Active loans: 1"));
        assertTrue(guidance.contains("Clean Code") && guidance.contains("Robert Martin"));
        assertFalse(guidance.contains("Effective Java"));
        assertTrue(guidance.contains("Available IDs: 2"));
        assertFalse(guidance.contains("2, 3") || guidance.contains("2, 4"));
        assertTrue(output.substring(choice).contains("Clean Code"));
        assertTrue(output.contains("Due: 2026-03-16"));
        assertEquals(CopyState.BORROWED, lib.state(2));
    }

    @Test
    void checkoutCanBeCancelledWithoutCreatingALoanOrLoggingSuccess() {
        lib.addA();
        var patron = lib.patron(MembershipType.BASIC);
        String output = console.run(checkout("1", "0"), "0");
        assertTrue(output.contains("Checkout cancelled."));
        assertFalse(output.contains("Error:"));
        assertTrue(lib.desk.history(patron.id()).isEmpty());
        assertTrue(console.records.isEmpty());
    }

    @Test
    void inventoryAndHistoryKeepLongTitlesAndSeparateTotalsFromLoanDetails() {
        String title = "An unusually long book title that must not hide its final word: CATALOG";
        int copy = lib.books.addBook(ISBN_A, title, "Some Author", 2000).firstCopy().copyId();
        var patron = lib.patron(MembershipType.BASIC);
        lib.checkout(patron, copy);
        lib.addB();
        lib.books.addCopy(2);
        String output = console.run("4", patronHistory("1"), "0");
        assertTrue(output.contains("Editions: 2") && output.contains("Copies: 3"), output);
        assertTrue(output.contains("Available: 2") && output.contains("Borrowed: 1"));
        assertTrue(output.contains("Copy ID: 1") && output.contains("BORROWED"));
        assertTrue(output.contains("Borrowing history") && output.contains("Pat Tester"));
        assertEquals(2, output.lines().filter(line -> line.contains(title)).count());
        assertTrue(output.contains("Due: 2026-03-16"));
    }

    @Test
    void inventoryReportsLostAndRetiredCountsForEachEdition() {
        var edition = lib.addA();
        var patron = lib.patron(MembershipType.BASIC);
        lib.desk.markLost(lib.checkout(patron, edition.firstCopy().copyId()).loanId());
        lib.desk.retireCopy(lib.books.addCopy(edition.book().bookId()).copyId());
        lib.addB();
        String output = console.run("4", "0");
        String firstEdition = output.substring(output.indexOf("Book ID: 1,"), output.indexOf("Book ID: 2,"));
        assertTrue(firstEdition.contains("Retired: 1") && firstEdition.contains("Lost: 1"), firstEdition);
    }

    @Test
    void checkoutGuidesRegistrationAndBlocksInactivePatronsBeforeCopySelection() {
        lib.addA();
        String empty = console.run(lines("3", "1", "0", "0"));
        assertTrue(empty.contains("Register a patron first"));
        Patron patron = lib.patron(MembershipType.BASIC);
        lib.patrons.deactivatePatron(patron.id());
        String inactive = console.run(lines("3", "1", "1", "0", "0"));
        assertTrue(inactive.contains("inactive"));
        assertFalse(inactive.contains("Enter copy ID"));
        assertEquals(0, console.count(Level.INFO));
    }

    @Test
    void checkoutLeavesTheFourthCopyAvailableAtTheLoanLimit() {
        Patron patron = lib.patron(MembershipType.BASIC);
        var edition = lib.addA();
        lib.checkout(patron, edition.firstCopy().copyId());
        for (int index = 0; index < 2; index++) {
            lib.checkout(patron, lib.books.addCopy(edition.book().bookId()).copyId());
        }
        int fourth = lib.books.addCopy(edition.book().bookId()).copyId();
        String output = console.run(checkout("1", Integer.toString(fourth)), "0");
        assertTrue(output.contains("Active loans: 3") && output.contains("Error:"));
        assertEquals(CopyState.AVAILABLE, lib.state(fourth));
        assertEquals(0, console.count(Level.INFO));
    }

    // CON-01
    @Test
    void twoPatronsBorrowDifferentCopiesDuplicateRejectedThenReturn() {
        String output = console.run(
                registerPatron("Ada", "Lee", "BASIC", ""),
                registerPatron("Bo", "Kim", "PREMIUM", ""),
                addBook(ISBN_A, "Effective Java", "Joshua Bloch", "2018"),
                addCopy("1"),
                checkout("1", "1"),
                checkout("2", "1"), // Duplicate attempt while copy 2 is still selectable.
                checkout("2", "2"),
                "4",
                returnLoan("1"),
                "4",
                patronHistory("1"),
                "0");

        for (String expected : new String[] {"Patron ID: 1", "Patron ID: 2", "Book ID: 1", "Copy ID: 1",
            "Copy ID: 2", "Loan ID: 1", "Loan ID: 2", "2026-03-02", "2026-03-16", "ACTIVE", "Error:",
            "Available: 1", "Borrowed: 1", "RETURNED"}) {
            assertTrue(output.contains(expected), "missing '" + expected + "' in:\n" + output);
        }
        assertTrue(output.contains("Copy 1 is not available"), output);
        assertEquals(1, console.count(Level.WARNING));
        assertFalse(output.contains("Loan ID: 3"));
        assertEquals(LoanStatus.RETURNED, lib.desk.history(1).getFirst().loan().status());
        assertEquals(LocalDate.of(2026, 3, 2), lib.desk.history(1).getFirst().loan().returnDate());
        assertEquals(LoanStatus.ACTIVE, lib.desk.history(2).getFirst().loan().status());
        assertEquals(1, lib.desk.history(1).size());
        assertEquals(1, lib.desk.history(2).size());
    }

    // CON-02
    static Stream<String> malformedInteractions() {
        return Stream.of(
                lines("abc", "9"),
                lines("1", "abc", "0"),
                lines("2", "99", "0"),
                lines("3", "-1", "0"),
                lines("1", "3", "99", "0"),
                lines("1", "3", "abc", "0"),
                lines("3", "2", "99", "0"),
                lines("3", "2", "abc", "0"),
                lines("3", "1", "0"), // Empty catalog: no ID prompts.
                lines("2", "2", "abc", "0"),
                lines("1", "1", "", "Lee", "BASIC", "x", "0"),
                lines("1", "1", "Ada", "", "BASIC", "x", "0"),
                lines("1", "1", "Ada", "Lee", "GOLD", "x", "0"),
                lines("2", "1", "123", "Title", "Author", "2000", "0"),
                lines("2", "1", ISBN_A, "", "Author", "2000", "0"),
                lines("2", "1", ISBN_A, "Title", "Author", "abc", "0"),
                lines("2", "1", ISBN_A, "Title", "Author", "1449", "0"),
                lines("2", "1", ISBN_A, "Title", "Author", "2027", "0"),
                lines("2", "4", "9", "x", "x", "0"));
    }

    @ParameterizedTest
    @MethodSource("malformedInteractions")
    void recoversFromBadInputAndAcceptsLaterValidCommand(String badInput) {
        String output = console.run(badInput, registerPatron("Ada", "Lee", "BASIC", ""), "0");

        int errorAt = output.indexOf("Error:");
        assertTrue(errorAt >= 0, "expected an error message in:\n" + output);
        assertTrue(output.indexOf("Patron ID: 1") > errorAt, "valid command must succeed after error");
        assertEquals(1, lib.patrons.listPatrons().size());
        assertTrue(lib.desk.inventory().isEmpty(), "failed add must not save a partial record");
    }

    @ParameterizedTest
    @CsvSource({"1,alpha,1", "2,gamma,2", "3,9780132350884,2", "4,beta,1;2"})
    void searchModesUseTheirOwnField(String mode, String query, String expectedBookIds) {
        lib.books.addBook(ISBN_A, "Alpha Tales", "Beta Writer", 2018);
        lib.books.addBook(Lib.ISBN_B, "Beta Notes", "Gamma Author", 2008);

        String output = console.run(lines("2", "4", mode, query, "", "0"), "0");

        for (String bookId : new String[] {"1", "2"}) {
            assertEquals(List.of(expectedBookIds.split(";")).contains(bookId),
                    output.contains("Book ID: " + bookId + ","), "book " + bookId + " in:\n" + output);
        }
    }

    @Test
    void successfulEditDeactivateRetireReactivateRemoveAndLossAreWiredAndLoggedOnce() {
        var addedA = lib.addA();                                   // book 1, copy 1
        int copyA2 = lib.books.addCopy(addedA.book().bookId()).copyId(); // copy 2
        var addedB = lib.addB();                                   // book 2, copy 3
        Patron patron = lib.patron(MembershipType.BASIC);
        Loan loan = lib.checkout(patron, addedA.firstCopy().copyId());

        String output = console.run(
                lines("3", "3", String.valueOf(loan.loanId()), "0"),
                lines("2", "3", "1", "New Title", "New Author", "2019", "0"),
                lines("2", "5", String.valueOf(copyA2), "0"),
                lines("2", "6", String.valueOf(copyA2), "0"),
                lines("2", "7", String.valueOf(addedB.book().bookId()), "0"),
                lines("1", "4", "1", "Grace", "Hopper", "PREMIUM", "", "0"),
                lines("1", "5", "1", "0"),
                "0");

        for (String confirmation : new String[] {"Marked lost.", "Book updated.", "Copy 2 retired.",
            "Copy 2 reactivated.", "Book 2 removed from circulation.", "Patron updated.",
            "Patron 1 deactivated."}) {
            assertTrue(output.contains(confirmation), "missing '" + confirmation + "' in:\n" + output);
        }
        assertFalse(output.contains("Error:"), output);
        assertEquals(7, console.count(Level.INFO), console.logText());
        assertEquals(0, console.count(Level.WARNING), console.logText());
        assertEquals(CopyState.LOST, lib.state(addedA.firstCopy().copyId()));
        assertEquals(CopyState.AVAILABLE, lib.state(copyA2));
        assertEquals(CopyState.RETIRED, lib.state(addedB.firstCopy().copyId()));
        assertEquals("New Title", lib.edition(1).book().title());
        Patron stored = lib.patrons.findPatronById(patron.id());
        assertEquals("Grace", stored.firstName());
        assertEquals(MembershipType.PREMIUM, stored.membershipType());
        assertFalse(stored.active());
    }

    @ParameterizedTest
    @ValueSource(strings = {"9\n0", "1\n9\n0\n0"})
    void invalidMenuChoiceLogsOneWarning(String script) {
        String output = console.run(script);

        assertTrue(output.contains("Error:"), output);
        assertEquals(1, console.count(Level.WARNING), console.logText());
        assertEquals(0, console.count(Level.INFO), console.logText());
    }

    @Test
    void unknownLoanReturnAndLostShowOnlyErrorsWithoutSuccessConfirmation() {
        String output = console.run("3\n2\n999\n3\n999\n0\n0");

        assertEquals(2, output.split("Error:", -1).length - 1, output);
        assertFalse(output.contains("Returned."), output);
        assertFalse(output.contains("Marked lost."), output);
        assertEquals(0, console.count(Level.INFO), console.logText());
    }

    // CON-03
    @Test
    void overdueAndHistoryViewsMatchServices() {
        int copyId = lib.addA().firstCopy().copyId();
        Patron patron = lib.patron(MembershipType.BASIC);
        Loan loan = lib.checkout(patron, copyId);

        lib.clock.set(LocalDate.of(2026, 3, 16));
        assertFalse(console.run(overdue(), "0").contains("Loan ID:"));

        lib.clock.set(LocalDate.of(2026, 3, 17));
        String overdueOutput = console.run(overdue(), "0");
        assertEquals(1, lib.desk.overdueLoans().size());
        assertTrue(overdueOutput.contains("Loan ID: " + loan.loanId()));
        assertTrue(overdueOutput.contains(loan.dueDate().toString()));

        String historyOutput = console.run(patronHistory(String.valueOf(patron.id())), "0");
        assertTrue(historyOutput.contains("Loan ID: " + loan.loanId()));
        assertTrue(historyOutput.contains("Effective Java"));
        assertTrue(historyOutput.contains(ISBN_A));
        assertTrue(historyOutput.contains("ACTIVE"));
    }

    @Test
    void freshSessionStartsEmptyWithIdsFromOne() {
        console.run(registerPatron("Ada", "Lee", "BASIC", ""), addBook(ISBN_A, "T", "A", "2000"), "0");

        ConsoleRun restarted = new ConsoleRun(new Lib());
        String inventory = restarted.run("4", "0");
        assertFalse(inventory.contains("Book ID:"));
        assertTrue(restarted.lib.patrons.listPatrons().isEmpty());
        String registered = restarted.run(registerPatron("Zoe", "Ng", "PREMIUM", ""), "0");
        assertTrue(registered.contains("Patron ID: 1"));
    }

    // Review focus 1
    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "1",
        "1\n1",
        "1\n1\nAda",
        "1\n1\nAda\nLee",
        "1\n1\nAda\nLee\nBASIC",
        "2\n1\n9780134685991\nTitle\nAuthor",
        "3\n1\n1"})
    void endOfInputExitsCleanlyWithoutSavingPartialRecords(String partialScript) {
        assertDoesNotThrow(() -> console.run(partialScript));

        assertTrue(lib.patrons.listPatrons().isEmpty());
        assertTrue(lib.desk.inventory().isEmpty());
        assertEquals(0, console.count(Level.SEVERE));
    }
}
