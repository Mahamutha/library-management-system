# Library management system: acceptance matrix

The 36 scenarios below restate the approved [design](2026-12-19-library-management-design.md) for this standalone project. They are test definitions, not test results. Use JUnit 5 parameterized tests for variants.

Use fresh repositories and a clock set to 2026-03-02 UTC. Capture generated IDs. Edition A is Effective Java by Joshua Bloch (2018, `9780134685991`), with copies A1 and A2 as needed. Edition B is Clean Code by Robert Martin (2008, `9780132350884`), with copy B1. P1 is BASIC and P2 is PREMIUM.

On each rejection assert the exception type and compare profiles, inventory, histories and overdue results before and after at the same time. No business record may change. Expect `EntityNotFoundException` for unknown IDs, `LoanLimitExceededException` at the loan limit and `InvalidInputException` otherwise.

| ID | Scenario and expected behavior |
| --- | --- |
| CAT-01 | Add A with padded title and author. Both IDs are positive, metadata is trimmed and one copy is available. |
| CAT-02 | Accept spaced and hyphenated A, `0-13-468599-7`, `080442957X`, `080442957x` and `9791032300008`. X forms normalize to `9780804429573`. |
| CAT-03 | Reject null, blank, 12 or 14 digits, letters, `978013468599X`, `9780134685992` and `9770000000003` for add and search. |
| CAT-04 | Reject a duplicate A as `0134685997`, including after retirement. Suggest adding a copy instead. |
| CAT-05 | Add and edit reject missing title or author and years 1449 and 2027. Accept 1450 and 2026. |
| CAT-06 | Add distinct available copies, even after every copy is retired or lost. Reject unknown edition. |
| CAT-07 | Edit A during a loan. Both copies, search and history show corrected details. Preserve ISBN, IDs, dates and status. Reject unknown edition. |
| CAT-08 | Retire available and reactivate retired. Reject repeated commands, borrowed or lost copies and unknown IDs. |
| CAT-09 | Remove A with available, lost and retired copies. Retire only available copies. Hide A from search but preserve history and inventory. Reject repeat. |
| CAT-10 | Remove A with A1 available and A2 borrowed. Reject without retiring A1. Reject unknown edition. |
| SRC-01 | Title `  JAVA ` and author `blo` find A. Swapping fields gives no results. Reject blank and null. |
| SRC-02 | Keyword `gray` matches both fields of one two-copy edition. Return one row. |
| SRC-03 | Exact, hyphenated and ISBN-10 searches find A. A valid miss returns empty. Reject `978013`. |
| SRC-04 | Title `e` with minimum year absent, 2008, 2009, 2018 and 2019 returns both, both, A, A and none. Reject 1449 and 2027. |
| SRC-05 | Lend A1 and B1. Results show A with 1 of 2 available and B with 0 of 1, ordered by book ID. Hide B after retirement or loss. |
| SRC-06 | Empty inventory becomes four copies with one of each state. Circulating count is two. Search shows one edition. |
| PAT-01 | Repeated padded names allowed. IDs are distinct. List and lookup show active patrons, trimmed names and optional trimmed phone. |
| PAT-02 | Reject registration and edits without both names and type. Unknown lookup, edit and deactivation fail. |
| PAT-03 | Change names and type and clear phone during a loan. Keep identity, activity and history. |
| PAT-04 | Deactivate with two loans. Reject checkout and repeated deactivation. Permit edit, return, loss and history without reactivation. |
| PAT-05 | P1 sees only their lost, active and returned loans in descending ID order with all details. Distinguish unknown from empty. |
| LND-01 | Checkouts on 2026-03-02, 2026-02-20, 2028-02-20 and 2026-12-25 are due 2026-03-16, 2026-03-06, 2028-03-05 and 2027-01-08. Active receipt has no return date. |
| LND-02 | P1 borrows A1. Reject both patrons trying A1 again. Permit P2 to borrow A2. |
| LND-03 | Reject unknown patron or copy, inactive patron and retired or lost copy. Checkout uses A2's copy ID even if it equals B's edition ID. |
| LND-04 | For both membership types allow A1, A2 and B1. Reject a fourth until a return or loss frees a slot. |
| LND-05 | Borrow March 2, return March 7, lend to P2. Reject return and loss on the old ID. Keep both records and the correct return date. |
| LND-06 | Loss has no return date. Reject repeated loss, return, checkout, retirement and reactivation. Unknown loan IDs fail. |
| LND-07 | Active loan due March 16 appears overdue on March 17 only, not March 15 or 16. Closed loans never appear. |
| LND-08 | Borrow, return, reborrow and lose A1. Retire and reactivate A2. Add A3 and remove A. Verify counts, increasing IDs and one blocking loan per copy after each command. |
| LND-09 | Earlier results are immutable snapshots. Neither client changes nor subsequent valid commands alter prior snapshots. |
| LOG-01 | Capture one INFO per successful change and one WARNING per rejected command. Verify operation, safe IDs and reason, without duplicate events. |
| LOG-02 | Names, phone, malformed raw input and entity contents never appear in log messages, parameters or formatted output. |
| LOG-03 | A failing clock before a write produces one SEVERE event, no success receipt, no change and a controlled stop. |
| CON-01 | Script two patrons borrowing different copies of A. Reject a duplicate. Return A1. Show copy and loan IDs, dates, 1 available, 1 borrowed and retained history. |
| CON-02 | Recover from malformed menu choices, unknown and nonnumeric IDs, blank names, invalid type, ISBN and year. Accept a later valid command. |
| CON-03 | Overdue and history views match the services. EOF exits cleanly. Restart with empty data. |

Manual checks: follow the README setup from a clean folder, compare the class diagram with the code and confirm the documented console example. Inspect release files for private data before any separately approved publication.
