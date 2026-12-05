import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

/**
 * Stores books, students, issue records and settings in a MySQL database using JDBC.
 *
 * JDBC ideas used here: DriverManager, Connection, PreparedStatement (safe against
 * SQL injection), ResultSet, batch updates, and a transaction (commit / rollback)
 * so a save is all-or-nothing.
 *
 * Needs the MySQL Connector/J jar in the "lib" folder and a db.properties file.
 */
public class MySqlDataStore implements DataStore {

    private static final String CREATE_BOOKS =
            "CREATE TABLE IF NOT EXISTS books ("
                    + " book_id VARCHAR(20) NOT NULL PRIMARY KEY,"
                    + " title VARCHAR(100) NOT NULL,"
                    + " author VARCHAR(100) NOT NULL,"
                    + " category VARCHAR(100) NOT NULL,"
                    + " total_quantity INT NOT NULL,"
                    + " available_quantity INT NOT NULL,"
                    + " CHECK (total_quantity >= 0 AND available_quantity >= 0"
                    + "        AND available_quantity <= total_quantity)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

    private static final String CREATE_STUDENTS =
            "CREATE TABLE IF NOT EXISTS students ("
                    + " student_id VARCHAR(20) NOT NULL PRIMARY KEY,"
                    + " name VARCHAR(100) NOT NULL,"
                    + " registration_number VARCHAR(30) NOT NULL,"
                    + " contact VARCHAR(100) NOT NULL"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

    // No foreign keys on purpose: the library allows deleting a book or student whose
    // loans are all returned, and their history must stay in this table.
    private static final String CREATE_RECORDS =
            "CREATE TABLE IF NOT EXISTS issue_records ("
                    + " record_id VARCHAR(20) NOT NULL PRIMARY KEY,"
                    + " student_id VARCHAR(20) NOT NULL,"
                    + " book_id VARCHAR(20) NOT NULL,"
                    + " issue_date DATE NOT NULL,"
                    + " due_date DATE NOT NULL,"
                    + " return_date DATE NULL,"
                    + " fine DECIMAL(10,2) NOT NULL DEFAULT 0,"
                    + " INDEX idx_records_student (student_id),"
                    + " INDEX idx_records_book (book_id)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

    private static final String CREATE_SETTINGS =
            "CREATE TABLE IF NOT EXISTS settings ("
                    + " setting_key VARCHAR(50) NOT NULL PRIMARY KEY,"
                    + " setting_value VARCHAR(100) NOT NULL"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";

    private final String url;
    private final String user;
    private final String password;

    public MySqlDataStore(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /** Reads db.url, db.user and db.password from a properties file. */
    public static MySqlDataStore fromConfig(Path configFile) throws IOException {
        Properties props = new Properties();
        try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
            props.load(reader);
        }
        String url = props.getProperty("db.url", "").trim();
        if (url.isEmpty()) {
            throw new IOException(configFile + " does not contain a db.url line.");
        }
        return new MySqlDataStore(url, props.getProperty("db.user", "root").trim(),
                props.getProperty("db.password", ""));
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /** Turns a SQLException into an IOException with a hint the user can act on. */
    private IOException wrap(String action, SQLException e) {
        String msg = String.valueOf(e.getMessage()).replace('\n', ' ');
        String hint = "";
        String state = e.getSQLState() == null ? "" : e.getSQLState();
        if (msg.contains("No suitable driver")) {
            hint = " Put the MySQL Connector/J jar (mysql-connector-j-*.jar) in the lib folder.";
        } else if (e.getErrorCode() == 1049 || e.getErrorCode() == 1044) {
            hint = " The database may not exist yet (run database/schema.sql) or this user has no access to it"
                    + " - check the database name in db.url.";
        } else if (e.getErrorCode() == 1045 || state.startsWith("28")) {
            hint = " Check db.user and db.password in db.properties.";
        } else if (state.startsWith("08") || msg.contains("Communications link failure")
                || msg.contains("Connection refused")) {
            hint = " Is the MySQL server running, and is the address in db.properties correct?";
        }
        return new IOException(action + " failed: " + msg + "." + hint, e);
    }

    // ------------------------------------------------------------------
    // DataStore: setup
    // ------------------------------------------------------------------

    @Override
    public void initialize() throws IOException {
        try (Connection c = connect(); Statement st = c.createStatement()) {
            st.executeUpdate(CREATE_BOOKS);
            st.executeUpdate(CREATE_STUDENTS);
            st.executeUpdate(CREATE_RECORDS);
            st.executeUpdate(CREATE_SETTINGS);
        } catch (SQLException e) {
            throw wrap("Connecting to MySQL", e);
        }
    }

    @Override
    public String describe() {
        String text = url;
        int slashes = text.indexOf("//");
        if (slashes >= 0) {
            text = text.substring(slashes + 2);
        }
        int q = text.indexOf('?');
        if (q >= 0) {
            text = text.substring(0, q);
        }
        return "MySQL: " + text;
    }

    // ------------------------------------------------------------------
    // DataStore: loading
    // ------------------------------------------------------------------

    @Override
    public List<Book> loadBooks(List<String> warnings) throws IOException {
        String sql = "SELECT book_id, title, author, category, total_quantity, available_quantity "
                + "FROM books ORDER BY LENGTH(book_id), book_id";
        List<Book> result = new ArrayList<>();
        try (Connection c = connect(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                int total = rs.getInt("total_quantity");
                int available = Math.max(0, Math.min(rs.getInt("available_quantity"), total));
                result.add(new Book(rs.getString("book_id").toUpperCase(Locale.ROOT), rs.getString("title"),
                        rs.getString("author"), rs.getString("category"), total, available));
            }
        } catch (SQLException e) {
            throw wrap("Loading books", e);
        }
        return result;
    }

    @Override
    public List<Student> loadStudents(List<String> warnings) throws IOException {
        String sql = "SELECT student_id, name, registration_number, contact "
                + "FROM students ORDER BY LENGTH(student_id), student_id";
        List<Student> result = new ArrayList<>();
        try (Connection c = connect(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                result.add(new Student(rs.getString("student_id").toUpperCase(Locale.ROOT), rs.getString("name"),
                        rs.getString("registration_number"), rs.getString("contact")));
            }
        } catch (SQLException e) {
            throw wrap("Loading students", e);
        }
        return result;
    }

    @Override
    public List<IssueRecord> loadRecords(List<String> warnings) throws IOException {
        String sql = "SELECT record_id, student_id, book_id, issue_date, due_date, return_date, fine "
                + "FROM issue_records ORDER BY LENGTH(record_id), record_id";
        List<IssueRecord> result = new ArrayList<>();
        try (Connection c = connect(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                result.add(new IssueRecord(
                        rs.getString("record_id").toUpperCase(Locale.ROOT),
                        rs.getString("student_id").toUpperCase(Locale.ROOT),
                        rs.getString("book_id").toUpperCase(Locale.ROOT),
                        rs.getObject("issue_date", LocalDate.class),
                        rs.getObject("due_date", LocalDate.class),
                        rs.getObject("return_date", LocalDate.class),
                        rs.getDouble("fine")));
            }
        } catch (SQLException e) {
            throw wrap("Loading issue records", e);
        }
        return result;
    }

    @Override
    public Properties loadSettings(List<String> warnings) throws IOException {
        Properties props = new Properties();
        try (Connection c = connect(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT setting_key, setting_value FROM settings")) {
            while (rs.next()) {
                props.setProperty(rs.getString(1), rs.getString(2));
            }
        } catch (SQLException e) {
            throw wrap("Loading settings", e);
        }
        return props;
    }

    // ------------------------------------------------------------------
    // DataStore: saving (one transaction)
    // ------------------------------------------------------------------

    @Override
    public void saveAll(List<Book> books, List<Student> students, List<IssueRecord> records) throws IOException {
        try (Connection c = connect()) {
            c.setAutoCommit(false);
            boolean committed = false;
            try {
                syncBooks(c, books);
                syncStudents(c, students);
                syncRecords(c, records);
                c.commit();
                committed = true;
            } finally {
                if (!committed) {
                    try {
                        c.rollback();
                    } catch (SQLException ignored) {
                        // the connection is closed right after; the server discards the transaction
                    }
                }
            }
        } catch (SQLException e) {
            throw wrap("Saving data", e);
        }
    }

    private void syncBooks(Connection c, List<Book> books) throws SQLException {
        String sql = "INSERT INTO books (book_id, title, author, category, total_quantity, available_quantity) "
                + "VALUES (?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE title = VALUES(title), "
                + "author = VALUES(author), category = VALUES(category), "
                + "total_quantity = VALUES(total_quantity), available_quantity = VALUES(available_quantity)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            Set<String> keep = new HashSet<>();
            for (Book b : books) {
                ps.setString(1, b.getId());
                ps.setString(2, b.getTitle());
                ps.setString(3, b.getAuthor());
                ps.setString(4, b.getCategory());
                ps.setInt(5, b.getTotalQuantity());
                ps.setInt(6, b.getAvailableQuantity());
                ps.addBatch();
                keep.add(b.getId());
            }
            ps.executeBatch();
            deleteMissing(c, "books", "book_id", keep);
        }
    }

    private void syncStudents(Connection c, List<Student> students) throws SQLException {
        String sql = "INSERT INTO students (student_id, name, registration_number, contact) "
                + "VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE name = VALUES(name), "
                + "registration_number = VALUES(registration_number), contact = VALUES(contact)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            Set<String> keep = new HashSet<>();
            for (Student s : students) {
                ps.setString(1, s.getId());
                ps.setString(2, s.getName());
                ps.setString(3, s.getRegistrationNumber());
                ps.setString(4, s.getContact());
                ps.addBatch();
                keep.add(s.getId());
            }
            ps.executeBatch();
            deleteMissing(c, "students", "student_id", keep);
        }
    }

    private void syncRecords(Connection c, List<IssueRecord> records) throws SQLException {
        String sql = "INSERT INTO issue_records (record_id, student_id, book_id, issue_date, due_date, "
                + "return_date, fine) VALUES (?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE "
                + "student_id = VALUES(student_id), book_id = VALUES(book_id), issue_date = VALUES(issue_date), "
                + "due_date = VALUES(due_date), return_date = VALUES(return_date), fine = VALUES(fine)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            Set<String> keep = new HashSet<>();
            for (IssueRecord r : records) {
                ps.setString(1, r.getRecordId());
                ps.setString(2, r.getStudentId());
                ps.setString(3, r.getBookId());
                ps.setObject(4, r.getIssueDate());
                ps.setObject(5, r.getDueDate());
                if (r.getReturnDate() == null) {
                    ps.setNull(6, Types.DATE);
                } else {
                    ps.setObject(6, r.getReturnDate());
                }
                ps.setBigDecimal(7, java.math.BigDecimal.valueOf(r.getFine())
                        .setScale(2, java.math.RoundingMode.HALF_UP));
                ps.addBatch();
                keep.add(r.getRecordId());
            }
            ps.executeBatch();
            deleteMissing(c, "issue_records", "record_id", keep);
        }
    }

    /** Deletes rows whose ID is no longer in the program's list. Table/column names are constants. */
    private void deleteMissing(Connection c, String table, String idColumn, Set<String> keep) throws SQLException {
        List<String> toDelete = new ArrayList<>();
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT " + idColumn + " FROM " + table)) {
            while (rs.next()) {
                String id = rs.getString(1);
                if (!keep.contains(id.toUpperCase(Locale.ROOT)) && !keep.contains(id)) {
                    toDelete.add(id);
                }
            }
        }
        if (toDelete.isEmpty()) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + table + " WHERE " + idColumn + " = ?")) {
            for (String id : toDelete) {
                ps.setString(1, id);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    @Override
    public void saveSettings(int loanDays, double finePerDay) throws IOException {
        String sql = "INSERT INTO settings (setting_key, setting_value) VALUES (?, ?) "
                + "ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value)";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            c.setAutoCommit(false);
            ps.setString(1, "loanDays");
            ps.setString(2, String.valueOf(loanDays));
            ps.addBatch();
            ps.setString(1, "finePerDay");
            ps.setString(2, String.format(Locale.US, "%.2f", finePerDay));
            ps.addBatch();
            ps.executeBatch();
            c.commit();
        } catch (SQLException e) {
            throw wrap("Saving settings", e);
        }
    }
}
