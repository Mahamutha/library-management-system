package com.learning.library.ui;

import static com.learning.library.support.ConsoleRun.addBook;
import static com.learning.library.support.ConsoleRun.checkout;
import static com.learning.library.support.ConsoleRun.lines;
import static com.learning.library.support.ConsoleRun.registerPatron;
import static com.learning.library.support.ConsoleRun.returnLoan;
import static com.learning.library.support.Lib.ISBN_A;
import static com.learning.library.support.Lib.ISBN_C;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.learning.library.entity.Patron;
import com.learning.library.enums.MembershipType;
import com.learning.library.support.ConsoleRun;
import com.learning.library.support.Lib;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import org.junit.jupiter.api.Test;

class LoggingTest {
    private final Lib lib = new Lib();
    private final ConsoleRun console = new ConsoleRun(lib);

    // LOG-01
    @Test
    void oneInfoPerSuccessfulChangeAndOneWarningPerRejection() {
        console.run(
                registerPatron("Ada", "Lee", "BASIC", ""),
                addBook(ISBN_A, "Effective Java", "Joshua Bloch", "2018"),
                // Enter the unknown ID while a copy is still available for selection.
                checkout("1", "99"),
                checkout("1", "1"),
                returnLoan("1"),
                "0");

        assertEquals(4, console.count(Level.INFO), console.logText());
        assertEquals(1, console.count(Level.WARNING), console.logText());
        assertEquals(0, console.count(Level.SEVERE), console.logText());
        List<String> operations = console.records.stream()
                .map(record -> record.getMessage().split(" ")[0])
                .toList();
        assertEquals(List.of("operation=register-patron", "operation=add-book", "operation=checkout",
                "operation=checkout", "operation=return"), operations);
        LogRecord rejection = console.records.stream()
                .filter(record -> record.getLevel().equals(Level.WARNING))
                .findFirst()
                .orElseThrow();
        assertTrue(rejection.getMessage().contains("reason=NOT_FOUND"), rejection.getMessage());
        assertTrue(rejection.getMessage().contains("copyId=99"), rejection.getMessage());
    }

    // LOG-02
    @Test
    void logsNeverContainNamesPhoneRawInputOrEntityContents() {
        console.run(
                registerPatron("Zelda", "Quuxington", "BASIC", "555-0100"),
                addBook(ISBN_A, "Secret Opus", "Hidden Author", "2018"),
                addBook("RAWBAD-123", "Secret Opus", "Hidden Author", "2018"),
                addBook(ISBN_C, "Secret Opus", "Hidden Author", "twenty-oh-one"),
                registerPatron("Zelda", "Quuxington", "GOLDEN", "555-0100"),
                lines("1", "3", "zz-raw", "0"),
                lines("1", "4", "1", "Mirabel", "Zephyr", "PREMIUM", "555-0199", "0"),
                "0");

        assertTrue(console.records.size() >= 3, "expected log activity");
        String logs = console.logText();
        for (String secret : new String[] {"Zelda", "Quuxington", "555-0100", "555-0199", "Mirabel",
            "Zephyr", "Secret Opus", "Hidden Author", "RAWBAD-123", "twenty-oh-one", "GOLDEN", "zz-raw"}) {
            assertFalse(logs.contains(secret), "log leaks '" + secret + "':\n" + logs);
        }
    }

    // LOG-03
    @Test
    void failingClockBeforeBookWriteLogsSevereAndStopsWithoutChange() {
        lib.clock.setFailing(true);

        String output = console.run(
                addBook(ISBN_A, "Effective Java", "Joshua Bloch", "2018"),
                registerPatron("Ada", "Lee", "BASIC", ""),
                "0");
        lib.clock.setFailing(false);

        assertEquals(1, console.count(Level.SEVERE), console.logText());
        assertEquals(0, console.count(Level.INFO), console.logText());
        assertEquals(0, console.count(Level.WARNING), console.logText());
        assertFalse(output.contains("Book ID:"));
        assertTrue(lib.desk.inventory().isEmpty());
        assertTrue(lib.patrons.listPatrons().isEmpty(), "console must stop after unexpected failure");
    }

    @Test
    void failingClockBeforeCheckoutLogsSevereAndStopsWithoutChange() {
        int copyId = lib.addA().firstCopy().copyId();
        Patron patron = lib.patron(MembershipType.BASIC);
        String before = lib.snapshot();
        lib.clock.setFailing(true);

        String output = console.run(
                checkout(String.valueOf(patron.id()), String.valueOf(copyId)),
                registerPatron("Ada", "Lee", "BASIC", ""),
                "0");
        lib.clock.setFailing(false);

        assertEquals(1, console.count(Level.SEVERE), console.logText());
        assertEquals(0, console.count(Level.INFO), console.logText());
        assertEquals(0, console.count(Level.WARNING), console.logText());
        assertFalse(output.contains("Loan ID:"));
        assertEquals(before, lib.snapshot());
        String severeMessage = console.records.stream()
                .filter(record -> record.getLevel().equals(Level.SEVERE))
                .map(LogRecord::getMessage)
                .findFirst()
                .orElseThrow();
        assertTrue(severeMessage.contains("operation=checkout"), severeMessage);
        assertTrue(severeMessage.contains("patronId=" + patron.id()), severeMessage);
        assertTrue(severeMessage.contains("copyId=" + copyId), severeMessage);
        assertFalse(severeMessage.contains("operation=session"), severeMessage);
    }
}
