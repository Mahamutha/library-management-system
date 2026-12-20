package com.learning.library.ui;

import com.learning.library.entity.Book;
import com.learning.library.entity.Loan;
import com.learning.library.entity.Patron;
import com.learning.library.enums.CopyState;
import com.learning.library.view.EditionView;
import com.learning.library.view.HistoryEntry;
import java.io.PrintStream;
import java.util.List;
import java.util.stream.Collectors;

/** Formats the desk's read-only results without changing any library records. */
final class ConsolePrinter {
    private static final String RULE = "-".repeat(68);
    private final PrintStream output;

    ConsolePrinter(PrintStream output) {
        this.output = output;
    }

    void heading(String title) {
        output.printf("%n%s%n%s%n%s%n", RULE, title, RULE);
    }

    void menu(String title, String zeroOption, String... choices) {
        heading(title);
        for (int index = 0; index < choices.length; index++) {
            output.printf("  %d. %s%n", index + 1, choices[index]);
        }
        output.printf("  0. %s%n%n", zeroOption);
    }

    void patron(Patron patron) {
        output.printf("Patron ID: %d  |  %s  |  %s%n", patron.id(), patron.getDisplayName(),
                patron.active() ? "ACTIVE" : "INACTIVE");
        output.println("  Phone: " + (patron.phone() == null ? "Not provided" : patron.phone()));
    }

    void book(Book book) {
        output.printf("Book ID: %d, %s (%d)%n", book.bookId(), book.title(), book.publishedYear());
        output.printf("  Author: %s  |  ISBN: %s%n", book.author(), book.isbn());
    }

    void editions(String title, List<EditionView> editions) {
        heading(title);
        int total = 0;
        int available = 0;
        int borrowed = 0;
        int retired = 0;
        int lost = 0;
        for (EditionView edition : editions) {
            total += edition.copies().size();
            available += edition.availableCount();
            borrowed += edition.count(CopyState.BORROWED);
            retired += edition.count(CopyState.RETIRED);
            lost += edition.count(CopyState.LOST);
        }
        output.printf("Editions: %d  |  Copies: %d%n", editions.size(), total);
        output.printf("Available: %d  |  Borrowed: %d  |  Retired: %d  |  Lost: %d%n",
                available, borrowed, retired, lost);
        for (EditionView edition : editions) {
            output.println(RULE);
            book(edition.book());
            output.printf("  Available: %d  |  Borrowed: %d  |  Retired: %d  |  Lost: %d%n",
                    edition.availableCount(), edition.count(CopyState.BORROWED),
                    edition.count(CopyState.RETIRED), edition.count(CopyState.LOST));
            edition.copies().forEach(copy ->
                    output.printf("  Copy ID: %-8d %s%n", copy.copyId(), copy.state()));
        }
    }

    void availableCopies(List<EditionView> editions) {
        heading("Available copies");
        for (EditionView edition : editions) {
            String ids = edition.copies().stream()
                    .filter(copy -> copy.state() == CopyState.AVAILABLE)
                    .map(copy -> Integer.toString(copy.copyId()))
                    .collect(Collectors.joining(", "));
            if (!ids.isEmpty()) {
                output.printf("%s (%d) by %s%n", edition.book().title(), edition.book().publishedYear(),
                        edition.book().author());
                output.println("  Available IDs: " + ids);
            }
        }
    }

    void loan(Loan loan) {
        output.printf("Loan ID: %d  |  Patron ID: %d  |  Copy ID: %d  |  %s%n",
                loan.loanId(), loan.patronId(), loan.copyId(), loan.status());
        output.printf("  Loaned: %s  |  Due: %s", loan.loanDate(), loan.dueDate());
        if (loan.returnDate() != null) {
            output.print("  |  Returned: " + loan.returnDate());
        }
        output.println();
    }

    void history(Patron patron, List<HistoryEntry> entries) {
        heading("Borrowing history: " + patron.getDisplayName());
        if (entries.isEmpty()) {
            output.println("No loans for this patron.");
        }
        for (HistoryEntry entry : entries) {
            output.printf("%s  |  ISBN: %s%n", entry.title(), entry.isbn());
            loan(entry.loan());
            output.println(RULE);
        }
    }
}
