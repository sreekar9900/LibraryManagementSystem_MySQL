# Test Results

All tests below were executed on the final code. Environment: OpenJDK 21 on Linux, source compiled with
`javac --release 11 -Xlint:all` (no errors, no warnings). The raw outputs are saved in `test/results/`.

## A. Automated logic tests

`test/LibraryTest.java` - plain Java program using a fixed clock and temporary folders.

```
javac -d bin src/*.java
javac -cp bin -d bin test/LibraryTest.java
java -cp bin LibraryTest
```

Result: **61 passed, 0 failed** (see `test/results/logic_tests_output.txt`).

## B. Console scenarios (real program, scripted keyboard input)

| Script | Output file |
|--------|-------------|
| `test/scenario1_main_flow.txt` | `test/results/scenario1_output.txt` |
| `test/scenario2_restart.txt` (second run on the same data folder) | `test/results/scenario2_output.txt` |
| `test/scenario3_overdue.txt` (data seeded with a transaction issued 30 days ago) | `test/results/scenario3_output.txt` |
| `test/scenario4_display.txt` (damaged data files) | `test/results/scenario4_corrupted_output.txt` |

No Java exception or stack trace appeared in any output file.

## C. The twelve required scenarios

| # | Scenario | How it was tested | Result |
|---|----------|-------------------|--------|
| 1 | Adding a book | Scenario 1 and logic tests | `[SUCCESS] Book added: B001 - 'Clean Code' (1 copy).` Data saved in `books.csv`. **Pass** |
| 2 | Adding a duplicate book | Scenario 1 and logic tests | `[ERROR] A book with ID 'B001' already exists. Book IDs must be unique.` Nothing added. **Pass** |
| 3 | Registering a student | Scenario 1 and logic tests | S001 and S002 registered. Duplicate student ID and duplicate registration number were rejected. **Pass** |
| 4 | Searching for a book | Scenario 1 and logic tests | By title and by ID: 1 found each. By author "nobody": `No books matched 'nobody'.` **Pass** |
| 5 | Issuing an available book | Scenario 1, 3 and logic tests | Transaction created with issue and due date; available quantity reduced. **Pass** |
| 6 | Issuing an unavailable book | Scenario 1 and logic tests | `[ERROR] 'Clean Code' is not available: all 1 copy is currently issued.` Quantities unchanged. **Pass** |
| 7 | Returning an issued book | Scenario 1, 2, 3 and logic tests | `[SUCCESS] Book returned successfully.` Available quantity restored. **Pass** |
| 8 | Returning an already returned book | Scenario 1 and logic tests | `[ERROR] Transaction T0001 was already returned on ...` Quantities unchanged. Never-issued ID `T9999` and empty ID also rejected. **Pass** |
| 9 | Overdue calculation | Scenario 3 and logic tests | Due 2026-10-27, returned 2026-11-12 = 16 days overdue, fine 16 x Rs. 2.00 = **Rs. 32.00**. Logic tests also checked 6 days = Rs. 12.00 and 13 days x Rs. 5.50 = Rs. 71.50. The overdue report listed the book before it was returned. **Pass** |
| 10 | Restart and saved data | Scenario 2 and logic tests | After restarting, both books, the student, the active transaction T0002 and the quantities were identical. Fine/loan settings also survived a restart. **Pass** |
| 11 | Invalid input | Scenario 1, 3 | Invalid main-menu choices (`9`, empty, `abc`), quantity `abc` / `-5` / empty, fine `abc` / `-1`, loan days `0` / `400`, `maybe` at a yes/no question: each gave a clear message and re-asked. Input ending suddenly (no more keyboard input) exited cleanly. **Pass** |
| 12 | Deleting records with outstanding transactions | Scenario 1 and logic tests | `Cannot remove Asha Rao: 1 book is still issued.` and `Cannot delete 'Clean Code': 1 copy is currently issued to students.` Records unchanged. After the book was returned, deletion with confirmation worked. **Pass** |

## D. Additional checks

| Check | Result |
|-------|--------|
| Missing data folder / files created automatically on first start | Pass |
| Empty `students.csv` handled | Pass |
| Damaged lines (garbage, non-numeric quantity, duplicate ID, unterminated quote) skipped with `[WARNING]`, valid lines kept, backup `books.csv.bak-<number>` created | Pass |
| File with Windows line endings (CRLF) and byte-order mark loads correctly | Pass |
| Title containing a comma is saved and loaded correctly | Pass |
| Wrong available quantity in `books.csv` is repaired from the issue records on start | Pass |
| Maximum 3 books per student enforced | Pass |
| Confirmation requested before deleting a book or removing a student; answering `n` changes nothing | Pass |
| `sample_data` loads and displays correctly | Pass |

## E. What was NOT tested

- The program was not opened inside the VS Code application, and `run.bat` was not executed (tests ran on Linux).
  The same `javac` / `java` commands that `run.bat` uses were executed.
- A failure while writing files (for example a full or write-protected disk) was not simulated. The code is
  written to reload the last saved data and cancel the operation in that case, but this path has not been exercised.
