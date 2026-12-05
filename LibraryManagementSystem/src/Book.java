/**
 * Represents one book title in the library catalogue.
 *
 * A title can have several physical copies. The class keeps track of how many
 * copies the library owns (totalQuantity) and how many are on the shelf right
 * now (availableQuantity). Issued copies = total - available.
 */
public final class Book {

    private final String id;
    private String title;
    private String author;
    private String category;
    private int totalQuantity;
    private int availableQuantity;

    /** Creates a brand-new book where every copy is available. */
    public Book(String id, String title, String author, String category, int totalQuantity) {
        this(id, title, author, category, totalQuantity, totalQuantity);
    }

    /** Creates a book with an explicit available count (used when loading from file). */
    public Book(String id, String title, String author, String category,
                int totalQuantity, int availableQuantity) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.category = category;
        setQuantities(totalQuantity, availableQuantity);
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public int getTotalQuantity() {
        return totalQuantity;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }

    public int getIssuedQuantity() {
        return totalQuantity - availableQuantity;
    }

    public boolean isAvailable() {
        return availableQuantity > 0;
    }

    /** Sets both counts at once; rejects impossible combinations. */
    public void setQuantities(int total, int available) {
        if (total < 0 || available < 0 || available > total) {
            throw new IllegalArgumentException(
                    "Invalid quantities for book " + id + " (total=" + total + ", available=" + available + ")");
        }
        this.totalQuantity = total;
        this.availableQuantity = available;
    }

    /**
     * Changes the number of copies owned. Copies that are currently issued stay
     * issued, so the available count moves by the same amount as the total.
     */
    public void changeTotalQuantity(int newTotal) {
        int issued = getIssuedQuantity();
        if (newTotal < issued) {
            throw new IllegalArgumentException(
                    "Total quantity (" + newTotal + ") cannot be lower than issued copies (" + issued + ").");
        }
        this.totalQuantity = newTotal;
        this.availableQuantity = newTotal - issued;
    }

    /** Takes one copy off the shelf. */
    public void issueCopy() {
        if (availableQuantity <= 0) {
            throw new IllegalStateException("No copies of '" + title + "' are available.");
        }
        availableQuantity--;
    }

    /** Puts one copy back on the shelf. */
    public void returnCopy() {
        if (availableQuantity >= totalQuantity) {
            throw new IllegalStateException("All copies of '" + title + "' are already on the shelf.");
        }
        availableQuantity++;
    }

    @Override
    public String toString() {
        return id + " | " + title + " | " + author + " | " + category
                + " | total=" + totalQuantity + " | available=" + availableQuantity;
    }
}
