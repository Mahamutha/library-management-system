package com.learning.library.service;

import com.learning.library.entity.Book;
import com.learning.library.entity.BookCopy;
import com.learning.library.exception.EntityNotFoundException;
import com.learning.library.exception.InvalidInputException;
import com.learning.library.repository.BookRepository;
import com.learning.library.strategy.BookSearchStrategy;
import com.learning.library.util.Isbn;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

public class BookService {
    static final int EARLIEST_YEAR = 1450;

    public record AddedBook(Book book, BookCopy firstCopy) {
    }

    private final BookRepository repository;
    private final Clock clock;

    public BookService(BookRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public AddedBook addBook(String isbn, String title, String author, int publishedYear) {
        String canonicalIsbn = Isbn.normalize(isbn);
        String cleanTitle = required(title, "Title");
        String cleanAuthor = required(author, "Author");
        requireYear(publishedYear, LocalDate.now(clock));
        if (repository.findBookByIsbn(canonicalIsbn).isPresent()) {
            throw new InvalidInputException("This ISBN is already in the catalog. Add a copy instead.");
        }
        Book book = new Book(repository.nextBookId(), canonicalIsbn, cleanTitle, cleanAuthor, publishedYear);
        BookCopy copy = new BookCopy(repository.nextCopyId(), book.bookId(), false);
        repository.save(book);
        repository.save(copy);
        return new AddedBook(book, copy);
    }

    public BookCopy addCopy(int bookId) {
        requireBook(bookId);
        BookCopy copy = new BookCopy(repository.nextCopyId(), bookId, false);
        repository.save(copy);
        return copy;
    }

    public Book updateBook(int bookId, String title, String author, int publishedYear) {
        Book existing = requireBook(bookId);
        String cleanTitle = required(title, "Title");
        String cleanAuthor = required(author, "Author");
        requireYear(publishedYear, LocalDate.now(clock));
        Book updated = new Book(bookId, existing.isbn(), cleanTitle, cleanAuthor, publishedYear);
        repository.save(updated);
        return updated;
    }

    /** Returns editions accepted by the strategy and published in or after fromYear, if given. */
    public List<Book> matchingEditions(BookSearchStrategy strategy, Integer fromYear) {
        if (fromYear != null) {
            requireYear(fromYear, LocalDate.now(clock));
        }
        return repository.allBooks().stream()
                .filter(strategy::matches)
                .filter(book -> fromYear == null || book.publishedYear() >= fromYear)
                .toList();
    }

    Book requireBook(int bookId) {
        return repository.findBook(bookId)
                .orElseThrow(() -> new EntityNotFoundException("Book " + bookId + " was not found."));
    }

    BookCopy requireCopy(int copyId) {
        return repository.findCopy(copyId)
                .orElseThrow(() -> new EntityNotFoundException("Copy " + copyId + " was not found."));
    }

    List<Book> allBooks() {
        return repository.allBooks();
    }

    List<BookCopy> allCopies() {
        return repository.allCopies();
    }

    BookCopy setRetired(int copyId, boolean retired) {
        BookCopy copy = requireCopy(copyId);
        BookCopy updated = new BookCopy(copy.copyId(), copy.bookId(), retired);
        repository.save(updated);
        return updated;
    }

    private static String required(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new InvalidInputException(label + " is required.");
        }
        return value.trim();
    }

    private static void requireYear(int year, LocalDate today) {
        if (year < EARLIEST_YEAR || year > today.getYear()) {
            throw new InvalidInputException(
                    "Year must be between " + EARLIEST_YEAR + " and " + today.getYear() + ".");
        }
    }
}
