package com.learning.library.service;

import com.learning.library.entity.Book;
import com.learning.library.entity.BookCopy;
import com.learning.library.entity.Loan;
import com.learning.library.entity.Patron;
import com.learning.library.enums.CopyState;
import com.learning.library.enums.LoanStatus;
import com.learning.library.exception.EntityNotFoundException;
import com.learning.library.exception.InvalidInputException;
import com.learning.library.exception.LoanLimitExceededException;
import com.learning.library.repository.LoanRepository;
import com.learning.library.strategy.BookSearchStrategy;
import com.learning.library.view.CopyView;
import com.learning.library.view.EditionView;
import com.learning.library.view.HistoryEntry;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Coordinates the workflows that depend on books, patrons and loans together. */
public class LendingDesk {
    static final int MAX_ACTIVE_LOANS = 3;
    static final int LOAN_DAYS = 14;

    private final BookService books;
    private final PatronService patrons;
    private final LoanRepository loans;
    private final Clock clock;

    public LendingDesk(BookService books, PatronService patrons, LoanRepository loans, Clock clock) {
        this.books = books;
        this.patrons = patrons;
        this.loans = loans;
        this.clock = clock;
    }

    public Loan checkout(int patronId, int copyId) {
        LocalDate today = LocalDate.now(clock);
        Patron patron = patrons.findPatronById(patronId);
        BookCopy copy = books.requireCopy(copyId);
        if (!patron.active()) {
            throw new InvalidInputException("Patron " + patronId + " is inactive and cannot borrow.");
        }
        Map<Integer, Loan> blockingLoans = blockingLoansByCopy();
        if (stateOf(copy, blockingLoans) != CopyState.AVAILABLE) {
            throw new InvalidInputException("Copy " + copyId + " is not available.");
        }
        long activeLoans = loans.all().stream()
                .filter(loan -> loan.patronId() == patronId && loan.status() == LoanStatus.ACTIVE)
                .count();
        if (activeLoans >= MAX_ACTIVE_LOANS) {
            throw new LoanLimitExceededException(
                    "Patron " + patronId + " already has " + MAX_ACTIVE_LOANS + " active loans.");
        }
        Loan loan = new Loan(loans.nextId(), patronId, copyId, today, today.plusDays(LOAN_DAYS), null,
                LoanStatus.ACTIVE);
        loans.save(loan);
        return loan;
    }

    public Loan returnLoan(int loanId) {
        LocalDate today = LocalDate.now(clock);
        Loan returned = requireLoan(loanId).markReturned(today);
        loans.save(returned);
        return returned;
    }

    public Loan markLost(int loanId) {
        Loan lost = requireLoan(loanId).markLost();
        loans.save(lost);
        return lost;
    }

    public List<Loan> overdueLoans() {
        LocalDate today = LocalDate.now(clock);
        return loans.all().stream()
                .filter(loan -> loan.status() == LoanStatus.ACTIVE && loan.dueDate().isBefore(today))
                .toList();
    }

    /** Returns editions that match and still have a circulating copy. */
    public List<EditionView> search(BookSearchStrategy strategy, Integer fromYear) {
        List<Book> matches = books.matchingEditions(strategy, fromYear);
        Map<Integer, List<CopyView>> copiesByBook = copyViewsByBook();
        return matches.stream()
                .map(book -> new EditionView(book, copiesByBook.getOrDefault(book.bookId(), List.of())))
                .filter(edition -> edition.circulatingCount() > 0)
                .sorted(Comparator.comparingInt(edition -> edition.book().bookId()))
                .toList();
    }

    public List<EditionView> inventory() {
        Map<Integer, List<CopyView>> copiesByBook = copyViewsByBook();
        return books.allBooks().stream()
                .map(book -> new EditionView(book, copiesByBook.getOrDefault(book.bookId(), List.of())))
                .toList();
    }

    public List<HistoryEntry> history(int patronId) {
        patrons.findPatronById(patronId);
        return loans.all().stream()
                .filter(loan -> loan.patronId() == patronId)
                .sorted(Comparator.comparingInt(Loan::loanId).reversed())
                .map(loan -> {
                    Book book = books.requireBook(books.requireCopy(loan.copyId()).bookId());
                    return new HistoryEntry(loan, book.isbn(), book.title());
                })
                .toList();
    }

    public void retireCopy(int copyId) {
        BookCopy copy = books.requireCopy(copyId);
        if (stateOf(copy, blockingLoansByCopy()) != CopyState.AVAILABLE) {
            throw new InvalidInputException("Only an available copy can be retired.");
        }
        books.setRetired(copyId, true);
    }

    public void reactivateCopy(int copyId) {
        BookCopy copy = books.requireCopy(copyId);
        if (stateOf(copy, blockingLoansByCopy()) != CopyState.RETIRED) {
            throw new InvalidInputException("Only a retired copy can be reactivated.");
        }
        books.setRetired(copyId, false);
    }

    /** Retires every available copy of the edition, unless a copy is on loan or none is available. */
    public void removeBook(int bookId) {
        books.requireBook(bookId);
        Map<Integer, Loan> blockingLoans = blockingLoansByCopy();
        List<BookCopy> available = new ArrayList<>();
        for (BookCopy copy : books.allCopies()) {
            if (copy.bookId() != bookId) {
                continue;
            }
            CopyState state = stateOf(copy, blockingLoans);
            if (state == CopyState.BORROWED) {
                throw new InvalidInputException("Book " + bookId + " has a copy on loan.");
            }
            if (state == CopyState.AVAILABLE) {
                available.add(copy);
            }
        }
        if (available.isEmpty()) {
            throw new InvalidInputException("Book " + bookId + " has no available copy to remove.");
        }
        available.forEach(copy -> books.setRetired(copy.copyId(), true));
    }

    private Loan requireLoan(int loanId) {
        return loans.find(loanId)
                .orElseThrow(() -> new EntityNotFoundException("Loan " + loanId + " was not found."));
    }

    /** Maps each copy ID to its single active or lost loan, scanning all loans once. */
    private Map<Integer, Loan> blockingLoansByCopy() {
        Map<Integer, Loan> blocking = new HashMap<>();
        for (Loan loan : loans.all()) {
            if (loan.status() != LoanStatus.RETURNED) {
                blocking.put(loan.copyId(), loan);
            }
        }
        return blocking;
    }

    private static CopyState stateOf(BookCopy copy, Map<Integer, Loan> blockingLoans) {
        Loan blocking = blockingLoans.get(copy.copyId());
        if (blocking != null) {
            return blocking.status() == LoanStatus.ACTIVE ? CopyState.BORROWED : CopyState.LOST;
        }
        return copy.retired() ? CopyState.RETIRED : CopyState.AVAILABLE;
    }

    private Map<Integer, List<CopyView>> copyViewsByBook() {
        Map<Integer, Loan> blockingLoans = blockingLoansByCopy();
        Map<Integer, List<CopyView>> copiesByBook = new HashMap<>();
        for (BookCopy copy : books.allCopies()) {
            copiesByBook.computeIfAbsent(copy.bookId(), bookId -> new ArrayList<>())
                    .add(new CopyView(copy.copyId(), stateOf(copy, blockingLoans)));
        }
        return copiesByBook;
    }
}
