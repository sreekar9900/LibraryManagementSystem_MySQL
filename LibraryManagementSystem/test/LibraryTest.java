import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Plain-Java test program (no JUnit needed) for the business logic.
 * It uses a temporary data folder and a fixed clock, so overdue days and fines
 * can be checked exactly.
 *
 * Run (from the project root, after compiling the src folder into bin):
 *   javac -cp bin -d bin test/LibraryTest.java
 *   java -cp bin LibraryTest
 */
public class LibraryTest {

    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
        }
    }

    /** Runs an action that must be rejected with a LibraryException. */
    private static boolean rejected(ThrowingAction action) {
        try {
            action.run();
            return false;
        } catch (LibraryException e) {
            return true;
        }
    }

    private interface ThrowingAction {
        void run() throws LibraryException;
    }

    private static Clock clockOn(String date) {
        return Clock.fixed(LocalDate.parse(date).atStartOfDay(ZoneId.systemDefault()).toInstant(),
                ZoneId.systemDefault());
    }

    private static Library open(Path dir, String date) throws LibraryException {
        return new Library(new FileManager(dir.toString()), clockOn(date));
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("lms-test");
        Library lib = open(dir, "2026-01-01");

        // ---- Books ----
        Book b1 = lib.addBook("B001", "Clean Code", "Robert Martin", "Programming", 2);
        check("Add book stores all fields", b1.getTitle().equals("Clean Code") && b1.getTotalQuantity() == 2
                && b1.getAvailableQuantity() == 2);
        check("Duplicate book ID rejected", rejected(() -> lib.addBook("b001", "Other", "X", "Y", 1)));
        check("Auto-generated book ID is next free number", lib.addBook("", "Algorithms", "CLRS", "CS", 1).getId().equals("B002"));
        check("Negative quantity rejected", rejected(() -> lib.addBook("B010", "T", "A", "C", -3)));
        check("Zero quantity rejected", rejected(() -> lib.addBook("B010", "T", "A", "C", 0)));
        check("Empty title rejected", rejected(() -> lib.addBook("B010", "  ", "A", "C", 1)));
        check("Invalid ID characters rejected", rejected(() -> lib.addBook("B 1!", "T", "A", "C", 1)));
        check("Failed adds did not change the book count", lib.getBooks().size() == 2);

        // ---- Students ----
        Student s1 = lib.addStudent("S001", "Asha Rao", "AP23110010001", "9876543210");
        lib.addStudent("", "Ravi Kumar", "AP23110010002", "ravi@example.com");
        check("Student registered", s1.getName().equals("Asha Rao"));
        check("Duplicate student ID rejected", rejected(() -> lib.addStudent("s001", "Dup", "AP99999", "1")));
        check("Duplicate registration number rejected", rejected(() -> lib.addStudent("S009", "Dup", "ap23110010001", "1")));
        check("Auto-generated student ID", lib.findStudent("S002") != null);

        // ---- Search ----
        check("Search by title finds book", lib.searchBooks(Library.SEARCH_TITLE, "clean").size() == 1);
        check("Search by author finds book", lib.searchBooks(Library.SEARCH_AUTHOR, "clrs").size() == 1);
        check("Search by ID finds book", lib.searchBooks(Library.SEARCH_ID, "b002").size() == 1);
        check("Search with no match returns empty list", lib.searchBooks(Library.SEARCH_ANY, "zzz").isEmpty());
        check("Empty search text rejected", rejected(() -> lib.searchBooks(Library.SEARCH_ANY, "   ")));

        // ---- Issue ----
        IssueRecord t1 = lib.issueBook("S001", "B001");
        check("Issue creates transaction T0001", t1.getRecordId().equals("T0001"));
        check("Issue date and due date (14 days) recorded",
                t1.getIssueDate().equals(LocalDate.parse("2026-01-01")) && t1.getDueDate().equals(LocalDate.parse("2026-01-15")));
        check("Available quantity reduced after issue", lib.findBook("B001").getAvailableQuantity() == 1);
        check("Duplicate issue (same student, same book) rejected", rejected(() -> lib.issueBook("S001", "B001")));
        check("Nonexistent student rejected", rejected(() -> lib.issueBook("S999", "B001")));
        check("Nonexistent book rejected", rejected(() -> lib.issueBook("S001", "B999")));
        lib.issueBook("S001", "B002"); // the only copy of B002
        check("Issuing unavailable book rejected", rejected(() -> lib.issueBook("S002", "B002")));
        check("Quantities unchanged by rejected issues",
                lib.findBook("B001").getAvailableQuantity() == 1 && lib.findBook("B002").getAvailableQuantity() == 0);

        // ---- Delete / update protection ----
        check("Cannot delete student with issued books", rejected(() -> lib.removeStudent("S001")));
        check("Cannot delete book with issued copies", rejected(() -> lib.deleteBook("B001")));
        check("Cannot reduce quantity below issued copies",
                rejected(() -> lib.updateBook("B002", null, null, null, 0)));
        Book updated = lib.updateBook("B001", "Clean Code 2nd Ed", "", "", 5);
        check("Update keeps blank fields and adjusts available count",
                updated.getTitle().equals("Clean Code 2nd Ed") && updated.getAuthor().equals("Robert Martin")
                        && updated.getTotalQuantity() == 5 && updated.getAvailableQuantity() == 4);

        // ---- Persistence: "restart" the application ----
        Library restarted = open(dir, "2026-01-01");
        check("Books survive restart", restarted.getBooks().size() == 2);
        check("Students survive restart", restarted.getStudents().size() == 2);
        check("Active transactions survive restart", restarted.getActiveRecords().size() == 2);
        check("Quantities survive restart",
                restarted.findBook("B001").getAvailableQuantity() == 4 && restarted.findBook("B002").getAvailableQuantity() == 0);

        // ---- Return on time ----
        IssueRecord onTime = restarted.returnBook("T0002");
        check("On-time return has zero overdue days and zero fine",
                onTime.getOverdueDays(restarted.today()) == 0 && onTime.getFine() == 0.0);
        check("Quantity restored after return", restarted.findBook("B002").getAvailableQuantity() == 1);
        check("Returning the same transaction twice rejected", rejected(() -> restarted.returnBook("T0002")));
        check("Returning a never-issued transaction rejected", rejected(() -> restarted.returnBook("T9999")));
        check("Empty transaction ID rejected", rejected(() -> restarted.returnBook("")));
        check("Quantity unchanged by rejected returns", restarted.findBook("B002").getAvailableQuantity() == 1);

        // ---- Overdue: 20 days after issue = 6 days late (due after 14) ----
        Library later = open(dir, "2026-01-21");
        check("Overdue list contains late transaction", later.getOverdueRecords().size() == 1
                && later.getOverdueRecords().get(0).getRecordId().equals("T0001"));
        check("Overdue days for active record = 6", later.findRecord("T0001").getOverdueDays(later.today()) == 6);
        IssueRecord late = later.returnBook("T0001");
        check("Late return: 6 days overdue", late.getOverdueDays(later.today()) == 6);
        check("Late return: default fine 6 x Rs.2.00 = 12.00", late.getFine() == 12.0);
        check("Late return restored quantity", later.findBook("B001").getAvailableQuantity() == 5);

        // ---- Configurable fine ----
        later.updateSettings(5.5, 7);
        check("Invalid fine rejected", rejected(() -> later.updateSettings(-1.0, null)));
        check("Invalid loan period rejected", rejected(() -> later.updateSettings(null, 0)));
        IssueRecord t3 = later.issueBook("S002", "B001");
        check("New loan period (7 days) used for due date", t3.getDueDate().equals(later.today().plusDays(7)));
        Library muchLater = open(dir, "2026-02-10"); // 20 days after issue => 13 days late
        check("Settings survive restart", muchLater.getLoanDays() == 7 && muchLater.getFinePerDay() == 5.5);
        IssueRecord late2 = muchLater.returnBook(t3.getRecordId());
        check("Configured fine: 13 days x Rs.5.50 = 71.50", late2.getOverdueDays(muchLater.today()) == 13 && late2.getFine() == 71.5);

        // ---- Removal allowed when nothing is outstanding ----
        check("Student with no outstanding books can be removed", muchLater.removeStudent("S002").getId().equals("S002"));
        check("Book with no issued copies can be deleted", muchLater.deleteBook("B002").getId().equals("B002"));
        check("History is kept after removal", muchLater.getAllRecords().size() == 3);

        // ---- Per-student limit ----
        Path limitDir = Files.createTempDirectory("lms-limit");
        Library limit = open(limitDir, "2026-01-01");
        limit.addStudent("S001", "Limit Tester", "LIM001", "123");
        for (int i = 1; i <= 4; i++) {
            limit.addBook("L00" + i, "Book " + i, "Author", "Cat", 1);
        }
        limit.issueBook("S001", "L001");
        limit.issueBook("S001", "L002");
        limit.issueBook("S001", "L003");
        check("Fourth book rejected (maximum " + Library.MAX_BOOKS_PER_STUDENT + " per student)",
                rejected(() -> limit.issueBook("S001", "L004")) && limit.findBook("L004").getAvailableQuantity() == 1);

        // ---- Corrupted / missing files ----
        Path corruptDir = Files.createTempDirectory("lms-corrupt");
        Files.write(corruptDir.resolve("books.csv"), List.of(
                "bookId,title,author,category,totalQuantity,availableQuantity",
                "B001,Good Book,Author,Cat,3,3",
                "this is garbage",
                "B002,Bad Number,Author,Cat,abc,1",
                "B001,Duplicate Id,Author,Cat,1,1",
                "B003,\"Quoted, Title\",Author,Cat,2,2"), StandardCharsets.UTF_8);
        Files.write(corruptDir.resolve("students.csv"), new byte[0]); // empty file
        Library damaged = open(corruptDir, "2026-01-01");
        check("Corrupted lines skipped, valid lines kept", damaged.getBooks().size() == 2);
        check("Warnings reported for corrupted lines", damaged.getLoadWarnings().size() == 3);
        check("Quoted comma in title is read correctly", damaged.findBook("B003").getTitle().equals("Quoted, Title"));
        check("Empty students file handled", damaged.getStudents().isEmpty());
        check("Missing issue file created automatically", Files.exists(corruptDir.resolve("issue_records.csv")));
        check("Backup kept for damaged file", hasBackup(corruptDir));

        Path emptyDir = Paths.get(Files.createTempDirectory("lms-new").toString(), "does", "not", "exist");
        Library fresh = open(emptyDir, "2026-01-01");
        check("Missing data folder is created automatically",
                Files.exists(emptyDir.resolve("books.csv")) && fresh.getBooks().isEmpty());

        // ---- Tampered available quantity is repaired from the records ----
        Path tamperDir = Files.createTempDirectory("lms-tamper");
        Library t = open(tamperDir, "2026-01-01");
        t.addBook("B001", "Book", "Auth", "Cat", 3);
        t.addStudent("S001", "Name", "REG001", "123");
        t.issueBook("S001", "B001");
        Files.write(tamperDir.resolve("books.csv"), List.of(
                "bookId,title,author,category,totalQuantity,availableQuantity",
                "B001,Book,Auth,Cat,3,3"), StandardCharsets.UTF_8); // claims 3 available, but 1 is issued
        Library repaired = open(tamperDir, "2026-01-01");
        check("Wrong available quantity in file is corrected from records",
                repaired.findBook("B001").getAvailableQuantity() == 2);

        System.out.println();
        System.out.println("Result: " + passed + " passed, " + failed + " failed.");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static boolean hasBackup(Path dir) throws IOException {
        try (java.util.stream.Stream<Path> files = Files.list(dir)) {
            return files.anyMatch(p -> p.getFileName().toString().startsWith("books.csv.bak-"));
        }
    }
}
