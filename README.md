# Library Management System

A Java console application for a librarian at one branch. Register patrons, maintain the catalog, lend individual copies, accept returns and look up borrowing history. Each run starts with an empty library. Exiting clears all data.

## Run and test

Install a JDK 21 and open a terminal in the project directory. The included Gradle 9.2.0 wrapper handles the build. The first build needs network access unless Gradle and the JUnit dependencies are already cached.

```sh
./gradlew test build
./gradlew --quiet run
```

On Windows, use `gradlew.bat` instead of `./gradlew`. The HTML test report is in `build/reports/tests/test/index.html`.

## Try a checkout and return

Start a fresh session. Enter each field on its own line. Press Enter for a blank field. Use `0` to return from a submenu.

| Menu | Action | Values to enter in order |
| --- | --- | --- |
| 1 Patrons | 1 Register patron | `Sam`, `Lee`, `BASIC`, blank phone |
| 2 Books | 1 Add book | `9780134685991`, `Effective Java`, `Joshua Bloch`, `2018` |
| 2 Books | 2 Add copy | Book ID `1` |
| 3 Loans | 1 Check out a copy | Patron ID `1`, then select copy `2` from the available IDs |
| 4 Inventory | View | One copy available and one borrowed |
| 3 Loans | 2 Return a copy | Loan ID `1` |
| 3 Loans | 4 Borrowing history | Patron ID `1` |
| 4 Inventory | View again | Both copies available |

Checkout shows the patron's name, membership and active loan count before you choose a copy. Enter `0` at the copy prompt to cancel. If the catalog is empty, add a book first. If all copies are unavailable, check Inventory for their status.

After the return, the history and inventory views show the following details. Dates depend on the day you run the example.

```text
Borrowing history: Sam Lee (BASIC)
--------------------------------------------------------------------
Effective Java  |  ISBN: 9780134685991
Loan ID: 1  |  Patron ID: 1  |  Copy ID: 2  |  RETURNED
  Loaned: 2026-12-19  |  Due: 2027-01-02  |  Returned: 2026-12-19

Library inventory
--------------------------------------------------------------------
Editions: 1  |  Copies: 2
Available: 2  |  Borrowed: 0  |  Retired: 0  |  Lost: 0
--------------------------------------------------------------------
Book ID: 1, Effective Java (2018)
  Author: Joshua Bloch  |  ISBN: 9780134685991
  Available: 2  |  Borrowed: 0  |  Retired: 0  |  Lost: 0
  Copy ID: 1        AVAILABLE
  Copy ID: 2        AVAILABLE
```

Use `0` at the main menu to exit.

## Why there are three book-related IDs

- **Book ID** identifies an edition. Add an edition once and correct its title, author or publication year in one place. ISBN-10 and its equivalent ISBN-13 refer to the same edition.
- **Copy ID** identifies the physical item. A checkout uses this ID. Two patrons can borrow different copies of the same edition.
- **Loan ID** identifies a particular checkout. A return uses this ID so an old receipt cannot close a newer loan.

## Rules

- Search by title or author with a case-insensitive substring, by exact ISBN, or by a keyword in either field. The optional minimum year is inclusive. Publication years range from 1450 through the current year.
- Search includes fully borrowed editions. Inventory also shows retired and lost items. Removing an edition retires its available copies and preserves history. The request fails if any copy is on loan.
- Both BASIC and PREMIUM patrons can hold three active loans. Each loan is due in 14 calendar days. A loan becomes overdue the day after its due date.
- Deactivation prevents new loans. A deactivated patron can still return a copy. Loss closes the loan but prevents future checkout of that copy.

## Class diagram

```mermaid
classDiagram
    Person <|-- Patron
    Person <|-- Librarian
    Patron "1" -- "0..*" Loan : borrows
    Book "1" -- "1..*" BookCopy : describes
    BookCopy "1" -- "0..*" Loan : history
    Main ..> LibraryConsole : creates
    LibraryConsole --> ConsolePrinter : formats results
    LibraryConsole --> BookService
    LibraryConsole --> PatronService
    LibraryConsole --> LendingDesk
    LendingDesk --> BookService
    LendingDesk --> PatronService
    LendingDesk --> LoanRepository
    LendingDesk ..> BookSearchStrategy : accepts search criteria
    BookService --> BookRepository
    PatronService --> PatronRepository
    BookService ..> BookSearchStrategy : matches editions
    class BookSearchStrategy {
        <<interface>>
        +matches(Book book) boolean
    }
    BookSearchStrategy <|.. TitleContains
    BookSearchStrategy <|.. AuthorContains
    BookSearchStrategy <|.. IsbnEquals
```

**Strategy:** The catalog uses `BookSearchStrategy` to change how a query matches an edition. A new matcher can reuse the year filter and inventory display.

**Facade:** `LendingDesk` coordinates patron eligibility, copy availability and loan history. The console calls one operation to check out a copy. The desk derives counts from copy retirement and loan status instead of updating separate counters.

`java.util.logging` appends command outcomes to `application.log` in the working directory. If the file cannot open, the application warns you and logs to the console instead. No shell redirection is necessary. Exiting clears the library records, not the log file.

The application assumes one operator at a time. It has no database, external API, reservation queue, branch transfers or recommendations.

See the [design](docs/superpowers/specs/2026-12-19-library-management-design.md) and [acceptance scenarios](docs/superpowers/specs/2026-12-19-library-management-tests.md) for details.
