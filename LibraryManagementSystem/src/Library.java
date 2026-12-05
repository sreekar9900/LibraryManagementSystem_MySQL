import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * All the business logic of the library lives here (no printing, no keyboard
 * input). The menu class only collects input and displays results.
 *
 * Every method that changes data validates first, changes the in-memory lists,
 * then saves all files. If saving fails, the data is reloaded from disk so the
 * program never carries on with changes that were not saved.
 */
public final class Library {

    public static final int DEFAULT_LOAN_DAYS = 14;
    public static final double DEFAULT_FINE_PER_DAY = 2.0;
    public static final int MAX_BOOKS_PER_STUDENT = 3;
    public static final int MAX_QUANTITY = 9999;

    public static final String SEARCH_ID = "id";
    public static final String SEARCH_TITLE = "title";
    public static final String SEARCH_AUTHOR = "author";
    public static final String SEARCH_ANY = "any";

    private static final int MAX_TEXT_LENGTH = 60;
    private static final Pattern ID_PATTERN = Pattern.compile("[A-Za-z0-9_-]{1,20}");
    private static final Pattern REG_NO_PATTERN = Pattern.compile("[A-Za-z0-9/_-]{3,25}");

    private final DataStore store;
    private final Clock clock;
    private final List<Book> books = new ArrayList<>();
    private final List<Student> students = new ArrayList<>();
    private final List<IssueRecord> records = new ArrayList<>();
    private final List<String> loadWarnings = new ArrayList<>();
    private int loanDays = DEFAULT_LOAN_DAYS;
    private double finePerDay = DEFAULT_FINE_PER_DAY;

    /**
     * @param clock supplies "today"; normally the system clock, but tests can
     *              pass a fixed clock to check overdue calculations.
     */
    public Library(DataStore store, Clock clock) throws LibraryException {
        this.store = store;
        this.clock = clock;
        try {
            loadFromDisk();
        } catch (IOException e) {
            throw new LibraryException("Could not prepare the data storage: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Loading, saving, consistency
    // ------------------------------------------------------------------

    private void loadFromDisk() throws IOException {
        store.initialize();
        books.clear();
        students.clear();
        records.clear();
        loadWarnings.clear();
        books.addAll(store.loadBooks(loadWarnings));
        students.addAll(store.loadStudents(loadWarnings));
        records.addAll(store.loadRecords(loadWarnings));
        loadSettings();
        reconcileQuantities();
    }

    private void loadSettings() throws IOException {
        loanDays = DEFAULT_LOAN_DAYS;
        finePerDay = DEFAULT_FINE_PER_DAY;
        Properties props = store.loadSettings(loadWarnings);
        try {
            if (props.getProperty("loanDays") != null) {
                int days = Integer.parseInt(props.getProperty("loanDays").trim());
                if (days >= 1 && days <= 365) {
                    loanDays = days;
                } else {
                    loadWarnings.add("Saved loan period is out of range; default used.");
                }
            }
            if (props.getProperty("finePerDay") != null) {
                double fine = Double.parseDouble(props.getProperty("finePerDay").trim());
                if (!Double.isNaN(fine) && !Double.isInfinite(fine) && fine >= 0 && fine <= 10000) {
                    finePerDay = fine;
                } else {
                    loadWarnings.add("Saved fine per day is out of range; default used.");
                }
            }
        } catch (NumberFormatException e) {
            loadWarnings.add("Saved settings are not valid numbers; defaults used.");
        }
    }

    /**
     * The issue records are the source of truth. After loading, every book's
     * available quantity is recomputed as (total - active issues), which repairs
     * any mismatch caused by manual editing of the files.
     */
    private void reconcileQuantities() {
        for (IssueRecord r : records) {
            if (findBook(r.getBookId()) == null) {
                loadWarnings.add("Transaction " + r.getRecordId() + " refers to unknown book " + r.getBookId() + ".");
            }
            if (findStudent(r.getStudentId()) == null) {
                loadWarnings.add("Transaction " + r.getRecordId() + " refers to unknown student " + r.getStudentId() + ".");
            }
        }
        for (Book b : books) {
            int active = getActiveCountForBook(b.getId());
            int total = b.getTotalQuantity();
            if (active > total) {
                loadWarnings.add("Book " + b.getId() + " has more active issues (" + active
                        + ") than copies (" + total + "); total corrected to " + active + ".");
                total = active;
            }
            int expectedAvailable = total - active;
            if (b.getAvailableQuantity() != expectedAvailable || b.getTotalQuantity() != total) {
                if (b.getAvailableQuantity() != expectedAvailable) {
                    loadWarnings.add("Book " + b.getId() + " available quantity corrected to " + expectedAvailable + ".");
                }
                b.setQuantities(total, expectedAvailable);
            }
        }
    }

    private void persistOrRevert() throws LibraryException {
        try {
            store.saveAll(books, students, records);
        } catch (IOException e) {
            try {
                loadFromDisk();
            } catch (IOException ignored) {
                // nothing more can be done; the error below is reported
            }
            throw new LibraryException("Could not save data (" + e.getMessage()
                    + "). The operation was cancelled.");
        }
    }

    public List<String> getLoadWarnings() {
        return new ArrayList<>(loadWarnings);
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    // ------------------------------------------------------------------
    // Text and ID helpers
    // ------------------------------------------------------------------

    private static String clean(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    private static boolean isBlank(String s) {
        return clean(s).isEmpty();
    }

    private static String normalizeId(String s) {
        return clean(s).toUpperCase(Locale.ROOT);
    }

    private static String validId(String raw, String label) throws LibraryException {
        String id = normalizeId(raw);
        if (id.isEmpty()) {
            throw new LibraryException(label + " cannot be empty.");
        }
        if (!ID_PATTERN.matcher(id).matches()) {
            throw new LibraryException(label + " may contain only letters, digits, '-' and '_' (maximum 20 characters).");
        }
        return id;
    }

    private static String requiredText(String raw, String label) throws LibraryException {
        String text = clean(raw);
        if (text.isEmpty()) {
            throw new LibraryException(label + " cannot be empty.");
        }
        if (text.length() > MAX_TEXT_LENGTH) {
            throw new LibraryException(label + " is too long (maximum " + MAX_TEXT_LENGTH + " characters).");
        }
        return text;
    }

    private static String nextId(String prefix, Collection<String> existingIds, int width) {
        int max = 0;
        for (String id : existingIds) {
            if (id.startsWith(prefix)) {
                String digits = id.substring(prefix.length());
                if (!digits.isEmpty() && digits.length() <= 9 && digits.chars().allMatch(Character::isDigit)) {
                    max = Math.max(max, Integer.parseInt(digits));
                }
            }
        }
        return prefix + String.format("%0" + width + "d", max + 1);
    }

    // ------------------------------------------------------------------
    // Books
    // ------------------------------------------------------------------

    public List<Book> getBooks() {
        return new ArrayList<>(books);
    }

    public List<Book> getAvailableBooks() {
        List<Book> result = new ArrayList<>();
        for (Book b : books) {
            if (b.isAvailable()) {
                result.add(b);
            }
        }
        return result;
    }

    /** Books that have at least one copy currently issued. */
    public List<Book> getIssuedBooks() {
        List<Book> result = new ArrayList<>();
        for (Book b : books) {
            if (b.getIssuedQuantity() > 0) {
                result.add(b);
            }
        }
        return result;
    }

    public Book findBook(String rawId) {
        String id = normalizeId(rawId);
        for (Book b : books) {
            if (b.getId().equals(id)) {
                return b;
            }
        }
        return null;
    }

    public Book requireBook(String rawId) throws LibraryException {
        if (isBlank(rawId)) {
            throw new LibraryException("Book ID cannot be empty.");
        }
        Book b = findBook(rawId);
        if (b == null) {
            throw new LibraryException("No book found with ID '" + normalizeId(rawId) + "'.");
        }
        return b;
    }

    /**
     * Validates a new book ID and returns the final ID to use. A blank input
     * means "generate one automatically".
     */
    public String prepareBookId(String rawId) throws LibraryException {
        if (isBlank(rawId)) {
            List<String> ids = new ArrayList<>();
            for (Book b : books) {
                ids.add(b.getId());
            }
            return nextId("B", ids, 3);
        }
        String id = validId(rawId, "Book ID");
        if (findBook(id) != null) {
            throw new LibraryException("A book with ID '" + id + "' already exists. Book IDs must be unique.");
        }
        return id;
    }

    public Book addBook(String rawId, String title, String author, String category, int quantity)
            throws LibraryException {
        String id = prepareBookId(rawId);
        String cleanTitle = requiredText(title, "Title");
        String cleanAuthor = requiredText(author, "Author");
        String cleanCategory = clean(category).isEmpty() ? "General" : requiredText(category, "Category");
        checkQuantity(quantity);
        Book book = new Book(id, cleanTitle, cleanAuthor, cleanCategory, quantity);
        books.add(book);
        persistOrRevert();
        return book;
    }

    /** Blank text values and a null quantity mean "keep the current value". */
    public Book updateBook(String rawId, String title, String author, String category, Integer quantity)
            throws LibraryException {
        Book book = requireBook(rawId);
        String newTitle = isBlank(title) ? book.getTitle() : requiredText(title, "Title");
        String newAuthor = isBlank(author) ? book.getAuthor() : requiredText(author, "Author");
        String newCategory = isBlank(category) ? book.getCategory() : requiredText(category, "Category");
        int newQuantity = (quantity == null) ? book.getTotalQuantity() : quantity;
        checkQuantity(newQuantity);
        if (newQuantity < book.getIssuedQuantity()) {
            throw new LibraryException("Cannot set total copies to " + newQuantity + ": "
                    + book.getIssuedQuantity() + " cop" + (book.getIssuedQuantity() == 1 ? "y is" : "ies are")
                    + " currently issued.");
        }
        book.setTitle(newTitle);
        book.setAuthor(newAuthor);
        book.setCategory(newCategory);
        book.changeTotalQuantity(newQuantity);
        persistOrRevert();
        return book;
    }

    public Book deleteBook(String rawId) throws LibraryException {
        Book book = requireBook(rawId);
        int active = getActiveCountForBook(book.getId());
        if (active > 0) {
            throw new LibraryException("Cannot delete '" + book.getTitle() + "': " + active + " cop"
                    + (active == 1 ? "y is" : "ies are") + " currently issued to students.");
        }
        books.remove(book);
        persistOrRevert();
        return book;
    }

    private static void checkQuantity(int quantity) throws LibraryException {
        if (quantity < 1) {
            throw new LibraryException("Quantity must be at least 1 (zero and negative quantities are not allowed).");
        }
        if (quantity > MAX_QUANTITY) {
            throw new LibraryException("Quantity cannot be more than " + MAX_QUANTITY + ".");
        }
    }

    public List<Book> searchBooks(String field, String keyword) throws LibraryException {
        String key = clean(keyword).toLowerCase(Locale.ROOT);
        if (key.isEmpty()) {
            throw new LibraryException("Search text cannot be empty.");
        }
        List<Book> result = new ArrayList<>();
        for (Book b : books) {
            boolean idMatch = b.getId().toLowerCase(Locale.ROOT).contains(key);
            boolean titleMatch = b.getTitle().toLowerCase(Locale.ROOT).contains(key);
            boolean authorMatch = b.getAuthor().toLowerCase(Locale.ROOT).contains(key);
            boolean categoryMatch = b.getCategory().toLowerCase(Locale.ROOT).contains(key);
            boolean match;
            switch (field) {
                case SEARCH_ID:
                    match = idMatch;
                    break;
                case SEARCH_TITLE:
                    match = titleMatch;
                    break;
                case SEARCH_AUTHOR:
                    match = authorMatch;
                    break;
                default:
                    match = idMatch || titleMatch || authorMatch || categoryMatch;
                    break;
            }
            if (match) {
                result.add(b);
            }
        }
        return result;
    }

    // ------------------------------------------------------------------
    // Students
    // ------------------------------------------------------------------

    public List<Student> getStudents() {
        return new ArrayList<>(students);
    }

    public Student findStudent(String rawId) {
        String id = normalizeId(rawId);
        for (Student s : students) {
            if (s.getId().equals(id)) {
                return s;
            }
        }
        return null;
    }

    public Student requireStudent(String rawId) throws LibraryException {
        if (isBlank(rawId)) {
            throw new LibraryException("Student ID cannot be empty.");
        }
        Student s = findStudent(rawId);
        if (s == null) {
            throw new LibraryException("No student found with ID '" + normalizeId(rawId) + "'.");
        }
        return s;
    }

    /** Validates a new student ID; a blank input means "generate one automatically". */
    public String prepareStudentId(String rawId) throws LibraryException {
        if (isBlank(rawId)) {
            List<String> ids = new ArrayList<>();
            for (Student s : students) {
                ids.add(s.getId());
            }
            return nextId("S", ids, 3);
        }
        String id = validId(rawId, "Student ID");
        if (findStudent(id) != null) {
            throw new LibraryException("A student with ID '" + id + "' already exists. Student IDs must be unique.");
        }
        return id;
    }

    private String validRegistrationNumber(String raw, Student ignore) throws LibraryException {
        String reg = clean(raw).toUpperCase(Locale.ROOT);
        if (reg.isEmpty()) {
            throw new LibraryException("Registration number cannot be empty.");
        }
        if (!REG_NO_PATTERN.matcher(reg).matches()) {
            throw new LibraryException("Registration number must be 3-25 characters: letters, digits, '-', '_' or '/'.");
        }
        for (Student s : students) {
            if (s != ignore && s.getRegistrationNumber().equalsIgnoreCase(reg)) {
                throw new LibraryException("Registration number '" + reg + "' is already registered to student "
                        + s.getId() + " (" + s.getName() + ").");
            }
        }
        return reg;
    }

    private static String validName(String raw) throws LibraryException {
        String name = requiredText(raw, "Name");
        boolean hasLetter = false;
        for (char c : name.toCharArray()) {
            if (Character.isLetter(c)) {
                hasLetter = true;
                break;
            }
        }
        if (!hasLetter) {
            throw new LibraryException("Name must contain at least one letter.");
        }
        return name;
    }

    public Student addStudent(String rawId, String name, String registrationNumber, String contact)
            throws LibraryException {
        String id = prepareStudentId(rawId);
        String cleanName = validName(name);
        String reg = validRegistrationNumber(registrationNumber, null);
        String cleanContact = requiredText(contact, "Contact details");
        Student student = new Student(id, cleanName, reg, cleanContact);
        students.add(student);
        persistOrRevert();
        return student;
    }

    /** Blank values mean "keep the current value". */
    public Student updateStudent(String rawId, String name, String registrationNumber, String contact)
            throws LibraryException {
        Student student = requireStudent(rawId);
        String newName = isBlank(name) ? student.getName() : validName(name);
        String newReg = isBlank(registrationNumber)
                ? student.getRegistrationNumber() : validRegistrationNumber(registrationNumber, student);
        String newContact = isBlank(contact) ? student.getContact() : requiredText(contact, "Contact details");
        student.setName(newName);
        student.setRegistrationNumber(newReg);
        student.setContact(newContact);
        persistOrRevert();
        return student;
    }

    public Student removeStudent(String rawId) throws LibraryException {
        Student student = requireStudent(rawId);
        int active = getActiveCountForStudent(student.getId());
        if (active > 0) {
            throw new LibraryException("Cannot remove " + student.getName() + ": " + active + " book"
                    + (active == 1 ? " is" : "s are") + " still issued. Return them first.");
        }
        students.remove(student);
        persistOrRevert();
        return student;
    }

    public List<Student> searchStudents(String keyword) throws LibraryException {
        String key = clean(keyword).toLowerCase(Locale.ROOT);
        if (key.isEmpty()) {
            throw new LibraryException("Search text cannot be empty.");
        }
        List<Student> result = new ArrayList<>();
        for (Student s : students) {
            if (s.getId().toLowerCase(Locale.ROOT).contains(key)
                    || s.getName().toLowerCase(Locale.ROOT).contains(key)
                    || s.getRegistrationNumber().toLowerCase(Locale.ROOT).contains(key)
                    || s.getContact().toLowerCase(Locale.ROOT).contains(key)) {
                result.add(s);
            }
        }
        return result;
    }

    // ------------------------------------------------------------------
    // Issuing and returning
    // ------------------------------------------------------------------

    public IssueRecord issueBook(String rawStudentId, String rawBookId) throws LibraryException {
        Student student = requireStudent(rawStudentId);
        Book book = requireBook(rawBookId);
        if (!book.isAvailable()) {
            throw new LibraryException("'" + book.getTitle() + "' is not available: all "
                    + book.getTotalQuantity() + " cop" + (book.getTotalQuantity() == 1 ? "y is" : "ies are")
                    + " currently issued.");
        }
        IssueRecord existing = findActiveRecord(student.getId(), book.getId());
        if (existing != null) {
            throw new LibraryException(student.getName() + " already has '" + book.getTitle()
                    + "' issued (transaction " + existing.getRecordId() + "). Duplicate issue is not allowed.");
        }
        if (getActiveCountForStudent(student.getId()) >= MAX_BOOKS_PER_STUDENT) {
            throw new LibraryException(student.getName() + " already has " + MAX_BOOKS_PER_STUDENT
                    + " books issued, which is the maximum allowed per student.");
        }
        LocalDate issueDate = today();
        List<String> ids = new ArrayList<>();
        for (IssueRecord r : records) {
            ids.add(r.getRecordId());
        }
        IssueRecord record = new IssueRecord(nextId("T", ids, 4), student.getId(), book.getId(),
                issueDate, issueDate.plusDays(loanDays));
        book.issueCopy();
        records.add(record);
        persistOrRevert();
        return record;
    }

    /**
     * Returns a book. The fine is calculated here from the number of days past
     * the due date and the current fine-per-day setting.
     */
    public IssueRecord returnBook(String rawRecordId) throws LibraryException {
        if (isBlank(rawRecordId)) {
            throw new LibraryException("Transaction ID cannot be empty.");
        }
        IssueRecord record = findRecord(rawRecordId);
        if (record == null) {
            throw new LibraryException("No transaction found with ID '" + normalizeId(rawRecordId)
                    + "'. This book was never issued under that ID.");
        }
        if (record.isReturned()) {
            throw new LibraryException("Transaction " + record.getRecordId() + " was already returned on "
                    + record.getReturnDate() + ". A transaction cannot be returned twice.");
        }
        Book book = findBook(record.getBookId());
        if (book == null || book.getAvailableQuantity() >= book.getTotalQuantity()) {
            throw new LibraryException("Data inconsistency: book " + record.getBookId()
                    + " does not match this transaction. Nothing was changed.");
        }
        LocalDate returnDate = today();
        int overdueDays = record.getOverdueDays(returnDate);
        record.markReturned(returnDate, calculateFine(overdueDays));
        book.returnCopy();
        persistOrRevert();
        return record;
    }

    public double calculateFine(int overdueDays) {
        return Math.round(overdueDays * finePerDay * 100.0) / 100.0;
    }

    public IssueRecord findRecord(String rawId) {
        String id = normalizeId(rawId);
        for (IssueRecord r : records) {
            if (r.getRecordId().equals(id)) {
                return r;
            }
        }
        return null;
    }

    /** The active (not yet returned) transaction for this student and book, or null. */
    public IssueRecord findActiveRecord(String rawStudentId, String rawBookId) {
        String studentId = normalizeId(rawStudentId);
        String bookId = normalizeId(rawBookId);
        for (IssueRecord r : records) {
            if (!r.isReturned() && r.getStudentId().equals(studentId) && r.getBookId().equals(bookId)) {
                return r;
            }
        }
        return null;
    }

    public List<IssueRecord> getAllRecords() {
        return new ArrayList<>(records);
    }

    public List<IssueRecord> getActiveRecords() {
        List<IssueRecord> result = new ArrayList<>();
        for (IssueRecord r : records) {
            if (!r.isReturned()) {
                result.add(r);
            }
        }
        return result;
    }

    public List<IssueRecord> getActiveRecordsForStudent(String rawStudentId) {
        String studentId = normalizeId(rawStudentId);
        List<IssueRecord> result = new ArrayList<>();
        for (IssueRecord r : records) {
            if (!r.isReturned() && r.getStudentId().equals(studentId)) {
                result.add(r);
            }
        }
        return result;
    }

    public List<IssueRecord> getOverdueRecords() {
        List<IssueRecord> result = new ArrayList<>();
        LocalDate today = today();
        for (IssueRecord r : records) {
            if (!r.isReturned() && r.getOverdueDays(today) > 0) {
                result.add(r);
            }
        }
        return result;
    }

    public int getActiveCountForStudent(String rawStudentId) {
        return getActiveRecordsForStudent(rawStudentId).size();
    }

    public int getActiveCountForBook(String rawBookId) {
        String bookId = normalizeId(rawBookId);
        int count = 0;
        for (IssueRecord r : records) {
            if (!r.isReturned() && r.getBookId().equals(bookId)) {
                count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------
    // Statistics
    // ------------------------------------------------------------------

    public int getTotalTitles() {
        return books.size();
    }

    public int getTotalCopies() {
        int sum = 0;
        for (Book b : books) {
            sum += b.getTotalQuantity();
        }
        return sum;
    }

    public int getAvailableCopies() {
        int sum = 0;
        for (Book b : books) {
            sum += b.getAvailableQuantity();
        }
        return sum;
    }

    public int getIssuedCopies() {
        return getTotalCopies() - getAvailableCopies();
    }

    // ------------------------------------------------------------------
    // Settings (loan period and fine rate)
    // ------------------------------------------------------------------

    public int getLoanDays() {
        return loanDays;
    }

    public double getFinePerDay() {
        return finePerDay;
    }

    /** A null argument means "keep the current value". New values apply to future issues/returns. */
    public void updateSettings(Double newFinePerDay, Integer newLoanDays) throws LibraryException {
        double fine = (newFinePerDay == null) ? finePerDay : newFinePerDay;
        int days = (newLoanDays == null) ? loanDays : newLoanDays;
        if (Double.isNaN(fine) || Double.isInfinite(fine) || fine < 0 || fine > 10000) {
            throw new LibraryException("Fine per day must be between 0 and 10000.");
        }
        if (days < 1 || days > 365) {
            throw new LibraryException("Loan period must be between 1 and 365 days.");
        }
        try {
            store.saveSettings(days, fine);
        } catch (IOException e) {
            throw new LibraryException("Could not save settings (" + e.getMessage() + "). Nothing was changed.");
        }
        this.finePerDay = fine;
        this.loanDays = days;
    }
}
