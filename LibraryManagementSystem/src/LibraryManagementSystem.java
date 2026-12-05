import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

/**
 * Console user interface for the Library Management System.
 *
 * This class only reads input and prints output. All rules (validation,
 * quantity updates, fines, saving) are handled by the Library class.
 *
 * Usage:  java LibraryManagementSystem [dataFolder]
 * The data folder defaults to "data" in the current directory.
 */
public class LibraryManagementSystem {

    private static final String LINE = "========================================";

    private final Library library;
    private final Scanner scanner;

    /** Thrown when the input stream ends (for example Ctrl+Z / Ctrl+D) so the program can exit cleanly. */
    private static class InputClosedException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    public LibraryManagementSystem(Library library, Scanner scanner) {
        this.library = library;
        this.scanner = scanner;
    }

    public static void main(String[] args) {
        Library library;
        try {
            DataStore store = DataStoreFactory.fromArgs(args);
            library = new Library(store, Clock.systemDefaultZone());
        } catch (IOException | LibraryException e) {
            System.out.println("[ERROR] " + e.getMessage());
            System.exit(1);
            return;
        }
        new LibraryManagementSystem(library, new Scanner(System.in)).run();
    }

    // ==================================================================
    // Main loop and menus
    // ==================================================================

    public void run() {
        for (String warning : library.getLoadWarnings()) {
            System.out.println("[WARNING] " + warning);
        }
        try {
            boolean running = true;
            while (running) {
                printMainMenu();
                switch (readChoice(1, 7)) {
                    case 1:
                        bookMenu();
                        break;
                    case 2:
                        studentMenu();
                        break;
                    case 3:
                        issueMenu();
                        break;
                    case 4:
                        returnMenu();
                        break;
                    case 5:
                        searchMenu();
                        break;
                    case 6:
                        reportsMenu();
                        break;
                    default:
                        running = false;
                        break;
                }
            }
            System.out.println("\nAll data has been saved. Thank you for using the Library Management System. Goodbye!");
        } catch (InputClosedException e) {
            System.out.println("\n\nInput ended. All changes were already saved. Goodbye!");
        }
    }

    private void printMainMenu() {
        System.out.println();
        System.out.println(LINE);
        System.out.println("       LIBRARY MANAGEMENT SYSTEM");
        System.out.println(LINE);
        System.out.println();
        System.out.println("1. Book Management");
        System.out.println("2. Student Management");
        System.out.println("3. Issue Book");
        System.out.println("4. Return Book");
        System.out.println("5. Search Books");
        System.out.println("6. Library Reports");
        System.out.println("7. Exit");
        System.out.println();
        System.out.println(LINE);
    }

    private void printSubMenu(String title, String... items) {
        System.out.println();
        System.out.println(LINE);
        System.out.println("  " + title.toUpperCase(Locale.ROOT));
        System.out.println(LINE);
        System.out.println();
        for (int i = 0; i < items.length; i++) {
            System.out.println((i + 1) + ". " + items[i]);
        }
        System.out.println("0. Back");
        System.out.println();
        System.out.println(LINE);
    }

    private void printHeading(String title) {
        System.out.println();
        System.out.println("---- " + title + " ----");
    }

    private void bookMenu() {
        boolean back = false;
        while (!back) {
            printSubMenu("Book Management", "Add New Book", "Display All Books", "Search Books",
                    "Update Book Details", "Delete Book");
            switch (readChoice(0, 5)) {
                case 1:
                    addBook();
                    break;
                case 2:
                    printHeading("All Books");
                    printBookTable(library.getBooks());
                    break;
                case 3:
                    searchMenu();
                    break;
                case 4:
                    updateBook();
                    break;
                case 5:
                    deleteBook();
                    break;
                default:
                    back = true;
                    break;
            }
        }
    }

    private void studentMenu() {
        boolean back = false;
        while (!back) {
            printSubMenu("Student Management", "Register New Student", "Display Registered Students",
                    "Search Students", "Update Student Details", "Remove Student");
            switch (readChoice(0, 5)) {
                case 1:
                    addStudent();
                    break;
                case 2:
                    printHeading("Registered Students");
                    printStudentTable(library.getStudents());
                    break;
                case 3:
                    searchStudents();
                    break;
                case 4:
                    updateStudent();
                    break;
                case 5:
                    removeStudent();
                    break;
                default:
                    back = true;
                    break;
            }
        }
    }

    private void issueMenu() {
        boolean back = false;
        while (!back) {
            printSubMenu("Issue Book", "Issue a Book to a Student", "View Available Books",
                    "View Books Issued to a Student");
            switch (readChoice(0, 3)) {
                case 1:
                    issueBook();
                    break;
                case 2:
                    printHeading("Available Books");
                    printBookTable(library.getAvailableBooks());
                    break;
                case 3:
                    viewStudentIssues();
                    break;
                default:
                    back = true;
                    break;
            }
        }
    }

    private void returnMenu() {
        boolean back = false;
        while (!back) {
            printSubMenu("Return Book", "Return by Transaction ID", "Return by Student ID and Book ID",
                    "View Active Transactions", "View / Change Fine and Loan Settings");
            switch (readChoice(0, 4)) {
                case 1:
                    returnByTransaction();
                    break;
                case 2:
                    returnByStudentAndBook();
                    break;
                case 3:
                    printHeading("Active Transactions");
                    printRecordTable(library.getActiveRecords());
                    break;
                case 4:
                    changeSettings();
                    break;
                default:
                    back = true;
                    break;
            }
        }
    }

    private void searchMenu() {
        boolean back = false;
        while (!back) {
            printSubMenu("Search Books", "Search by Book ID", "Search by Title", "Search by Author",
                    "Search by Any Keyword");
            int choice = readChoice(0, 4);
            if (choice == 0) {
                back = true;
                continue;
            }
            String field;
            String label;
            switch (choice) {
                case 1:
                    field = Library.SEARCH_ID;
                    label = "Book ID";
                    break;
                case 2:
                    field = Library.SEARCH_TITLE;
                    label = "title";
                    break;
                case 3:
                    field = Library.SEARCH_AUTHOR;
                    label = "author";
                    break;
                default:
                    field = Library.SEARCH_ANY;
                    label = "keyword";
                    break;
            }
            String text = ask("Enter " + label + " to search: ");
            try {
                List<Book> found = library.searchBooks(field, text);
                printHeading("Search Results (" + found.size() + " found)");
                if (found.isEmpty()) {
                    System.out.println("  No books matched '" + text + "'.");
                } else {
                    printBookTable(found);
                }
            } catch (LibraryException e) {
                error(e.getMessage());
            }
        }
    }

    private void reportsMenu() {
        boolean back = false;
        while (!back) {
            printSubMenu("Library Reports", "All Books", "Available Books", "Issued Books",
                    "Registered Students", "Active Transactions", "Overdue Books",
                    "Library Summary (totals)", "Complete Transaction History");
            switch (readChoice(0, 8)) {
                case 1:
                    printHeading("All Books");
                    printBookTable(library.getBooks());
                    break;
                case 2:
                    printHeading("Available Books");
                    printBookTable(library.getAvailableBooks());
                    break;
                case 3:
                    printHeading("Issued Books (books with copies currently out)");
                    printBookTable(library.getIssuedBooks());
                    break;
                case 4:
                    printHeading("Registered Students");
                    printStudentTable(library.getStudents());
                    break;
                case 5:
                    printHeading("Active Transactions");
                    printRecordTable(library.getActiveRecords());
                    break;
                case 6:
                    printHeading("Overdue Books (as of " + library.today() + ")");
                    printRecordTable(library.getOverdueRecords());
                    break;
                case 7:
                    printSummary();
                    break;
                case 8:
                    printHeading("Complete Transaction History");
                    printRecordTable(library.getAllRecords());
                    break;
                default:
                    back = true;
                    break;
            }
        }
    }

    // ==================================================================
    // Book actions
    // ==================================================================

    private void addBook() {
        printHeading("Add New Book");
        String id = askNewId("Enter Book ID (press Enter to auto-generate, or type CANCEL): ", true);
        if (id == null) {
            info("Add book cancelled.");
            return;
        }
        String title = ask("Enter title: ");
        String author = ask("Enter author: ");
        String category = ask("Enter category (press Enter for 'General'): ");
        int quantity = readInt("Enter quantity (number of copies): ", 1, Library.MAX_QUANTITY);
        try {
            Book book = library.addBook(id, title, author, category, quantity);
            success("Book added: " + book.getId() + " - '" + book.getTitle() + "' ("
                    + book.getTotalQuantity() + (book.getTotalQuantity() == 1 ? " copy" : " copies") + ").");
        } catch (LibraryException e) {
            error(e.getMessage());
        }
    }

    private void updateBook() {
        printHeading("Update Book Details");
        try {
            Book book = library.requireBook(ask("Enter Book ID to update: "));
            System.out.println("  Current details: " + book);
            System.out.println("  (Press Enter on any field to keep its current value.)");
            String title = ask("New title [" + book.getTitle() + "]: ");
            String author = ask("New author [" + book.getAuthor() + "]: ");
            String category = ask("New category [" + book.getCategory() + "]: ");
            Integer quantity = readOptionalInt("New total quantity [" + book.getTotalQuantity() + "]: ",
                    1, Library.MAX_QUANTITY);
            Book updated = library.updateBook(book.getId(), title, author, category, quantity);
            success("Book updated: " + updated);
        } catch (LibraryException e) {
            error(e.getMessage());
        }
    }

    private void deleteBook() {
        printHeading("Delete Book");
        try {
            Book book = library.requireBook(ask("Enter Book ID to delete: "));
            System.out.println("  Book: " + book);
            if (library.getActiveCountForBook(book.getId()) > 0) {
                library.deleteBook(book.getId()); // throws the proper explanation
                return;
            }
            if (!confirm("Delete '" + book.getTitle() + "' permanently?")) {
                info("Delete cancelled. Nothing was changed.");
                return;
            }
            library.deleteBook(book.getId());
            success("Book deleted: " + book.getId() + " - '" + book.getTitle() + "'.");
        } catch (LibraryException e) {
            error(e.getMessage());
        }
    }

    // ==================================================================
    // Student actions
    // ==================================================================

    private void addStudent() {
        printHeading("Register New Student");
        String id = askNewId("Enter Student ID (press Enter to auto-generate, or type CANCEL): ", false);
        if (id == null) {
            info("Registration cancelled.");
            return;
        }
        String name = ask("Enter student name: ");
        String regNo = ask("Enter registration number: ");
        String contact = ask("Enter contact details (phone or email): ");
        try {
            Student s = library.addStudent(id, name, regNo, contact);
            success("Student registered: " + s.getId() + " - " + s.getName() + " (" + s.getRegistrationNumber() + ").");
        } catch (LibraryException e) {
            error(e.getMessage());
        }
    }

    private void searchStudents() {
        printHeading("Search Students");
        String text = ask("Enter ID, name, registration number or contact to search: ");
        try {
            List<Student> found = library.searchStudents(text);
            printHeading("Search Results (" + found.size() + " found)");
            if (found.isEmpty()) {
                System.out.println("  No students matched '" + text + "'.");
            } else {
                printStudentTable(found);
            }
        } catch (LibraryException e) {
            error(e.getMessage());
        }
    }

    private void updateStudent() {
        printHeading("Update Student Details");
        try {
            Student s = library.requireStudent(ask("Enter Student ID to update: "));
            System.out.println("  Current details: " + s);
            System.out.println("  (Press Enter on any field to keep its current value.)");
            String name = ask("New name [" + s.getName() + "]: ");
            String regNo = ask("New registration number [" + s.getRegistrationNumber() + "]: ");
            String contact = ask("New contact details [" + s.getContact() + "]: ");
            Student updated = library.updateStudent(s.getId(), name, regNo, contact);
            success("Student updated: " + updated);
        } catch (LibraryException e) {
            error(e.getMessage());
        }
    }

    private void removeStudent() {
        printHeading("Remove Student");
        try {
            Student s = library.requireStudent(ask("Enter Student ID to remove: "));
            System.out.println("  Student: " + s);
            if (library.getActiveCountForStudent(s.getId()) > 0) {
                library.removeStudent(s.getId()); // throws the proper explanation
                return;
            }
            if (!confirm("Remove student '" + s.getName() + "' permanently?")) {
                info("Removal cancelled. Nothing was changed.");
                return;
            }
            library.removeStudent(s.getId());
            success("Student removed: " + s.getId() + " - " + s.getName() + ".");
        } catch (LibraryException e) {
            error(e.getMessage());
        }
    }

    // ==================================================================
    // Issue and return actions
    // ==================================================================

    private void issueBook() {
        printHeading("Issue Book");
        try {
            Student student = library.requireStudent(ask("Enter Student ID: "));
            System.out.println("  Student : " + student.getName() + " (" + student.getRegistrationNumber() + ")");
            Book book = library.requireBook(ask("Enter Book ID: "));
            System.out.println("  Book    : '" + book.getTitle() + "' by " + book.getAuthor()
                    + " (available copies: " + book.getAvailableQuantity() + ")");
            IssueRecord r = library.issueBook(student.getId(), book.getId());
            success("Book issued successfully.");
            System.out.println("  Transaction ID : " + r.getRecordId());
            System.out.println("  Issue date     : " + r.getIssueDate());
            System.out.println("  Due date       : " + r.getDueDate() + " (" + library.getLoanDays() + " days)");
        } catch (LibraryException e) {
            error(e.getMessage());
        }
    }

    private void viewStudentIssues() {
        printHeading("Books Issued to a Student");
        try {
            Student s = library.requireStudent(ask("Enter Student ID: "));
            System.out.println("  Student: " + s.getName() + " (" + s.getRegistrationNumber() + ")");
            printRecordTable(library.getActiveRecordsForStudent(s.getId()));
        } catch (LibraryException e) {
            error(e.getMessage());
        }
    }

    private void returnByTransaction() {
        printHeading("Return Book");
        String id = ask("Enter Transaction ID (for example T0001): ");
        completeReturn(id);
    }

    private void returnByStudentAndBook() {
        printHeading("Return Book");
        try {
            Student s = library.requireStudent(ask("Enter Student ID: "));
            Book b = library.requireBook(ask("Enter Book ID: "));
            IssueRecord r = library.findActiveRecord(s.getId(), b.getId());
            if (r == null) {
                error(s.getName() + " does not currently have '" + b.getTitle() + "' issued. Nothing to return.");
                return;
            }
            completeReturn(r.getRecordId());
        } catch (LibraryException e) {
            error(e.getMessage());
        }
    }

    private void completeReturn(String transactionId) {
        try {
            IssueRecord r = library.returnBook(transactionId);
            Book book = library.findBook(r.getBookId());
            Student student = library.findStudent(r.getStudentId());
            int overdue = r.getOverdueDays(r.getReturnDate());
            success("Book returned successfully.");
            System.out.println("  Transaction ID : " + r.getRecordId());
            System.out.println("  Student        : " + (student == null ? r.getStudentId() : student.getName()));
            System.out.println("  Book           : " + (book == null ? r.getBookId() : "'" + book.getTitle() + "'"));
            System.out.println("  Issue date     : " + r.getIssueDate());
            System.out.println("  Due date       : " + r.getDueDate());
            System.out.println("  Return date    : " + r.getReturnDate());
            if (overdue > 0) {
                System.out.println("  *** LATE RETURN: " + overdue + " day(s) overdue ***");
                System.out.println("  Fine to collect: " + money(r.getFine())
                        + " (" + overdue + " day(s) x " + money(library.getFinePerDay()) + " per day)");
            } else {
                System.out.println("  Returned on time. No fine.");
            }
        } catch (LibraryException e) {
            error(e.getMessage());
        }
    }

    private void changeSettings() {
        printHeading("Fine and Loan Settings");
        System.out.println("  Current loan period : " + library.getLoanDays() + " days");
        System.out.println("  Current fine per day: " + money(library.getFinePerDay()));
        System.out.println("  (Press Enter to keep a value. New values apply to future issues and returns.)");
        Double fine = readOptionalDouble("New fine per day (0 - 10000): ", 0, 10000);
        Integer days = readOptionalInt("New loan period in days (1 - 365): ", 1, 365);
        try {
            library.updateSettings(fine, days);
            success("Settings saved. Loan period: " + library.getLoanDays() + " days, fine per day: "
                    + money(library.getFinePerDay()) + ".");
        } catch (LibraryException e) {
            error(e.getMessage());
        }
    }

    // ==================================================================
    // Tables and reports
    // ==================================================================

    private void printBookTable(List<Book> list) {
        if (list.isEmpty()) {
            System.out.println("  (no books to display)");
            return;
        }
        String format = "%-8s %-28s %-20s %-14s %5s %5s %6s%n";
        System.out.printf(format, "ID", "Title", "Author", "Category", "Total", "Avail", "Issued");
        System.out.println(repeat('-', 92));
        for (Book b : list) {
            System.out.printf(format, cut(b.getId(), 8), cut(b.getTitle(), 28), cut(b.getAuthor(), 20),
                    cut(b.getCategory(), 14), b.getTotalQuantity(), b.getAvailableQuantity(), b.getIssuedQuantity());
        }
        System.out.println(repeat('-', 92));
        System.out.println("  " + list.size() + " title(s) listed.");
    }

    private void printStudentTable(List<Student> list) {
        if (list.isEmpty()) {
            System.out.println("  (no students to display)");
            return;
        }
        String format = "%-8s %-24s %-16s %-26s %6s%n";
        System.out.printf(format, "ID", "Name", "Reg. No.", "Contact", "Books");
        System.out.println(repeat('-', 84));
        for (Student s : list) {
            System.out.printf(format, cut(s.getId(), 8), cut(s.getName(), 24), cut(s.getRegistrationNumber(), 16),
                    cut(s.getContact(), 26), library.getActiveCountForStudent(s.getId()));
        }
        System.out.println(repeat('-', 84));
        System.out.println("  " + list.size() + " student(s) listed. ('Books' = books currently issued.)");
    }

    private void printRecordTable(List<IssueRecord> list) {
        if (list.isEmpty()) {
            System.out.println("  (no transactions to display)");
            return;
        }
        LocalDate today = library.today();
        String format = "%-7s %-8s %-16s %-8s %-22s %-10s %-10s %s%n";
        System.out.printf(format, "Txn", "Student", "Name", "Book", "Title", "Issued", "Due", "Status");
        System.out.println(repeat('-', 118));
        for (IssueRecord r : list) {
            Student s = library.findStudent(r.getStudentId());
            Book b = library.findBook(r.getBookId());
            String status;
            if (r.isReturned()) {
                status = "Returned " + r.getReturnDate();
                if (r.getFine() > 0) {
                    status += " (fine " + money(r.getFine()) + ")";
                }
            } else {
                int overdue = r.getOverdueDays(today);
                status = (overdue > 0)
                        ? "OVERDUE " + overdue + " day(s), fine so far " + money(library.calculateFine(overdue))
                        : "Active";
            }
            System.out.printf(format, cut(r.getRecordId(), 7), cut(r.getStudentId(), 8),
                    cut(s == null ? "(removed)" : s.getName(), 16), cut(r.getBookId(), 8),
                    cut(b == null ? "(deleted)" : b.getTitle(), 22), r.getIssueDate(), r.getDueDate(), status);
        }
        System.out.println(repeat('-', 118));
        System.out.println("  " + list.size() + " transaction(s) listed.");
    }

    private void printSummary() {
        printHeading("Library Summary");
        System.out.println("  Book titles            : " + library.getTotalTitles());
        System.out.println("  Total book copies      : " + library.getTotalCopies());
        System.out.println("  Available copies       : " + library.getAvailableCopies());
        System.out.println("  Issued copies          : " + library.getIssuedCopies());
        System.out.println("  Registered students    : " + library.getStudents().size());
        System.out.println("  Active transactions    : " + library.getActiveRecords().size());
        System.out.println("  Overdue books          : " + library.getOverdueRecords().size());
        System.out.println("  Loan period            : " + library.getLoanDays() + " days");
        System.out.println("  Fine per overdue day   : " + money(library.getFinePerDay()));
        System.out.println("  Today's date           : " + library.today());
    }

    // ==================================================================
    // Input helpers (every one of them re-asks on bad input)
    // ==================================================================

    /** Prints a prompt and returns the trimmed line. Ends the program cleanly if input is closed. */
    private String ask(String prompt) {
        System.out.print(prompt);
        System.out.flush();
        if (!scanner.hasNextLine()) {
            throw new InputClosedException();
        }
        return scanner.nextLine().trim();
    }

    private int readChoice(int min, int max) {
        while (true) {
            String text = ask("Enter your choice: ");
            try {
                int choice = Integer.parseInt(text);
                if (choice >= min && choice <= max) {
                    return choice;
                }
            } catch (NumberFormatException ignored) {
                // falls through to the error message below
            }
            if (text.isEmpty()) {
                error("Input cannot be empty. Please enter a number from " + min + " to " + max + ".");
            } else {
                error("Invalid choice '" + text + "'. Please enter a number from " + min + " to " + max + ".");
            }
        }
    }

    private int readInt(String prompt, int min, int max) {
        while (true) {
            String text = ask(prompt);
            if (text.isEmpty()) {
                error("Input cannot be empty. Please enter a whole number.");
                continue;
            }
            Integer value = parseIntInRange(text, min, max);
            if (value != null) {
                return value;
            }
        }
    }

    /** Returns null when the user just presses Enter (meaning "keep current value"). */
    private Integer readOptionalInt(String prompt, int min, int max) {
        while (true) {
            String text = ask(prompt);
            if (text.isEmpty()) {
                return null;
            }
            Integer value = parseIntInRange(text, min, max);
            if (value != null) {
                return value;
            }
        }
    }

    /** Parses a whole number; prints an error and returns null if it is invalid or out of range. */
    private Integer parseIntInRange(String text, int min, int max) {
        try {
            long value = Long.parseLong(text);
            if (value < min) {
                error("Value must be at least " + min + ".");
            } else if (value > max) {
                error("Value must be at most " + max + ".");
            } else {
                return (int) value;
            }
        } catch (NumberFormatException e) {
            error("'" + text + "' is not a valid whole number.");
        }
        return null;
    }

    private Double readOptionalDouble(String prompt, double min, double max) {
        while (true) {
            String text = ask(prompt);
            if (text.isEmpty()) {
                return null;
            }
            try {
                double value = Double.parseDouble(text);
                if (Double.isNaN(value) || Double.isInfinite(value)) {
                    error("'" + text + "' is not a valid number.");
                } else if (value < min || value > max) {
                    error("Value must be between " + (int) min + " and " + (int) max + ".");
                } else {
                    return value;
                }
            } catch (NumberFormatException e) {
                error("'" + text + "' is not a valid number.");
            }
        }
    }

    private boolean confirm(String question) {
        while (true) {
            String text = ask(question + " (y/n): ").toLowerCase(Locale.ROOT);
            if (text.equals("y") || text.equals("yes")) {
                return true;
            }
            if (text.equals("n") || text.equals("no")) {
                return false;
            }
            error("Please type 'y' for yes or 'n' for no.");
        }
    }

    /**
     * Asks for a new book/student ID and keeps asking until it is valid and unique.
     * Returns the ID to use (blank input = auto-generated), or null if the user typed CANCEL.
     */
    private String askNewId(String prompt, boolean forBook) {
        while (true) {
            String text = ask(prompt);
            if (text.equalsIgnoreCase("cancel")) {
                return null;
            }
            try {
                String id = forBook ? library.prepareBookId(text) : library.prepareStudentId(text);
                if (text.isEmpty()) {
                    info("Generated ID: " + id);
                }
                return id;
            } catch (LibraryException e) {
                error(e.getMessage());
            }
        }
    }

    // ==================================================================
    // Output helpers
    // ==================================================================

    private void success(String message) {
        System.out.println("  [SUCCESS] " + message);
    }

    private void error(String message) {
        System.out.println("  [ERROR] " + message);
    }

    private void info(String message) {
        System.out.println("  [INFO] " + message);
    }

    private static String money(double amount) {
        return String.format(Locale.US, "Rs. %.2f", amount);
    }

    private static String cut(String text, int width) {
        if (text == null) {
            return "";
        }
        return (text.length() <= width) ? text : text.substring(0, width - 2) + "..";
    }

    private static String repeat(char c, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(c);
        }
        return sb.toString();
    }
}
