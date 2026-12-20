package com.learning.library.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.learning.library.entity.Loan;
import com.learning.library.entity.Patron;
import com.learning.library.enums.CopyState;
import com.learning.library.enums.LoanStatus;
import com.learning.library.enums.MembershipType;
import com.learning.library.repository.BookRepository;
import com.learning.library.repository.LoanRepository;
import com.learning.library.repository.PatronRepository;
import com.learning.library.service.BookService;
import com.learning.library.service.LendingDesk;
import com.learning.library.service.PatronService;
import com.learning.library.view.CopyView;
import com.learning.library.view.EditionView;
import com.learning.library.view.HistoryEntry;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.function.Executable;

/** Fresh session fixture: repositories, clock fixed at 2026-03-02 UTC and services. */
public final class Lib {
    public static final String ISBN_A = "9780134685991";
    public static final String ISBN_B = "9780132350884";
    /** Valid ISBN-13 for extra editions. */
    public static final String ISBN_C = "9780306406157";

    public final TestClock clock = new TestClock(LocalDate.of(2026, 3, 2));
    public final BookService books;
    public final PatronService patrons;
    public final LendingDesk desk;

    public Lib() {
        books = new BookService(new BookRepository(), clock);
        patrons = new PatronService(new PatronRepository());
        desk = new LendingDesk(books, patrons, new LoanRepository(), clock);
    }

    /** Edition A: Effective Java, padded input to also exercise trimming. */
    public BookService.AddedBook addA() {
        return books.addBook(ISBN_A, " Effective Java ", " Joshua Bloch ", 2018);
    }

    /** Edition B: Clean Code. */
    public BookService.AddedBook addB() {
        return books.addBook(ISBN_B, "Clean Code", "Robert Martin", 2008);
    }

    public Patron patron(MembershipType type) {
        return patrons.registerPatron("Pat", "Tester", type, null);
    }

    public Loan checkout(Patron patron, int copyId) {
        return desk.checkout(patron.id(), copyId);
    }

    public EditionView edition(int bookId) {
        return desk.inventory().stream()
                .filter(edition -> edition.book().bookId() == bookId)
                .findFirst()
                .orElseThrow(() -> new AssertionError("edition missing in inventory: " + bookId));
    }

    public CopyState state(int copyId) {
        return desk.inventory().stream()
                .flatMap(edition -> edition.copies().stream())
                .filter(copy -> copy.copyId() == copyId)
                .map(CopyView::state)
                .findFirst()
                .orElseThrow(() -> new AssertionError("copy missing in inventory: " + copyId));
    }

    public static String describe(Patron patron) {
        return patron.id() + "|" + patron.firstName() + "|" + patron.lastName() + "|" + patron.phone() + "|"
                + patron.membershipType() + "|" + patron.active();
    }

    /** Deep string snapshot of profiles, inventory, histories and overdue loans. */
    public String snapshot() {
        List<String> out = new ArrayList<>();
        List<Patron> all = patrons.listPatrons();
        for (Patron patron : all) {
            out.add(describe(patron));
        }
        out.add(desk.inventory().toString());
        for (Patron patron : all) {
            out.add(desk.history(patron.id()).toString());
        }
        out.add(desk.overdueLoans().toString());
        return String.join("\n", out);
    }

    /** Asserts the exception type and that no business record changed. */
    public <T extends Throwable> T assertRejected(Class<T> type, Executable action) {
        String before = snapshot();
        T thrown = assertThrows(type, action);
        assertEquals(before, snapshot(), "rejected command must not change any record");
        return thrown;
    }

    /** One blocking loan per copy, state derived from loans, counts add up. */
    public void assertConsistent() {
        Map<Integer, Integer> active = new HashMap<>();
        Map<Integer, Integer> lost = new HashMap<>();
        for (Patron patron : patrons.listPatrons()) {
            for (HistoryEntry entry : desk.history(patron.id())) {
                if (entry.loan().status() == LoanStatus.ACTIVE) {
                    active.merge(entry.loan().copyId(), 1, Integer::sum);
                } else if (entry.loan().status() == LoanStatus.LOST) {
                    lost.merge(entry.loan().copyId(), 1, Integer::sum);
                }
            }
        }
        for (EditionView edition : desk.inventory()) {
            int available = 0;
            int borrowed = 0;
            int retired = 0;
            int lostCount = 0;
            for (CopyView copy : edition.copies()) {
                int activeLoans = active.getOrDefault(copy.copyId(), 0);
                int lostLoans = lost.getOrDefault(copy.copyId(), 0);
                assertTrue(activeLoans + lostLoans <= 1, "copy " + copy.copyId() + " has several blocking loans");
                if (activeLoans == 1) {
                    assertEquals(CopyState.BORROWED, copy.state());
                } else if (lostLoans == 1) {
                    assertEquals(CopyState.LOST, copy.state());
                } else {
                    assertTrue(copy.state() == CopyState.AVAILABLE || copy.state() == CopyState.RETIRED);
                }
                switch (copy.state()) {
                    case AVAILABLE -> available++;
                    case BORROWED -> borrowed++;
                    case RETIRED -> retired++;
                    case LOST -> lostCount++;
                }
            }
            assertEquals(available, edition.availableCount());
            assertEquals(available + borrowed, edition.circulatingCount());
            assertEquals(available + borrowed + retired + lostCount, edition.copies().size());
        }
    }
}
