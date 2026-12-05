# Library Management System

A console-based Library Management System written in **Java** using Object-Oriented Programming.
It manages books, students, book issuing and returning, overdue fines and reports. All data is saved in
plain CSV files, so nothing is lost when the program is closed.

*Undergraduate (B.Tech) project - no database and no external libraries are needed.*

---

## 1. Problem Statement

Many small libraries still record books and borrowers on paper or in scattered spreadsheets. This causes
duplicate entries, wrong stock counts, forgotten due dates and unfair or missing fines. A simple program is
needed that keeps one reliable record of every book, every student and every issue/return transaction.

## 2. Objectives

- Keep an accurate catalogue of books with available and issued quantities.
- Register students and allow only registered students to borrow.
- Issue and return books while keeping quantities always correct.
- Detect overdue books and calculate a configurable fine.
- Prevent invalid operations (duplicates, unavailable books, double returns, deleting records still in use).
- Save everything to files and reload it on the next start.
- Never crash because of wrong keyboard input.

## 3. Technologies Used

| Item | Details |
|------|---------|
| Language | Java (JDK 11 or newer; developed and tested on JDK 21) |
| Style | Object-Oriented Programming, console (text) interface |
| Storage | CSV text files + one `settings.properties` file |
| Libraries | Only the standard Java library (`java.time`, `java.nio.file`, `java.util`) |
| Editor | Visual Studio Code with the Extension Pack for Java |

## 4. Features

**Book management** - add books (own ID or auto-generated `B001`, `B002`...), display all books, search by
ID / title / author, update details, delete books, see total / available / issued quantities.

**Student management** - register students (ID, name, registration number, contact), unique ID and unique
registration number, display, search, update, remove (only if the student has no outstanding books).

**Issue books** - checks the student and book exist, checks a copy is available, blocks the same student
from holding the same book twice, limits each student to 3 books at a time, records issue date and due date
(default loan period 14 days).

**Return books** - return by Transaction ID, or by Student ID + Book ID. Detects books that were never
issued and transactions already returned. Shows late-return details and the fine.

**Fines** - fine = overdue days x fine per day (default Rs. 2.00). Both the fine per day and the loan period
can be changed from *Return Book > View / Change Fine and Loan Settings* and are saved in `data/settings.properties`.

**Reports** - all books, available books, issued books, registered students, active transactions,
overdue books, library summary (total titles, total copies, available copies...) and full transaction history.

**Safety** - every input is validated (empty, wrong type, negative, out of range); destructive actions ask for
confirmation; damaged data files are handled without crashing.

## 5. Project Structure

```
LibraryManagementSystem/
|-- src/
|   |-- Book.java                    Book data and copy counting
|   |-- Student.java                 Student data
|   |-- IssueRecord.java             One issue/return transaction
|   |-- Library.java                 All business rules (no printing)
|   |-- FileManager.java             Reads/writes the CSV files
|   |-- LibraryException.java        Error type for rule violations
|   `-- LibraryManagementSystem.java Main class: menus and keyboard input
|-- data/                            Created/used by the program
|   |-- books.csv
|   |-- students.csv
|   `-- issue_records.csv            (settings.properties appears after settings are changed)
|-- sample_data/                     Optional demo data (8 books, 4 students)
|-- test/                            Test program, input scripts and saved results
|-- .vscode/                         VS Code settings for running in the terminal
|-- run.bat                          Windows shortcut: compile + run
|-- README.md
|-- RUN_INSTRUCTIONS.md
|-- TEST_RESULTS.md
`-- .gitignore
```

The six classes requested in the assignment are all present. One small extra class, `LibraryException`,
was added so that rule violations (for example "book not available") are separated from programming errors.

## 6. Class Descriptions

| Class | Responsibility |
|-------|----------------|
| `Book` | Stores ID, title, author, category, total and available quantity. Methods `issueCopy()` / `returnCopy()` change the available count and refuse impossible changes. |
| `Student` | Stores student ID, name, registration number and contact details. |
| `IssueRecord` | Stores transaction ID, student ID, book ID, issue date, due date, return date and fine. Calculates overdue days. A record without a return date is *active*. |
| `Library` | The "brain". Holds the lists of books, students and records (`ArrayList`) and enforces every rule: unique IDs, availability, duplicate-issue check, safe deletion, fine calculation, statistics. After each change it saves the files. |
| `FileManager` | Creates missing files, loads and saves the three CSV files, skips and reports damaged lines, keeps a backup of a damaged file, writes safely through a temporary file. |
| `LibraryException` | Message-carrying exception shown directly to the user. |
| `LibraryManagementSystem` | Contains `main`. Shows menus, reads input (re-asking on bad input) and calls `Library`. It contains no business rules. |

**Design idea to explain in a viva:** the *issue records are the source of truth*. When the program starts it
recomputes every book's available quantity as `total - active issues`, so even if someone edits a file by
hand the numbers are repaired automatically.

## 7. Installation Requirements

- Windows 10 / 11 (also works on macOS and Linux)
- JDK 11 or newer (JDK 17 or 21 recommended) - see `RUN_INSTRUCTIONS.md`
- Visual Studio Code + **Extension Pack for Java** (by Microsoft)

## 8. How to Run

Open the `LibraryManagementSystem` folder in VS Code, open the terminal (**Ctrl + `**) and run:

```
javac -d bin src/*.java
java -cp bin LibraryManagementSystem
```

Windows shortcut: double-click `run.bat`. Detailed steps and troubleshooting are in `RUN_INSTRUCTIONS.md`.

> Always start the program from the project root folder, because data is stored in the `data` folder next to it.

## 9. Sample Console Output

Main menu:

```
========================================
       LIBRARY MANAGEMENT SYSTEM
========================================

1. Book Management
2. Student Management
3. Issue Book
4. Return Book
5. Search Books
6. Library Reports
7. Exit

========================================
Enter your choice:
```

Issuing a book (real output):

```
---- Issue Book ----
Enter Student ID:   Student : Ravi Kumar (AP23110010002)
Enter Book ID:   Book    : 'Clean Code' by Robert Martin (available copies: 2)
  [SUCCESS] Book issued successfully.
  Transaction ID : T0002
  Issue date     : 2026-11-12
  Due date       : 2026-11-19 (7 days)
```

Late return with fine (real output):

```
  [SUCCESS] Book returned successfully.
  Transaction ID : T0001
  Student        : Asha Rao
  Book           : 'Clean Code'
  Issue date     : 2026-10-13
  Due date       : 2026-10-27
  Return date    : 2026-11-12
  *** LATE RETURN: 16 day(s) overdue ***
  Fine to collect: Rs. 32.00 (16 day(s) x Rs. 2.00 per day)
```

Overdue report (real output):

```
Txn     Student  Name             Book     Title                  Issued     Due        Status
-----------------------------------------------------------------------------------------------------------------------
T0001   S001     Asha Rao         B001     Clean Code             2026-10-13 2026-10-27 OVERDUE 16 day(s), fine so far Rs. 32.00
```

(The blank space after prompts such as `Enter Student ID:` is where you type; in the saved output files the typed
text is not echoed because the input came from a script.)

## 10. Data Storage Explanation

Data is stored in the `data` folder as text files that can be opened in Notepad or Excel.

| File | Columns |
|------|---------|
| `books.csv` | `bookId,title,author,category,totalQuantity,availableQuantity` |
| `students.csv` | `studentId,name,registrationNumber,contact` |
| `issue_records.csv` | `recordId,studentId,bookId,issueDate,dueDate,returnDate,fine` |
| `settings.properties` | `loanDays`, `finePerDay` |

- The files are created automatically if missing or empty. You never need to create them yourself.
- Dates use the format `yyyy-MM-dd`. An empty `returnDate` means the book is still issued.
- Text containing commas is stored in quotes (for example `"Quoted, Title"`).
- Every successful change saves all files immediately, so closing the window never loses data.
- If a line is damaged, it is skipped with a `[WARNING]` message and a backup copy
  (`books.csv.bak-<number>`) of the original file is kept.
- To try the program with demo data, copy the three files from `sample_data` into `data` (see `RUN_INSTRUCTIONS.md`).

## 11. Testing Details

Everything below was actually executed; the saved outputs are in `test/results/` and the summary is in
`TEST_RESULTS.md`.

1. **Logic tests** (`test/LibraryTest.java`) - 61 automated checks of the business rules using a fixed clock
   (so overdue days and fines are exact) and temporary data folders. Result: **61 passed, 0 failed**.
2. **Console scenarios** (`test/scenario*.txt`) - the real program driven by scripted keyboard input:
   invalid menu choices, empty/negative/non-numeric input, duplicates, unavailable books, double return,
   deleting records with outstanding books, restart with saved data, overdue fine, damaged data files.

All twelve scenarios required by the assignment are covered; see the table in `TEST_RESULTS.md`.

**Limits of testing:** the program was tested from a command-line terminal with Java 21 (also compiled with
`--release 11`). It was not opened inside the VS Code application itself, and `run.bat` was not executed
because the tests ran on Linux. The code uses only portable Java, so behaviour on Windows should be the same, but
please run it once on your own machine before the demonstration.

## 12. Possible Future Improvements

- Reserve a book that is currently unavailable.
- Password-protected librarian login.
- A real database such as SQLite instead of CSV files.

## 13. Graphical Interface (Swing / AWT)

`src/LibraryGUI.java` adds a window-based interface on top of the same `Library`, `FileManager`, `Book`,
`Student` and `IssueRecord` classes, so every rule (limits, fines, duplicate checks, CSV saving) is identical
to the console version. The console version still works exactly as before.

Run it with `run_gui.bat` on Windows, or:

```
javac -d bin src/*.java
java -cp bin LibraryGUI
```

Pages: Dashboard (statistics and overdue books), Books, Students, Issue & Return, Reports, Settings.

## 14. MySQL Database Storage (JDBC)

Books, students, issue records and settings can be stored in a MySQL database instead of CSV files.
The program chooses the storage when it starts:

| How you start it | Storage used |
|---|---|
| `db.properties` exists (default) | MySQL |
| `--csv` (or `--csv somefolder`) | CSV files |
| `--db other.properties` | MySQL with another settings file |
| `db.properties` deleted | CSV files in `data` |

**One-time setup**

1. Install MySQL Server and start it.
2. Create the database: run `database/schema.sql` (MySQL Workbench, or `mysql -u root -p < database/schema.sql`).
3. Download the JDBC driver (MySQL Connector/J, "Platform Independent" ZIP) from
   https://dev.mysql.com/downloads/connector/j/ and copy `mysql-connector-j-8.x.x.jar` into the `lib` folder.
4. Edit `db.properties`: set `db.user` and `db.password` (and `db.url` if MySQL is not on localhost:3306).
5. Optional: copy your existing CSV data into MySQL with `migrate_csv_to_mysql.bat`
   (it refuses to run if the database already has data), or load the demo data with `database/sample_data.sql`.
6. Run `run_gui.bat` (window) or `run.bat` (console). The sidebar footer shows which database is in use.

**Design:** `Library` only uses the `DataStore` interface. `FileManager` (CSV) and `MySqlDataStore` (MySQL/JDBC)
both implement it, so every rule behaves identically with either storage. Each save runs in one JDBC transaction
(commit, or rollback if anything fails). Tables: `books`, `students`, `issue_records`, `settings`.
There are no foreign keys because a book or student with only returned loans may be deleted and their history must remain.

**Tests:** `test/MySqlStoreTest.java` checks saving, reloading, rollback and error messages against a real MySQL
server. It EMPTIES the database it connects to, so give it a scratch database (e.g. `library_test`).
