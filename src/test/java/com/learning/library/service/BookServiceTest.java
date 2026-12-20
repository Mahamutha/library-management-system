package com.learning.library.service;

import static com.learning.library.support.Lib.ISBN_A;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.learning.library.entity.Book;
import com.learning.library.entity.BookCopy;
import com.learning.library.entity.Loan;
import com.learning.library.entity.Patron;
import com.learning.library.enums.CopyState;
import com.learning.library.enums.LoanStatus;
import com.learning.library.enums.MembershipType;
import com.learning.library.exception.EntityNotFoundException;
import com.learning.library.exception.InvalidInputException;
import com.learning.library.strategy.TitleContains;
import com.learning.library.support.Lib;
import com.learning.library.util.Isbn;
import com.learning.library.view.EditionView;
import java.time.LocalDate;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class BookServiceTest {
    private final Lib lib = new Lib();

    // CAT-01
    @Test
    void addTrimsMetadataAndCreatesFirstAvailableCopy() {
        var added = lib.addA();
        Book book = added.book();
        BookCopy copy = added.firstCopy();

        assertTrue(book.bookId() > 0);
        assertTrue(copy.copyId() > 0);
        assertEquals("Effective Java", book.title());
        assertEquals("Joshua Bloch", book.author());
        assertEquals(2018, book.publishedYear());
        assertEquals(ISBN_A, book.isbn());
        assertEquals(book.bookId(), copy.bookId());
        assertFalse(copy.retired());
        assertEquals(1, lib.edition(book.bookId()).copies().size());
        assertEquals(CopyState.AVAILABLE, lib.state(copy.copyId()));
    }

    // CAT-02
    @ParameterizedTest
    @CsvSource({
        "978-0-13-468599-1,9780134685991",
        "' 978 0134 685991 ',9780134685991",
        "0-13-468599-7,9780134685991",
        "080442957X,9780804429573",
        "080442957x,9780804429573",
        "9791032300008,9791032300008"
    })
    void acceptsAndNormalizesValidIsbns(String input, String canonical) {
        assertEquals(canonical, Isbn.normalize(input));
        var added = lib.books.addBook(input, "Title", "Author", 2000);
        assertEquals(canonical, added.book().isbn());
    }

    // CAT-03
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "978013468599", "97801346859912", "abcdefghij",
        "978013468599X", "9780134685992", "9770000000003"})
    void rejectsInvalidIsbns(String bad) {
        assertThrows(InvalidInputException.class, () -> Isbn.normalize(bad));
        lib.assertRejected(InvalidInputException.class,
                () -> lib.books.addBook(bad, "Title", "Author", 2000));
    }

    // CAT-04
    @ParameterizedTest
    @ValueSource(strings = {"0134685997", "978-0-13-468599-1", ISBN_A})
    void rejectsDuplicateIsbnAndSuggestsAddingCopy(String duplicate) {
        lib.addA();
        var thrown = lib.assertRejected(InvalidInputException.class,
                () -> lib.books.addBook(duplicate, "Other", "Other", 2001));
        assertTrue(String.valueOf(thrown.getMessage()).toLowerCase().contains("copy"),
                "message should suggest adding a copy: " + thrown.getMessage());
    }

    @Test
    void rejectsDuplicateIsbnEvenAfterEveryCopyRetired() {
        var addedBook = lib.addA();
        lib.desk.retireCopy(addedBook.firstCopy().copyId());
        lib.assertRejected(InvalidInputException.class,
                () -> lib.books.addBook("0134685997", "Other", "Other", 2001));
    }

    // CAT-05
    static Stream<Arguments> invalidFields() {
        return Stream.of(
                Arguments.of(null, "Author", 2000),
                Arguments.of("  ", "Author", 2000),
                Arguments.of("Title", null, 2000),
                Arguments.of("Title", "  ", 2000),
                Arguments.of("Title", "Author", 1449),
                Arguments.of("Title", "Author", 2027));
    }

    @ParameterizedTest
    @MethodSource("invalidFields")
    void addRejectsInvalidFields(String title, String author, int year) {
        lib.assertRejected(InvalidInputException.class,
                () -> lib.books.addBook(ISBN_A, title, author, year));
    }

    @ParameterizedTest
    @MethodSource("invalidFields")
    void updateRejectsInvalidFields(String title, String author, int year) {
        int bookId = lib.addA().book().bookId();
        lib.assertRejected(InvalidInputException.class,
                () -> lib.books.updateBook(bookId, title, author, year));
    }

    @ParameterizedTest
    @ValueSource(ints = {1450, 2026})
    void acceptsBoundaryYearsOnAddAndUpdate(int year) {
        assertEquals(year, lib.books.addBook(ISBN_A, "Title", "Author", year).book().publishedYear());
        int bookId = lib.edition(1).book().bookId();
        assertEquals(year, lib.books.updateBook(bookId, "Title", "Author", year).publishedYear());
    }

    // Review focus 3: year boundary follows the clock without restarting
    @Test
    void yearBoundaryAdvancesWithClockOnSameInstance() {
        int bookId = lib.addA().book().bookId();
        lib.assertRejected(InvalidInputException.class,
                () -> lib.books.updateBook(bookId, "New", "Author", 2027));
        lib.assertRejected(InvalidInputException.class,
                () -> lib.desk.search(new TitleContains("e"), 2027));

        lib.clock.set(LocalDate.of(2027, 1, 1));

        assertEquals(2027, lib.books.updateBook(bookId, "New", "Author", 2027).publishedYear());
        assertEquals(1, lib.desk.search(new TitleContains("new"), 2027).size());
    }

    // CAT-06
    @Test
    void addCopyCreatesDistinctAvailableCopies() {
        var addedBook = lib.addA();
        int bookId = addedBook.book().bookId();
        BookCopy second = lib.books.addCopy(bookId);
        BookCopy third = lib.books.addCopy(bookId);

        assertNotEquals(addedBook.firstCopy().copyId(), second.copyId());
        assertNotEquals(second.copyId(), third.copyId());
        assertTrue(addedBook.firstCopy().copyId() < second.copyId() && second.copyId() < third.copyId());
        assertEquals(bookId, second.bookId());
        assertFalse(third.retired());
        assertEquals(3, lib.edition(bookId).availableCount());
    }

    @Test
    void addCopyWorksAfterEveryCopyRetiredOrLost() {
        var addedBook = lib.addA();
        int bookId = addedBook.book().bookId();
        BookCopy second = lib.books.addCopy(bookId);
        Patron patron = lib.patron(MembershipType.BASIC);
        lib.desk.retireCopy(addedBook.firstCopy().copyId());
        lib.desk.markLost(lib.checkout(patron, second.copyId()).loanId());
        assertEquals(0, lib.edition(bookId).circulatingCount());

        BookCopy fresh = lib.books.addCopy(bookId);

        assertEquals(CopyState.AVAILABLE, lib.state(fresh.copyId()));
        assertEquals(1, lib.edition(bookId).circulatingCount());
        lib.assertConsistent();
    }

    @Test
    void addCopyRejectsUnknownEdition() {
        lib.addA();
        lib.assertRejected(EntityNotFoundException.class, () -> lib.books.addCopy(999));
    }

    // CAT-07
    @Test
    void editDuringLoanCorrectsAllViewsAndKeepsIdentity() {
        var addedBook = lib.addA();
        int bookId = addedBook.book().bookId();
        BookCopy second = lib.books.addCopy(bookId);
        Patron patron = lib.patron(MembershipType.BASIC);
        Loan loan = lib.checkout(patron, addedBook.firstCopy().copyId());

        Book updated = lib.books.updateBook(bookId, " Effective Java 3rd ", " J. Bloch ", 2019);

        assertEquals(bookId, updated.bookId());
        assertEquals(ISBN_A, updated.isbn());
        assertEquals("Effective Java 3rd", updated.title());
        assertEquals("J. Bloch", updated.author());
        assertEquals(2019, updated.publishedYear());

        EditionView view = lib.edition(bookId);
        assertEquals(updated, view.book());
        assertEquals(2, view.copies().size());
        assertEquals(CopyState.BORROWED, lib.state(addedBook.firstCopy().copyId()));
        assertEquals(CopyState.AVAILABLE, lib.state(second.copyId()));
        assertEquals(1, lib.desk.search(new TitleContains("3rd"), 2019).size());

        var entry = lib.desk.history(patron.id()).getFirst();
        assertEquals("Effective Java 3rd", entry.title());
        assertEquals(ISBN_A, entry.isbn());
        assertEquals(loan, entry.loan());
        assertEquals(LoanStatus.ACTIVE, entry.loan().status());
    }

    @Test
    void updateRejectsUnknownEdition() {
        lib.addA();
        lib.assertRejected(EntityNotFoundException.class,
                () -> lib.books.updateBook(999, "T", "A", 2000));
    }
}
