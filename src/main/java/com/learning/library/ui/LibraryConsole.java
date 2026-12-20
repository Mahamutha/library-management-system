package com.learning.library.ui;

import com.learning.library.entity.Book;
import com.learning.library.entity.Loan;
import com.learning.library.entity.Patron;
import com.learning.library.enums.LoanStatus;
import com.learning.library.enums.MembershipType;
import com.learning.library.exception.EntityNotFoundException;
import com.learning.library.exception.InvalidInputException;
import com.learning.library.exception.LoanLimitExceededException;
import com.learning.library.service.BookService;
import com.learning.library.service.LendingDesk;
import com.learning.library.service.PatronService;
import com.learning.library.strategy.AuthorContains;
import com.learning.library.strategy.BookSearchStrategy;
import com.learning.library.strategy.IsbnEquals;
import com.learning.library.strategy.TitleContains;
import com.learning.library.view.EditionView;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.function.BooleanSupplier;
import java.util.logging.Logger;

/** Reads librarian commands and logs outcomes without including personal information. */
public class LibraryConsole {
    private static final String SESSION = "session";

    private interface Command {
        void run();
    }

    private static final class EndOfInput extends RuntimeException {
        EndOfInput() {
            super(null, null, false, false);
        }
    }

    private final Scanner input;
    private final PrintStream output;
    private final ConsolePrinter printer;
    private final BookService books;
    private final PatronService patrons;
    private final LendingDesk desk;
    private final Logger logger;
    private final List<String> loggedIds = new ArrayList<>();
    private String currentOperation = SESSION;

    public LibraryConsole(Scanner input, PrintStream output, BookService books, PatronService patrons,
                          LendingDesk desk, Logger logger) {
        this.input = input;
        this.output = output;
        this.printer = new ConsolePrinter(output);
        this.books = books;
        this.patrons = patrons;
        this.desk = desk;
        this.logger = logger;
    }

    public void run() {
        try {
            mainMenu();
            output.println("Goodbye.");
        } catch (EndOfInput endOfInput) {
            output.println();
            output.println("End of input. Goodbye.");
        } catch (RuntimeException failure) {
            logger.severe("operation=" + currentOperation + " reason=UNEXPECTED failure="
                    + failure.getClass().getSimpleName() + idSuffix());
            output.println("Error: an unexpected problem occurred. The session is stopping.");
        }
    }

    private void mainMenu() {
        while (true) {
            printer.menu("Library Management System", "Exit", "Patrons", "Books", "Loans", "Inventory");
            switch (readLine("Choice: ").trim()) {
                case "0" -> {
                    return;
                }
                case "1" -> patronMenu();
                case "2" -> bookMenu();
                case "3" -> loanMenu();
                case "4" -> execute("inventory", false, this::showInventory);
                default -> unknownOption();
            }
        }
    }

    private void patronMenu() {
        while (true) {
            printer.menu("Patrons", "Back to main menu", "Register patron", "List patrons",
                    "Find by ID", "Update profile", "Deactivate patron", "Borrowing history");
            switch (readLine("Choice: ").trim()) {
                case "0" -> {
                    return;
                }
                case "1" -> execute("register-patron", true, this::registerPatron);
                case "2" -> execute("list-patrons", false, this::listPatrons);
                case "3" -> execute("find-patron", false, this::findPatron);
                case "4" -> execute("update-patron", true, this::updatePatron);
                case "5" -> execute("deactivate-patron", true, this::deactivatePatron);
                case "6" -> execute("patron-history", false, this::showHistory);
                default -> unknownOption();
            }
        }
    }

    private void bookMenu() {
        while (true) {
            printer.menu("Books", "Back to main menu", "Add book", "Add copy", "Update book",
                    "Search catalog", "Retire copy", "Reactivate copy", "Remove edition from circulation");
            switch (readLine("Choice: ").trim()) {
                case "0" -> {
                    return;
                }
                case "1" -> execute("add-book", true, this::addBook);
                case "2" -> execute("add-copy", true, this::addCopy);
                case "3" -> execute("update-book", true, this::updateBook);
                case "4" -> execute("search-books", false, this::searchBooks);
                case "5" -> execute("retire-copy", true, this::retireCopy);
                case "6" -> execute("reactivate-copy", true, this::reactivateCopy);
                case "7" -> execute("remove-book", true, this::removeBook);
                default -> unknownOption();
            }
        }
    }

    private void loanMenu() {
        while (true) {
            printer.menu("Loans", "Back to main menu", "Check out a copy", "Return a copy",
                    "Report a lost copy", "Borrowing history", "Overdue loans");
            switch (readLine("Choice: ").trim()) {
                case "0" -> {
                    return;
                }
                case "1" -> execute("checkout", this::checkout);
                case "2" -> execute("return", true, this::returnLoan);
                case "3" -> execute("mark-lost", true, this::markLost);
                case "4" -> execute("loan-history", false, this::showHistory);
                case "5" -> execute("overdue", false, this::showOverdue);
                default -> unknownOption();
            }
        }
    }

    private void unknownOption() {
        execute("menu", false, () -> {
            throw new InvalidInputException("Unknown menu option.");
        });
    }

    /** Runs one command, reports expected errors and logs the outcome once. */
    private void execute(String operation, boolean changesData, Command command) {
        execute(operation, () -> {
            command.run();
            return changesData;
        });
    }

    // Guided commands can finish without a write, for example when the librarian cancels.
    private void execute(String operation, BooleanSupplier runAndReportChange) {
        loggedIds.clear();
        currentOperation = operation;
        try {
            if (runAndReportChange.getAsBoolean()) {
                logger.info("operation=" + operation + " outcome=SUCCESS" + idSuffix());
            }
        } catch (LoanLimitExceededException rejected) {
            reject(operation, "LOAN_LIMIT", rejected);
        } catch (InvalidInputException rejected) {
            reject(operation, "INVALID_INPUT", rejected);
        } catch (EntityNotFoundException rejected) {
            reject(operation, "NOT_FOUND", rejected);
        }
        // An unexpected failure skips this reset so run() can log the failing command.
        currentOperation = SESSION;
        loggedIds.clear();
    }

    private void reject(String operation, String reasonCode, RuntimeException rejected) {
        logger.warning("operation=" + operation + " outcome=REJECTED reason=" + reasonCode + idSuffix());
        output.println("Error: " + rejected.getMessage());
    }

    private String idSuffix() {
        return loggedIds.isEmpty() ? "" : " " + String.join(" ", loggedIds);
    }

    // Patron commands

    private void registerPatron() {
        String firstName = readLine("First name: ");
        String lastName = readLine("Last name: ");
        String type = readLine("Membership type (BASIC or PREMIUM): ");
        String phone = readLine("Phone (blank for none): ");
        Patron patron = patrons.registerPatron(firstName, lastName, parseType(type), phone);
        loggedIds.add("patronId=" + patron.id());
        output.println("Patron registered.");
        printer.patron(patron);
    }

    private void listPatrons() {
        List<Patron> all = patrons.listPatrons();
        if (all.isEmpty()) {
            output.println("No patrons registered.");
        }
        all.forEach(printer::patron);
    }

    private void findPatron() {
        int patronId = parseId(readLine("Patron ID: "), "patronId");
        printer.patron(patrons.findPatronById(patronId));
    }

    private void updatePatron() {
        String rawId = readLine("Patron ID: ");
        String firstName = readLine("First name: ");
        String lastName = readLine("Last name: ");
        String type = readLine("Membership type (BASIC or PREMIUM): ");
        String phone = readLine("Phone (blank for none): ");
        int patronId = parseId(rawId, "patronId");
        Patron patron = patrons.updatePatron(patronId, firstName, lastName, parseType(type), phone);
        output.println("Patron updated.");
        printer.patron(patron);
    }

    private void deactivatePatron() {
        int patronId = parseId(readLine("Patron ID: "), "patronId");
        patrons.deactivatePatron(patronId);
        output.println("Patron " + patronId + " deactivated.");
    }

    private void showHistory() {
        int patronId = parseId(readLine("Patron ID: "), "patronId");
        printer.history(patrons.findPatronById(patronId), desk.history(patronId));
    }

    // Book commands

    private void addBook() {
        String isbn = readLine("ISBN: ");
        String title = readLine("Title: ");
        String author = readLine("Author: ");
        String year = readLine("Publication year: ");
        BookService.AddedBook added = books.addBook(isbn, title, author, parseYear(year));
        loggedIds.add("bookId=" + added.book().bookId());
        loggedIds.add("copyId=" + added.firstCopy().copyId());
        output.println("Book added.");
        output.println("Book ID: " + added.book().bookId());
        output.println("Copy ID: " + added.firstCopy().copyId());
    }

    private void addCopy() {
        int bookId = parseId(readLine("Book ID: "), "bookId");
        int copyId = books.addCopy(bookId).copyId();
        loggedIds.add("copyId=" + copyId);
        output.println("Copy added.");
        output.println("Book ID: " + bookId);
        output.println("Copy ID: " + copyId);
    }

    private void updateBook() {
        String rawId = readLine("Book ID: ");
        String title = readLine("Title: ");
        String author = readLine("Author: ");
        String year = readLine("Publication year: ");
        int bookId = parseId(rawId, "bookId");
        Book book = books.updateBook(bookId, title, author, parseYear(year));
        output.println("Book updated.");
        printer.book(book);
    }

    private void searchBooks() {
        String mode = readLine("Search by (1 title, 2 author, 3 ISBN, 4 keyword): ").trim();
        String query = readLine("Search text: ");
        String rawYear = readLine("Published in or after year (blank for any): ");
        BookSearchStrategy strategy = switch (mode) {
            case "1" -> new TitleContains(query);
            case "2" -> new AuthorContains(query);
            case "3" -> new IsbnEquals(query);
            case "4" -> BookSearchStrategy.keyword(query);
            default -> throw new InvalidInputException("Search mode must be 1, 2, 3 or 4.");
        };
        Integer fromYear = rawYear.isBlank() ? null : parseYear(rawYear);
        List<EditionView> results = desk.search(strategy, fromYear);
        if (results.isEmpty()) {
            output.println("No matching books.");
        } else {
            printer.editions("Search results", results);
        }
    }

    private void retireCopy() {
        int copyId = parseId(readLine("Copy ID: "), "copyId");
        desk.retireCopy(copyId);
        output.println("Copy " + copyId + " retired.");
    }

    private void reactivateCopy() {
        int copyId = parseId(readLine("Copy ID: "), "copyId");
        desk.reactivateCopy(copyId);
        output.println("Copy " + copyId + " reactivated.");
    }

    private void removeBook() {
        int bookId = parseId(readLine("Book ID: "), "bookId");
        desk.removeBook(bookId);
        output.println("Book " + bookId + " removed from circulation.");
    }

    // Loan and inventory commands

    private boolean checkout() {
        List<EditionView> inventory = desk.inventory();
        if (inventory.isEmpty()) {
            throw new InvalidInputException("The catalog is empty. Go to Books > Add book first.");
        }
        if (inventory.stream().noneMatch(edition -> edition.availableCount() > 0)) {
            throw new InvalidInputException("No copies are available. Check Inventory for copy status.");
        }
        if (patrons.listPatrons().isEmpty()) {
            throw new InvalidInputException("Register a patron first under Patrons > Register patron.");
        }

        printer.heading("Check out a copy");
        int patronId = parseId(readLine("Patron ID: "), "patronId");
        Patron patron = patrons.findPatronById(patronId);
        long active = desk.history(patronId).stream()
                .filter(entry -> entry.loan().status() == LoanStatus.ACTIVE).count();
        output.printf("%s  |  Active loans: %d%n", patron.getDisplayName(), active);
        if (!patron.active()) {
            throw new InvalidInputException("This patron is inactive and cannot borrow.");
        }
        printer.availableCopies(inventory);
        String choice = readLine("Enter copy ID (0 to cancel): ").trim();
        if (choice.equals("0")) {
            output.println("Checkout cancelled.");
            return false;
        }
        int copyId = parseId(choice, "copyId");
        Loan loan = desk.checkout(patronId, copyId);
        loggedIds.add("loanId=" + loan.loanId());
        String title = inventory.stream()
                .filter(edition -> edition.copies().stream().anyMatch(copy -> copy.copyId() == copyId))
                .map(edition -> edition.book().title()).findFirst().orElseThrow();
        output.printf("Checked out. %s to %s%n", title, patron.getDisplayName());
        printer.loan(loan);
        return true;
    }

    private void returnLoan() {
        int loanId = parseId(readLine("Loan ID: "), "loanId");
        Loan returned = desk.returnLoan(loanId);
        output.println("Returned.");
        printer.loan(returned);
    }

    private void markLost() {
        int loanId = parseId(readLine("Loan ID: "), "loanId");
        Loan lost = desk.markLost(loanId);
        output.println("Marked lost.");
        printer.loan(lost);
    }

    private void showOverdue() {
        List<Loan> overdue = desk.overdueLoans();
        if (overdue.isEmpty()) {
            output.println("No overdue loans.");
        } else {
            printer.heading("Overdue loans");
            overdue.forEach(printer::loan);
        }
    }

    private void showInventory() {
        List<EditionView> inventory = desk.inventory();
        if (inventory.isEmpty()) {
            output.println("The catalog is empty. Go to Books > Add book to get started.");
        } else {
            printer.editions("Library inventory", inventory);
        }
    }

    // Input and parsing

    private String readLine(String prompt) {
        output.print(prompt);
        output.flush();
        if (!input.hasNextLine()) {
            throw new EndOfInput();
        }
        return input.nextLine();
    }

    private int parseId(String raw, String idName) {
        int id = parseWholeNumber(raw, idName);
        loggedIds.add(idName + "=" + id);
        return id;
    }

    private static int parseYear(String raw) {
        return parseWholeNumber(raw, "year");
    }

    private static int parseWholeNumber(String raw, String label) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException notANumber) {
            throw new InvalidInputException("Enter a whole number for " + label + ".");
        }
    }

    private static MembershipType parseType(String raw) {
        try {
            return MembershipType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            throw new InvalidInputException("Membership type must be BASIC or PREMIUM.");
        }
    }

}
