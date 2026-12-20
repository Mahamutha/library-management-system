package com.learning.library.service;

import static com.learning.library.support.Lib.ISBN_A;
import static com.learning.library.support.Lib.ISBN_B;
import static com.learning.library.support.Lib.ISBN_C;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.learning.library.entity.Patron;
import com.learning.library.enums.MembershipType;
import com.learning.library.exception.InvalidInputException;
import com.learning.library.strategy.AuthorContains;
import com.learning.library.strategy.BookSearchStrategy;
import com.learning.library.strategy.IsbnEquals;
import com.learning.library.strategy.TitleContains;
import com.learning.library.support.Lib;
import com.learning.library.view.EditionView;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class SearchTest {
    private static final List<Function<String, BookSearchStrategy>> STRATEGY_FACTORIES = List.of(
            TitleContains::new, AuthorContains::new, IsbnEquals::new, BookSearchStrategy::keyword);

    private final Lib lib = new Lib();

    private List<Integer> bookIds(List<EditionView> views) {
        return views.stream().map(view -> view.book().bookId()).toList();
    }

    // SRC-01
    @Test
    void titleAndAuthorSearchAreTrimmedAndCaseInsensitive() {
        int bookId = lib.addA().book().bookId();
        lib.addB();

        assertEquals(List.of(bookId), bookIds(lib.desk.search(new TitleContains("  JAVA "), null)));
        assertEquals(List.of(bookId), bookIds(lib.desk.search(new AuthorContains("blo"), null)));
        assertTrue(lib.desk.search(new TitleContains("blo"), null).isEmpty());
        assertTrue(lib.desk.search(new AuthorContains("java"), null).isEmpty());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "\t"})
    void blankOrNullQueryIsRejectedForEveryStrategy(String query) {
        lib.addA();
        for (Function<String, BookSearchStrategy> factory : STRATEGY_FACTORIES) {
            lib.assertRejected(InvalidInputException.class,
                    () -> lib.desk.search(factory.apply(query), null));
        }
    }

    // SRC-02
    @Test
    void keywordMatchingTitleAndAuthorYieldsOneRow() {
        var gray = lib.books.addBook(ISBN_C, "Gray Hat Handbook", "Gray Smith", 2020);
        lib.books.addCopy(gray.book().bookId());
        lib.addB();

        List<EditionView> results = lib.desk.search(BookSearchStrategy.keyword("gray"), null);

        assertEquals(List.of(gray.book().bookId()), bookIds(results));
        assertEquals(2, results.getFirst().copies().size());
    }

    // SRC-03
    @ParameterizedTest
    @ValueSource(strings = {ISBN_A, "978-0-13-468599-1", "0134685997"})
    void isbnSearchFindsEditionInAnyValidForm(String query) {
        int bookId = lib.addA().book().bookId();
        assertEquals(List.of(bookId), bookIds(lib.desk.search(new IsbnEquals(query), null)));
    }

    @Test
    void validIsbnMissReturnsEmptyList() {
        lib.addA();
        assertTrue(lib.desk.search(new IsbnEquals(ISBN_B), null).isEmpty());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"978013", "", "   ", "978013468599", "97801346859912", "abcdefghij",
        "978013468599X", "9780134685992", "9770000000003"})
    void invalidIsbnSearchIsRejected(String query) {
        lib.addA();
        lib.assertRejected(InvalidInputException.class,
                () -> lib.desk.search(new IsbnEquals(query), null));
    }

    // SRC-04
    @ParameterizedTest
    @CsvSource(nullValues = "NULL", value = {
        "NULL,2", "2008,2", "2009,1", "2018,1", "2019,0"})
    void minimumYearFiltersEditions(Integer fromYear, int expectedCount) {
        int bookId = lib.addA().book().bookId();
        lib.addB();

        List<EditionView> results = lib.desk.search(new TitleContains("e"), fromYear);

        assertEquals(expectedCount, results.size());
        if (expectedCount == 1) {
            assertEquals(List.of(bookId), bookIds(results));
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1449, 2027})
    void minimumYearOutsideRangeIsRejected(int fromYear) {
        lib.addA();
        lib.assertRejected(InvalidInputException.class,
                () -> lib.desk.search(new TitleContains("e"), fromYear));
    }

    // SRC-05
    @Test
    void resultsShowAvailabilityCountsOrderedByBookId() {
        var addedA = lib.addA();
        lib.books.addCopy(addedA.book().bookId());
        var addedB = lib.addB();
        Patron firstPatron = lib.patron(MembershipType.BASIC);
        Patron secondPatron = lib.patron(MembershipType.PREMIUM);
        lib.checkout(firstPatron, addedA.firstCopy().copyId());
        lib.checkout(secondPatron, addedB.firstCopy().copyId());

        List<EditionView> results = lib.desk.search(new TitleContains("e"), null);

        assertEquals(List.of(addedA.book().bookId(), addedB.book().bookId()), bookIds(results));
        assertEquals(1, results.get(0).availableCount());
        assertEquals(2, results.get(0).circulatingCount());
        assertEquals(0, results.get(1).availableCount());
        assertEquals(1, results.get(1).circulatingCount());
    }

    @ParameterizedTest
    @CsvSource({"false", "true"})
    void editionWithNoCirculatingCopyIsHidden(boolean lost) {
        lib.addA();
        var addedB = lib.addB();
        Patron patron = lib.patron(MembershipType.BASIC);
        var loan = lib.checkout(patron, addedB.firstCopy().copyId());
        if (lost) {
            lib.desk.markLost(loan.loanId());
        } else {
            lib.desk.returnLoan(loan.loanId());
            lib.desk.retireCopy(addedB.firstCopy().copyId());
        }

        List<EditionView> results = lib.desk.search(new TitleContains("e"), null);

        assertEquals(1, results.size());
        assertEquals("Effective Java", results.getFirst().book().title());
    }

    // Review focus 2
    @Test
    void titleAndAuthorSearchIgnoreDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            var computing = lib.books.addBook(ISBN_C, "Computing", "Linus Torvalds", 2001);
            var island = lib.books.addBook(ISBN_A, "ISLAND tales", "LINDA", 2002);

            assertEquals(List.of(computing.book().bookId()),
                    bookIds(lib.desk.search(new TitleContains("COMPUTING"), null)));
            assertEquals(List.of(island.book().bookId()),
                    bookIds(lib.desk.search(new TitleContains("island"), null)));
            assertEquals(List.of(island.book().bookId()),
                    bookIds(lib.desk.search(new AuthorContains("linda"), null)));
            assertThrows(InvalidInputException.class, () -> lib.desk.search(new TitleContains(" "), null));
        } finally {
            Locale.setDefault(previous);
        }
    }
}
