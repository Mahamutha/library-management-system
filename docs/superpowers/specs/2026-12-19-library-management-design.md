# Library management system: approved design

This standalone application manages the catalog and lending at one library branch. The console shows the patron's current loan count and available copy IDs during checkout. It explains missing prerequisites before asking for unavailable IDs. Entering `0` at copy selection cancels checkout without creating a loan.

The application appends event logs to `application.log` in the working directory. If this file cannot open, the application warns the operator and uses the console instead.

## Scope and architecture

Use Java 21, Gradle 9.2.0, JUnit Jupiter 5.10.0 and `java.util.logging`. A librarian operates a single-threaded console. Start each session with empty in-memory collections. No database, server, external APIs, fines, authentication, branches, reservations or recommendations in version 1.

Use `com.learning.library` as the new base package. Separate physical copies from editions so that borrowing one copy does not block borrowing another. Keep a single edition record rather than repeating bibliographic details for each copy. Do not use counters alone: the librarian needs to identify the copy that came back.

```mermaid
classDiagram
    Person <|-- Patron
    Person <|-- Librarian
    Book "1" -- "1..*" BookCopy : describes
    Patron "1" -- "0..*" Loan : borrows
    BookCopy "1" -- "0..*" Loan : history
    Main ..> LibraryConsole : creates
    LibraryConsole --> ConsolePrinter : formats results
    LibraryConsole --> BookService
    LibraryConsole --> PatronService
    LibraryConsole --> LendingDesk
    BookService --> BookRepository
    PatronService --> PatronRepository
    LendingDesk --> BookService
    LendingDesk --> PatronService
    LendingDesk --> LoanRepository
    LendingDesk ..> BookSearchStrategy : accepts search criteria
    BookService ..> BookSearchStrategy : matches editions
    class BookSearchStrategy {
        <<interface>>
        +matches(Book book) boolean
    }
    BookSearchStrategy <|.. TitleContains
    BookSearchStrategy <|.. AuthorContains
    BookSearchStrategy <|.. IsbnEquals
```

`Person` encapsulates immutable identity, first and last names and optional phone. `Patron` adds activity and membership type. `Librarian` adds an employee code. Both override `getDisplayName()`. Use constructor injection and one set of repositories per session. Use increasing positive IDs per entity type, never reuse them and allow gaps. Store entities by ID in insertion-ordered maps. Index canonical ISBN to book ID. Keep IDs, relationships and loan dates immutable. Never expose mutable stored objects or live collections.

## Catalog and search

- `BookService.addBook` creates an edition and its first available copy together. Return both IDs. `addCopy` adds another physical copy with a unique ID, even to an edition with no circulating copies. `updateBook` replaces title, author and publication year after validating all three. Corrections apply to all copies and history. Do not change ISBN or IDs.
- Trim text and reject blank required fields. Publication years and optional search minimum years range from 1450 through the current year, inclusive. Use an injected `Clock` for all dates. Read today once per operation.
- Remove spaces and hyphens from ISBN. Validate ISBN-10, including final X or x, or ISBN-13 with a 978 or 979 prefix. Check the check digit. Convert ISBN-10 to its equivalent 978 ISBN-13. Use that string for exact search and uniqueness, including retired editions. A duplicate error suggests adding a copy.
- **Strategy:** `BookService` matches editions by title, author, exact ISBN or title OR author. Title and author use trimmed, case-insensitive substring matching with `Locale.ROOT`. Apply the optional minimum year once. A keyword matching both fields yields one result.
- **Facade:** `LendingDesk` coordinates workflows that depend on loans. For search, it adds copy states, circulating and available counts to matching editions and excludes editions with no circulating copies. Include fully borrowed editions. Sort by ascending edition ID. A valid miss returns an empty list. `inventory` includes every edition, copy ID, state and count. Build a temporary map of blocking loans and group copies once per query. Do not rescan every loan for every copy.
- Only an available copy can retire. Only a retired copy can reactivate. `removeBook` first checks all copies. Reject if any is borrowed or none is available. Otherwise retire all available copies together. Keep lost and retired records and history.

## Patrons and lending

`PatronService` registers, finds, lists, edits and deactivates patrons. Require both names and `BASIC` or `PREMIUM`. Allow duplicate names. Trim phone and treat blank as absent. Start active. Editing replaces all profile details without changing ID, activity or loans. Reject repeated deactivation. Inactive patrons may edit profiles, view history, return loans and report losses, but cannot borrow.

| Desk command | Rules and outcome |
| --- | --- |
| `checkout(patronId, copyId)` | Require an active patron and an available copy. Both membership types may borrow three copies, including distinct copies of the same edition. Create one active loan with today's date, due in 14 calendar days, no return date and a new loan ID. |
| `returnLoan(loanId)` | Only an active loan can become returned. Record today, free the copy and keep the old loan. A stale return cannot close a newer loan. |
| `markLost(loanId)` | Only an active loan can become lost. Leave the return date absent. Release the patron slot but keep the copy unavailable permanently. |
| `history(patronId)` | Verify patron existence. List only their loans by descending loan ID with copy ID, ISBN, current title, dates and status. A known patron without loans gets an empty list. |
| `overdueLoans()` | Return active loans whose due date is strictly before today. |

`Loan` owns the state transitions. `BookCopy` stores only retirement in addition to identity. An active loan implies `BORROWED`. A lost loan implies `LOST`. Otherwise the copy is `RETIRED` or `AVAILABLE`. Never allow more than one active or lost loan per copy. `circulating = available + borrowed`. `all = circulating + retired + lost`. Do not store mutable availability totals.

## Errors, console and delivery

Reject invalid commands before mutation. Use `EntityNotFoundException` for unknown IDs, `InvalidInputException` for invalid data and illegal actions, and its subtype `LoanLimitExceededException` for the fourth active loan. Record one `INFO` per successful change, `WARNING` per rejection or `SEVERE` per unexpected failure. Log only operation, safe IDs and reason code. Do not log names, phone numbers, raw input or whole entities.

Offer Patrons, Books, Loans, Inventory and Exit. Show copy IDs for checkout and loan IDs for returns. Explain expected errors and continue. End of input exits cleanly. Stop safely if an unexpected failure leaves state uncertain. In-memory storage cannot recover a session after a crash.

Acceptance requires the [test matrix](2026-12-19-library-management-tests.md), a working console example, a verified Gradle build and a README with setup, rules, a sample session, both patterns and an accurate Mermaid class diagram. A public GitHub repository and PR are eventual submission steps, not authorization to publish.
