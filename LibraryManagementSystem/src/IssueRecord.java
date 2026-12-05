import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * One book-issue transaction: which student took which book, when it was
 * issued, when it is due, and (once returned) when it came back and what fine
 * was charged.
 *
 * A record with no return date is "active" (the book is still out).
 */
public class IssueRecord {

    private final String recordId;
    private final String studentId;
    private final String bookId;
    private final LocalDate issueDate;
    private final LocalDate dueDate;
    private LocalDate returnDate; // null while the book is still issued
    private double fine;

    /** Creates a new, active transaction. */
    public IssueRecord(String recordId, String studentId, String bookId,
                       LocalDate issueDate, LocalDate dueDate) {
        this(recordId, studentId, bookId, issueDate, dueDate, null, 0.0);
    }

    /** Creates a transaction with all fields (used when loading from file). */
    public IssueRecord(String recordId, String studentId, String bookId,
                       LocalDate issueDate, LocalDate dueDate,
                       LocalDate returnDate, double fine) {
        if (returnDate != null && returnDate.isBefore(issueDate)) {
            throw new IllegalArgumentException("Return date is before issue date for " + recordId);
        }
        this.recordId = recordId;
        this.studentId = studentId;
        this.bookId = bookId;
        this.issueDate = issueDate;
        this.dueDate = dueDate;
        this.returnDate = returnDate;
        this.fine = fine;
    }

    public String getRecordId() {
        return recordId;
    }

    public String getStudentId() {
        return studentId;
    }

    public String getBookId() {
        return bookId;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public LocalDate getReturnDate() {
        return returnDate;
    }

    public double getFine() {
        return fine;
    }

    public boolean isReturned() {
        return returnDate != null;
    }

    /**
     * Number of days past the due date. For a returned book this is measured at
     * the return date; for an active book it is measured at {@code asOf}.
     * Never negative.
     */
    public int getOverdueDays(LocalDate asOf) {
        LocalDate reference = (returnDate != null) ? returnDate : asOf;
        long days = ChronoUnit.DAYS.between(dueDate, reference);
        return (int) Math.max(0, days);
    }

    /** Marks the transaction as returned. */
    public void markReturned(LocalDate date, double fineAmount) {
        if (returnDate != null) {
            throw new IllegalStateException("Transaction " + recordId + " is already returned.");
        }
        this.returnDate = date;
        this.fine = fineAmount;
    }

    @Override
    public String toString() {
        return recordId + " | student=" + studentId + " | book=" + bookId
                + " | issued=" + issueDate + " | due=" + dueDate
                + " | returned=" + (returnDate == null ? "-" : returnDate.toString());
    }
}
