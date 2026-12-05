import java.io.IOException;
import java.util.List;
import java.util.Properties;

/**
 * Where the library's data lives. Library only talks to this interface, so the
 * data can be kept in CSV files (FileManager) or in a MySQL database
 * (MySqlDataStore) without changing any library rules or screens.
 */
public interface DataStore {

    /** Prepares the storage (creates folders/files or database tables if missing). */
    void initialize() throws IOException;

    List<Book> loadBooks(List<String> warnings) throws IOException;

    List<Student> loadStudents(List<String> warnings) throws IOException;

    List<IssueRecord> loadRecords(List<String> warnings) throws IOException;

    /** Returns the keys "loanDays" and "finePerDay" when they have been saved. */
    Properties loadSettings(List<String> warnings) throws IOException;

    /**
     * Saves books, students and issue records together. A database implementation
     * does this in one transaction, so either everything is saved or nothing is.
     */
    void saveAll(List<Book> books, List<Student> students, List<IssueRecord> records) throws IOException;

    void saveSettings(int loanDays, double finePerDay) throws IOException;

    /** Short text for the screen, e.g. "MySQL: localhost:3306/library_db". */
    String describe();
}
