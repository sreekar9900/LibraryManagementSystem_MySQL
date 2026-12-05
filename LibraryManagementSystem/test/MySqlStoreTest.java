import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Integration test for MySqlDataStore. Needs a running MySQL server.
 *
 * WARNING: this EMPTIES all tables of the database named in the settings file.
 * Use a scratch database, never your real library_db.
 *
 *   java -cp "bin;lib/*;test-bin" MySqlStoreTest test-db.properties
 */
public class MySqlStoreTest {

    private static int passed;
    private static int failed;

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
        }
    }

    private static Clock clockOn(String date) {
        return Clock.fixed(Instant.parse(date + "T10:00:00Z"), ZoneId.of("UTC"));
    }

    public static void main(String[] args) throws Exception {
        Path config = Paths.get(args.length > 0 ? args[0] : "db.properties");
        MySqlDataStore store = MySqlDataStore.fromConfig(config);
        store.initialize();
        wipe(config);

        // ---- 1. Work through the Library, saving to MySQL ----
        Library lib = new Library(store, clockOn("2026-11-01"));
        check("Fresh database starts empty", lib.getBooks().isEmpty() && lib.getStudents().isEmpty());
        lib.addBook("", "Effective Java", "Joshua Bloch", "Programming", 2);
        lib.addBook("", "Caf\u00e9 \u20b9 Algorithms", "A. Author", "", 1);      // non-ASCII text
        lib.addStudent("", "Asha Rao", "AP23110010001", "9876543210");
        lib.addStudent("", "Ravi Kumar", "AP23110010002", "ravi@example.com");
        IssueRecord rec = lib.issueBook("S001", "B001");
        lib.issueBook("S002", "B001");
        lib.updateSettings(3.5, 7);   // applies to future loans; the two loans above keep their 14-day due date

        // ---- 2. Reload everything from MySQL with a brand-new Library ----
        Library again = new Library(store, clockOn("2026-11-30"));
        check("Books survive restart", again.getBooks().size() == 2);
        check("Students survive restart", again.getStudents().size() == 2);
        check("Issue records survive restart", again.getAllRecords().size() == 2);
        check("Non-ASCII title round-trips", again.findBook("B002").getTitle().equals("Caf\u00e9 \u20b9 Algorithms"));
        check("Available quantity saved (2 copies, 2 issued -> 0)", again.findBook("B001").getAvailableQuantity() == 0);
        check("Settings survive restart", again.getLoanDays() == 7 && again.getFinePerDay() == 3.5);
        IssueRecord loaded = again.findRecord(rec.getRecordId());
        check("Dates round-trip", loaded.getIssueDate().equals(LocalDate.of(2026, 11, 1))
                && loaded.getDueDate().equals(LocalDate.of(2026, 11, 15)) && loaded.getReturnDate() == null);
        check("No load warnings", again.getLoadWarnings().isEmpty());

        // ---- 3. Return an overdue book later: fine is stored ----
        IssueRecord returned = again.returnBook(rec.getRecordId());
        check("Fine calculated (15 days late x 3.5 = 52.50)", Math.abs(returned.getFine() - 52.5) < 0.001);
        Library third = new Library(store, clockOn("2026-11-30"));
        IssueRecord r3 = third.findRecord(rec.getRecordId());
        check("Return date and fine saved", r3.isReturned() && Math.abs(r3.getFine() - 52.5) < 0.001
                && r3.getReturnDate().equals(LocalDate.of(2026, 11, 30)));
        check("Available quantity restored", third.findBook("B001").getAvailableQuantity() == 1);

        // ---- 4. Business rules still apply ----
        boolean blocked = false;
        try {
            third.deleteBook("B001");
        } catch (LibraryException e) {
            blocked = true;
        }
        check("Cannot delete a book that is still issued", blocked);

        // ---- 5. Update, then delete rows ----
        third.updateStudent("S002", "Ravi K.", "AP23110010002", "new@example.com");
        third.returnBook("T0002");
        third.removeStudent("S002");
        third.deleteBook("B001");
        Library fourth = new Library(store, clockOn("2026-11-30"));
        check("Student removed from database", fourth.getStudents().size() == 1 && fourth.findStudent("S002") == null);
        check("Book removed from database", fourth.getBooks().size() == 1 && fourth.findBook("B001") == null);
        check("History kept after book/student deleted", fourth.getAllRecords().size() == 2);

        // ---- 6. A failed save is rolled back completely ----
        List<Book> tooBig = new ArrayList<>(fourth.getBooks());
        tooBig.add(new Book("B900", "Title one", "Author", "General", 1, 1));
        tooBig.add(new Book("B901", new String(new char[300]).replace('\0', 'x'), "Author", "General", 1, 1));
        boolean failedSave = false;
        try {
            store.saveAll(tooBig, fourth.getStudents(), fourth.getAllRecords());
        } catch (IOException e) {
            failedSave = true;
        }
        check("Save with a too-long title is rejected", failedSave);
        check("Rejected save left nothing behind (rollback)",
                new Library(store, clockOn("2026-11-30")).findBook("B900") == null);

        // ---- 7. Bad connection settings give a clear message ----
        MySqlDataStore bad = new MySqlDataStore("jdbc:mariadb://localhost:3306/library_test", "libuser", "wrong");
        String message = "";
        try {
            bad.initialize();
        } catch (IOException e) {
            message = e.getMessage();
        }
        check("Wrong password -> helpful error message", message.contains("db.password"));

        System.out.println();
        System.out.println("Result: " + passed + " passed, " + failed + " failed.");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void wipe(Path config) throws Exception {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(config)) {
            p.load(r);
        }
        try (Connection c = DriverManager.getConnection(p.getProperty("db.url"), p.getProperty("db.user"),
                p.getProperty("db.password", "")); Statement st = c.createStatement()) {
            st.executeUpdate("DELETE FROM issue_records");
            st.executeUpdate("DELETE FROM books");
            st.executeUpdate("DELETE FROM students");
            st.executeUpdate("DELETE FROM settings");
        }
    }
}
