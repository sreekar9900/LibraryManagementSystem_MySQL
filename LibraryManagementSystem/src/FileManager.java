import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

/**
 * Reads and writes the library data files (plain CSV text files).
 *
 * Files used (inside the data folder):
 *   books.csv, students.csv, issue_records.csv, settings.properties
 *
 * Design points:
 *  - Missing or empty files are created automatically with a header row.
 *  - A damaged line is skipped (with a warning) instead of crashing the program.
 *    If anything had to be skipped, a backup copy of the original file is kept.
 *  - Files are written to a temporary file first and then moved into place, so a
 *    crash in the middle of saving cannot leave a half-written data file.
 */
public class FileManager implements DataStore {

    private static final String BOOK_HEADER = "bookId,title,author,category,totalQuantity,availableQuantity";
    private static final String STUDENT_HEADER = "studentId,name,registrationNumber,contact";
    private static final String RECORD_HEADER = "recordId,studentId,bookId,issueDate,dueDate,returnDate,fine";

    private final Path dataDir;
    private final Path booksFile;
    private final Path studentsFile;
    private final Path recordsFile;
    private final Path settingsFile;

    public FileManager(String dataDirectory) {
        this.dataDir = Paths.get(dataDirectory);
        this.booksFile = dataDir.resolve("books.csv");
        this.studentsFile = dataDir.resolve("students.csv");
        this.recordsFile = dataDir.resolve("issue_records.csv");
        this.settingsFile = dataDir.resolve("settings.properties");
    }

    // ------------------------------------------------------------------
    // Initialisation
    // ------------------------------------------------------------------

    /** Creates the data folder and any missing/empty data files. */
    public void initialize() throws IOException {
        Files.createDirectories(dataDir);
        createIfMissing(booksFile, BOOK_HEADER);
        createIfMissing(studentsFile, STUDENT_HEADER);
        createIfMissing(recordsFile, RECORD_HEADER);
    }

    private void createIfMissing(Path file, String header) throws IOException {
        if (!Files.exists(file) || Files.size(file) == 0) {
            writeLines(file, Collections.singletonList(header));
        }
    }

    // ------------------------------------------------------------------
    // Loading
    // ------------------------------------------------------------------

    public List<Book> loadBooks(List<String> warnings) {
        int warningsBefore = warnings.size();
        List<Book> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Row row : readRows(booksFile, "bookId", warnings)) {
            try {
                List<String> f = row.fields;
                if (f.size() != 6) {
                    throw new IllegalArgumentException("expected 6 fields but found " + f.size());
                }
                String id = f.get(0).trim().toUpperCase(Locale.ROOT);
                if (id.isEmpty()) {
                    throw new IllegalArgumentException("book ID is empty");
                }
                if (!seen.add(id)) {
                    throw new IllegalArgumentException("duplicate book ID " + id);
                }
                int total = Integer.parseInt(f.get(4).trim());
                int available = Integer.parseInt(f.get(5).trim());
                if (total < 0) {
                    throw new IllegalArgumentException("negative quantity");
                }
                available = Math.max(0, Math.min(available, total));
                result.add(new Book(id, f.get(1).trim(), f.get(2).trim(), f.get(3).trim(), total, available));
            } catch (NumberFormatException e) {
                warnings.add(booksFile.getFileName() + " line " + row.lineNo + " skipped: a quantity is not a valid number");
            } catch (RuntimeException e) {
                warnings.add(booksFile.getFileName() + " line " + row.lineNo + " skipped: " + e.getMessage());
            }
        }
        if (warnings.size() > warningsBefore) {
            backup(booksFile);
        }
        return result;
    }

    public List<Student> loadStudents(List<String> warnings) {
        int warningsBefore = warnings.size();
        List<Student> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Row row : readRows(studentsFile, "studentId", warnings)) {
            try {
                List<String> f = row.fields;
                if (f.size() != 4) {
                    throw new IllegalArgumentException("expected 4 fields but found " + f.size());
                }
                String id = f.get(0).trim().toUpperCase(Locale.ROOT);
                if (id.isEmpty()) {
                    throw new IllegalArgumentException("student ID is empty");
                }
                if (!seen.add(id)) {
                    throw new IllegalArgumentException("duplicate student ID " + id);
                }
                result.add(new Student(id, f.get(1).trim(), f.get(2).trim().toUpperCase(Locale.ROOT), f.get(3).trim()));
            } catch (RuntimeException e) {
                warnings.add(studentsFile.getFileName() + " line " + row.lineNo + " skipped: " + e.getMessage());
            }
        }
        if (warnings.size() > warningsBefore) {
            backup(studentsFile);
        }
        return result;
    }

    public List<IssueRecord> loadRecords(List<String> warnings) {
        int warningsBefore = warnings.size();
        List<IssueRecord> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Row row : readRows(recordsFile, "recordId", warnings)) {
            try {
                List<String> f = row.fields;
                if (f.size() != 7) {
                    throw new IllegalArgumentException("expected 7 fields but found " + f.size());
                }
                String id = f.get(0).trim().toUpperCase(Locale.ROOT);
                if (id.isEmpty()) {
                    throw new IllegalArgumentException("transaction ID is empty");
                }
                if (!seen.add(id)) {
                    throw new IllegalArgumentException("duplicate transaction ID " + id);
                }
                String returnText = f.get(5).trim();
                LocalDate returned = returnText.isEmpty() ? null : LocalDate.parse(returnText);
                double fine = Double.parseDouble(f.get(6).trim());
                if (Double.isNaN(fine) || Double.isInfinite(fine) || fine < 0) {
                    throw new IllegalArgumentException("invalid fine value");
                }
                result.add(new IssueRecord(id,
                        f.get(1).trim().toUpperCase(Locale.ROOT),
                        f.get(2).trim().toUpperCase(Locale.ROOT),
                        LocalDate.parse(f.get(3).trim()),
                        LocalDate.parse(f.get(4).trim()),
                        returned, fine));
            } catch (NumberFormatException e) {
                warnings.add(recordsFile.getFileName() + " line " + row.lineNo + " skipped: the fine is not a valid number");
            } catch (RuntimeException e) {
                warnings.add(recordsFile.getFileName() + " line " + row.lineNo + " skipped: " + e.getMessage());
            }
        }
        if (warnings.size() > warningsBefore) {
            backup(recordsFile);
        }
        return result;
    }

    /** Loads settings.properties; returns an empty Properties object if missing or unreadable. */
    public Properties loadSettings(List<String> warnings) {
        Properties props = new Properties();
        if (Files.exists(settingsFile)) {
            try (Reader reader = Files.newBufferedReader(settingsFile, StandardCharsets.UTF_8)) {
                props.load(reader);
            } catch (IOException | RuntimeException e) {
                warnings.add("settings.properties could not be read; default settings are used.");
                props.clear();
            }
        }
        return props;
    }

    // ------------------------------------------------------------------
    // Saving
    // ------------------------------------------------------------------

    public void saveBooks(List<Book> books) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(BOOK_HEADER);
        for (Book b : books) {
            lines.add(toCsv(b.getId(), b.getTitle(), b.getAuthor(), b.getCategory(),
                    String.valueOf(b.getTotalQuantity()), String.valueOf(b.getAvailableQuantity())));
        }
        writeLines(booksFile, lines);
    }

    public void saveStudents(List<Student> students) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(STUDENT_HEADER);
        for (Student s : students) {
            lines.add(toCsv(s.getId(), s.getName(), s.getRegistrationNumber(), s.getContact()));
        }
        writeLines(studentsFile, lines);
    }

    public void saveRecords(List<IssueRecord> records) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(RECORD_HEADER);
        for (IssueRecord r : records) {
            lines.add(toCsv(r.getRecordId(), r.getStudentId(), r.getBookId(),
                    r.getIssueDate().toString(), r.getDueDate().toString(),
                    r.getReturnDate() == null ? "" : r.getReturnDate().toString(),
                    String.format(Locale.US, "%.2f", r.getFine())));
        }
        writeLines(recordsFile, lines);
    }

    public void saveSettings(int loanDays, double finePerDay) throws IOException {
        Files.createDirectories(dataDir);
        Properties props = new Properties();
        props.setProperty("loanDays", String.valueOf(loanDays));
        props.setProperty("finePerDay", String.format(Locale.US, "%.2f", finePerDay));
        Path temp = settingsFile.resolveSibling(settingsFile.getFileName() + ".tmp");
        try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
            props.store(writer, "Library settings");
        }
        replaceFile(temp, settingsFile);
    }

    // ------------------------------------------------------------------
    // File helpers
    // ------------------------------------------------------------------

    private void writeLines(Path target, List<String> lines) throws IOException {
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.write(temp, lines, StandardCharsets.UTF_8);
        replaceFile(temp, target);
    }

    private void replaceFile(Path temp, Path target) throws IOException {
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Keeps a copy of a damaged data file so nothing is lost for good. */
    private void backup(Path file) {
        try {
            Path copy = file.resolveSibling(file.getFileName() + ".bak-" + System.currentTimeMillis());
            Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // A failed backup must never stop the program from starting.
        }
    }

    private static class Row {
        final int lineNo;
        final List<String> fields;

        Row(int lineNo, List<String> fields) {
            this.lineNo = lineNo;
            this.fields = fields;
        }
    }

    /** Reads a CSV file into rows, skipping blank lines, the header and malformed lines. */
    private List<Row> readRows(Path file, String headerFirstField, List<String> warnings) {
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            backup(file);
            warnings.add(file.getFileName() + " could not be read (" + e.getMessage()
                    + "). A backup copy was kept and the file is treated as empty.");
            return new ArrayList<>();
        }
        List<Row> rows = new ArrayList<>();
        boolean firstContentLine = true;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (i == 0 && line.startsWith("﻿")) {
                line = line.substring(1); // byte-order mark added by some Windows editors
            }
            if (line.trim().isEmpty()) {
                continue;
            }
            try {
                List<String> fields = parseCsvLine(line);
                if (firstContentLine && fields.get(0).trim().equalsIgnoreCase(headerFirstField)) {
                    firstContentLine = false;
                    continue; // header row
                }
                firstContentLine = false;
                rows.add(new Row(i + 1, fields));
            } catch (RuntimeException e) {
                firstContentLine = false;
                warnings.add(file.getFileName() + " line " + (i + 1) + " skipped: " + e.getMessage());
            }
        }
        return rows;
    }

    // ------------------------------------------------------------------
    // CSV encoding / decoding (handles commas and quotes inside fields)
    // ------------------------------------------------------------------

    private static String toCsv(String... values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escape(values[i]));
        }
        return sb.toString();
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (inQuotes) {
            throw new IllegalArgumentException("unterminated quote");
        }
        fields.add(current.toString());
        return fields;
    }

    // ------------------------------------------------------------------
    // DataStore
    // ------------------------------------------------------------------

    @Override
    public void saveAll(List<Book> books, List<Student> students, List<IssueRecord> records) throws IOException {
        saveBooks(books);
        saveStudents(students);
        saveRecords(records);
    }

    @Override
    public String describe() {
        return "CSV files: " + dataDir;
    }
}
