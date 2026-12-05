import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Graphical front end (Swing, built on AWT) for the Library Management System.
 *
 * It uses exactly the same Library, FileManager, Book, Student and IssueRecord
 * classes as the console version, so all rules, validation and CSV saving are
 * identical. The console version (LibraryManagementSystem) still works as before.
 *
 * Usage:  java LibraryGUI [dataFolder]      (data folder defaults to "data")
 */
public class LibraryGUI extends JFrame {

    private static final long serialVersionUID = 1L;

    // ---------- Colour palette ----------
    private static final Color SIDEBAR = new Color(0x1E2A44);
    private static final Color SIDEBAR_HOVER = new Color(0x2B3A5C);
    private static final Color ACCENT = new Color(0x4F6BED);
    private static final Color ACCENT_DARK = new Color(0x3B53C4);
    private static final Color DANGER = new Color(0xD64545);
    private static final Color BG = new Color(0xF4F6FB);
    private static final Color CARD = Color.WHITE;
    private static final Color BORDER = new Color(0xE2E6EF);
    private static final Color TEXT = new Color(0x1F2937);
    private static final Color MUTED = new Color(0x6B7280);
    private static final Color ROW_ALT = new Color(0xF8F9FD);
    private static final Color OVERDUE_BG = new Color(0xFDE8E8);

    private static final Font BASE = new Font("Segoe UI", Font.PLAIN, 14);
    private static final Font BOLD = BASE.deriveFont(Font.BOLD);
    private static final Font TITLE = BASE.deriveFont(Font.BOLD, 24f);

    private static final String[] PAGES = {"Dashboard", "Books", "Students", "Issue & Return", "Reports", "Settings"};

    private final Library library;
    private final String storageLabel;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JLabel statusBar = new JLabel(" ");
    private final java.util.List<JButton> navButtons = new java.util.ArrayList<>();
    private final java.util.List<Runnable> refreshers = new java.util.ArrayList<>();

    // ==================================================================
    // Start-up
    // ==================================================================

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            applyTheme();
            Library lib;
            DataStore store;
            try {
                store = DataStoreFactory.fromArgs(args);
                lib = new Library(store, Clock.systemDefaultZone());
            } catch (IOException | LibraryException e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Cannot start", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
                return;
            }
            LibraryGUI gui = new LibraryGUI(lib, store.describe());
            gui.setVisible(true);
            List<String> warnings = lib.getLoadWarnings();
            if (!warnings.isEmpty()) {
                StringBuilder sb = new StringBuilder("Some data files had problems when loading:\n\n");
                for (String w : warnings) {
                    sb.append("- ").append(w).append('\n');
                }
                JOptionPane.showMessageDialog(gui, sb.toString(), "Load warnings", JOptionPane.WARNING_MESSAGE);
            }
        });
    }

    private static void applyTheme() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
            // fall back to default
        }
        UIManager.put("Panel.background", BG);
        UIManager.put("OptionPane.background", CARD);
        UIManager.put("OptionPane.messageFont", BASE);
        UIManager.put("OptionPane.buttonFont", BASE);
        UIManager.put("Label.font", BASE);
        UIManager.put("Label.foreground", TEXT);
        UIManager.put("TextField.font", BASE);
        UIManager.put("ComboBox.font", BASE);
        UIManager.put("Button.font", BASE);
        UIManager.put("Table.font", BASE);
        UIManager.put("CheckBox.font", BASE);
        UIManager.put("Spinner.font", BASE);
        UIManager.put("ToolTip.font", BASE);
        UIManager.put("TabbedPane.font", BOLD);
        UIManager.put("Panel.background", CARD);
        UIManager.put("control", CARD);
    }

    public LibraryGUI(Library library) {
        this(library, "Data saved automatically");
    }

    public LibraryGUI(Library library, String storageLabel) {
        super("Library Management System");
        this.library = library;
        this.storageLabel = storageLabel;
        setDefaultCloseOperation(EXIT_ON_CLOSE); // every change is already saved by Library
        setSize(1180, 720);
        setMinimumSize(new Dimension(980, 600));
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(BG);
        root.add(buildSidebar(), BorderLayout.WEST);

        content.setBackground(BG);
        content.add(buildDashboard(), PAGES[0]);
        content.add(buildBooksPage(), PAGES[1]);
        content.add(buildStudentsPage(), PAGES[2]);
        content.add(buildIssueReturnPage(), PAGES[3]);
        content.add(buildReportsPage(), PAGES[4]);
        content.add(buildSettingsPage(), PAGES[5]);
        root.add(content, BorderLayout.CENTER);

        statusBar.setFont(BASE.deriveFont(13f));
        statusBar.setForeground(MUTED);
        statusBar.setBorder(new EmptyBorder(6, 16, 6, 16));
        statusBar.setOpaque(true);
        statusBar.setBackground(CARD);
        root.add(statusBar, BorderLayout.SOUTH);

        setContentPane(root);
        showPage(0);
    }

    // ==================================================================
    // Navigation
    // ==================================================================

    private JPanel buildSidebar() {
        JPanel side = new JPanel();
        side.setBackground(SIDEBAR);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setPreferredSize(new Dimension(220, 0));
        side.setBorder(new EmptyBorder(24, 12, 16, 12));

        JLabel logo = new JLabel("<html><div style='color:white'>&#128218; Library<br>"
                + "<span style='font-size:11px;color:#9FB0D6'>Management System</span></div></html>");
        logo.setFont(BASE.deriveFont(Font.BOLD, 20f));
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);
        logo.setBorder(new EmptyBorder(0, 10, 24, 0));
        side.add(logo);

        for (int i = 0; i < PAGES.length; i++) {
            final int index = i;
            JButton b = new JButton(PAGES[i]);
            b.setFont(BASE.deriveFont(Font.BOLD, 14f));
            b.setForeground(Color.WHITE);
            b.setBackground(SIDEBAR);
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setBorder(new EmptyBorder(11, 16, 11, 16));
            b.setFocusPainted(false);
            b.setContentAreaFilled(false);
            b.setOpaque(true);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            b.addActionListener(e -> showPage(index));
            b.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    if (b.getBackground() != ACCENT) {
                        b.setBackground(SIDEBAR_HOVER);
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    if (b.getBackground() != ACCENT) {
                        b.setBackground(SIDEBAR);
                    }
                }
            });
            navButtons.add(b);
            side.add(b);
            side.add(Box.createVerticalStrut(4));
        }
        side.add(Box.createVerticalGlue());
        JLabel foot = new JLabel("<html>" + storageLabel.replace(": ", "<br>") + "</html>");
        foot.setForeground(new Color(0x9FB0D6));
        foot.setFont(BASE.deriveFont(12f));
        foot.setBorder(new EmptyBorder(0, 10, 0, 0));
        side.add(foot);
        return side;
    }

    private void showPage(int index) {
        for (int i = 0; i < navButtons.size(); i++) {
            navButtons.get(i).setBackground(i == index ? ACCENT : SIDEBAR);
        }
        refreshAll();
        cards.show(content, PAGES[index]);
    }

    private void refreshAll() {
        for (Runnable r : refreshers) {
            r.run();
        }
    }

    // ==================================================================
    // Reusable UI helpers
    // ==================================================================

    private static JPanel page(String title, String subtitle) {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setBackground(BG);
        p.setBorder(new EmptyBorder(24, 28, 16, 28));
        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(title);
        t.setFont(TITLE);
        t.setForeground(TEXT);
        JLabel s = new JLabel(subtitle);
        s.setForeground(MUTED);
        head.add(t);
        head.add(Box.createVerticalStrut(2));
        head.add(s);
        p.add(head, BorderLayout.NORTH);
        return p;
    }

    private static JPanel card(LayoutManager layout) {
        JPanel c = new JPanel(layout);
        c.setBackground(CARD);
        c.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER), new EmptyBorder(14, 16, 14, 16)));
        return c;
    }

    private static JButton button(String text, boolean primary) {
        return button(text, primary ? ACCENT : CARD, primary ? Color.WHITE : TEXT, primary);
    }

    private static JButton dangerButton(String text) {
        return button(text, DANGER, Color.WHITE, true);
    }

    private static JButton button(String text, Color bg, Color fg, boolean filled) {
        JButton b = new JButton(text);
        b.setFont(BOLD);
        b.setBackground(bg);
        b.setForeground(fg);
        b.setFocusPainted(false);
        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(filled ? bg : BORDER), new EmptyBorder(8, 18, 8, 18)));
        return b;
    }

    private static JTextField field(int columns) {
        JTextField f = new JTextField(columns);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER), new EmptyBorder(6, 8, 6, 8)));
        return f;
    }

    private static JLabel muted(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(MUTED);
        return l;
    }

    /** Read-only table model. */
    private static DefaultTableModel model(String... columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private JTable table(DefaultTableModel m) {
        JTable t = new JTable(m);
        t.setRowHeight(32);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFillsViewportHeight(true);
        t.setSelectionBackground(new Color(0xDCE3FD));
        t.setSelectionForeground(TEXT);
        t.setForeground(TEXT);
        t.setAutoCreateRowSorter(false);
        t.setRowSorter(new TableRowSorter<>(m));
        JTableHeader h = t.getTableHeader();
        h.setFont(BOLD);
        h.setBackground(new Color(0xEEF1F9));
        h.setForeground(TEXT);
        h.setPreferredSize(new Dimension(0, 34));
        h.setReorderingAllowed(false);
        t.setDefaultRenderer(Object.class, new StripedRenderer());
        return t;
    }

    private static JScrollPane scroll(JTable t) {
        JScrollPane sp = new JScrollPane(t);
        sp.setBorder(BorderFactory.createLineBorder(BORDER));
        sp.getViewport().setBackground(CARD);
        return sp;
    }

    /** Zebra striping; rows whose last-but-nothing marker says "OVERDUE" in the status column turn red. */
    private static class StripedRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, false, row, column);
            setBorder(new EmptyBorder(0, 10, 0, 10));
            if (!isSelected) {
                boolean overdue = false;
                for (int col = 0; col < table.getColumnCount(); col++) {
                    if ("Status".equals(table.getColumnName(col))) {
                        Object s = table.getValueAt(row, col);
                        overdue = s != null && s.toString().startsWith("Overdue");
                    }
                }
                c.setBackground(overdue ? OVERDUE_BG : (row % 2 == 0 ? CARD : ROW_ALT));
                c.setForeground(overdue ? new Color(0x9B1C1C) : TEXT);
            }
            return c;
        }
    }

    private void setStatus(String message) {
        statusBar.setText(message);
    }

    private void error(String message) {
        setStatus("Error: " + message);
        JOptionPane.showMessageDialog(this, message, "Cannot complete action", JOptionPane.ERROR_MESSAGE);
    }

    private void success(String message) {
        setStatus(message);
    }

    private static String money(double amount) {
        return String.format(Locale.US, "Rs. %.2f", amount);
    }

    private boolean confirm(String message, String title) {
        return JOptionPane.showConfirmDialog(this, message, title, JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private static Integer parseQuantity(String text) {
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---------- table fillers ----------

    private void fillBooks(DefaultTableModel m, List<Book> list) {
        m.setRowCount(0);
        for (Book b : list) {
            m.addRow(new Object[]{b.getId(), b.getTitle(), b.getAuthor(), b.getCategory(),
                    b.getTotalQuantity(), b.getAvailableQuantity(), b.getIssuedQuantity()});
        }
    }

    private static final String[] BOOK_COLS = {"ID", "Title", "Author", "Category", "Total", "Available", "Issued"};
    private static final String[] STUDENT_COLS = {"ID", "Name", "Reg. No.", "Contact", "Books out"};
    private static final String[] RECORD_COLS = {"Txn ID", "Student", "Book", "Issued", "Due", "Returned", "Fine", "Status"};

    private void fillStudents(DefaultTableModel m, List<Student> list) {
        m.setRowCount(0);
        for (Student s : list) {
            m.addRow(new Object[]{s.getId(), s.getName(), s.getRegistrationNumber(), s.getContact(),
                    library.getActiveCountForStudent(s.getId())});
        }
    }

    private void fillRecords(DefaultTableModel m, List<IssueRecord> list) {
        m.setRowCount(0);
        LocalDate today = library.today();
        for (IssueRecord r : list) {
            Student s = library.findStudent(r.getStudentId());
            Book b = library.findBook(r.getBookId());
            String status;
            double fine = r.getFine();
            if (r.isReturned()) {
                status = "Returned";
            } else {
                int days = r.getOverdueDays(today);
                if (days > 0) {
                    status = "Overdue (" + days + "d)";
                    fine = library.calculateFine(days);
                } else {
                    status = "Issued";
                    fine = 0;
                }
            }
            m.addRow(new Object[]{
                    r.getRecordId(),
                    r.getStudentId() + (s != null ? " - " + s.getName() : ""),
                    r.getBookId() + (b != null ? " - " + b.getTitle() : ""),
                    r.getIssueDate(), r.getDueDate(),
                    r.isReturned() ? r.getReturnDate().toString() : "-",
                    money(fine), status});
        }
    }

    private static void widths(JTable t, int... w) {
        for (int i = 0; i < w.length && i < t.getColumnCount(); i++) {
            t.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        }
    }

    // ==================================================================
    // Dashboard
    // ==================================================================

    private JPanel buildDashboard() {
        JPanel p = page("Dashboard", "A quick overview of the library");

        JPanel stats = new JPanel(new GridLayout(1, 6, 14, 0));
        stats.setOpaque(false);
        JLabel titles = statValue(), copies = statValue(), avail = statValue(),
                issued = statValue(), studs = statValue(), overdue = statValue();
        stats.add(statCard("Book titles", titles, ACCENT));
        stats.add(statCard("Total copies", copies, new Color(0x7C5CE6)));
        stats.add(statCard("Available", avail, new Color(0x2E9E6B)));
        stats.add(statCard("Issued", issued, new Color(0xE0902B)));
        stats.add(statCard("Students", studs, new Color(0x2A8FBD)));
        stats.add(statCard("Overdue", overdue, DANGER));

        DefaultTableModel m = model(RECORD_COLS);
        JTable t = table(m);
        widths(t, 80, 170, 200, 100, 100, 100, 90, 130);

        JPanel overdueCard = card(new BorderLayout(0, 10));
        JLabel h = new JLabel("Overdue books");
        h.setFont(BASE.deriveFont(Font.BOLD, 16f));
        overdueCard.add(h, BorderLayout.NORTH);
        overdueCard.add(scroll(t), BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 16));
        center.setOpaque(false);
        center.add(stats, BorderLayout.NORTH);
        center.add(overdueCard, BorderLayout.CENTER);
        p.add(center, BorderLayout.CENTER);

        refreshers.add(() -> {
            titles.setText(String.valueOf(library.getTotalTitles()));
            copies.setText(String.valueOf(library.getTotalCopies()));
            avail.setText(String.valueOf(library.getAvailableCopies()));
            issued.setText(String.valueOf(library.getIssuedCopies()));
            studs.setText(String.valueOf(library.getStudents().size()));
            overdue.setText(String.valueOf(library.getOverdueRecords().size()));
            fillRecords(m, library.getOverdueRecords());
        });
        return p;
    }

    private static JLabel statValue() {
        JLabel l = new JLabel("0");
        l.setFont(BASE.deriveFont(Font.BOLD, 30f));
        return l;
    }

    private static JPanel statCard(String caption, JLabel value, Color color) {
        JPanel c = card(new BorderLayout(0, 4));
        c.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(4, 0, 0, 0, color),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 1, 1, 1, BORDER), new EmptyBorder(12, 14, 12, 14))));
        value.setForeground(color);
        c.add(value, BorderLayout.CENTER);
        c.add(muted(caption), BorderLayout.SOUTH);
        return c;
    }

    // ==================================================================
    // Books
    // ==================================================================

    private JPanel buildBooksPage() {
        JPanel p = page("Books", "Add, edit, search and remove books");
        DefaultTableModel m = model(BOOK_COLS);
        JTable t = table(m);
        widths(t, 60, 260, 180, 120, 60, 80, 60);

        JTextField search = field(22);
        JComboBox<String> by = new JComboBox<>(new String[]{"Everything", "ID", "Title", "Author"});
        JButton go = button("Search", true);
        JButton clear = button("Show all", false);
        JButton add = button("+ Add book", true);
        JButton edit = button("Edit", false);
        JButton del = dangerButton("Delete");

        Supplier<List<Book>> all = library::getBooks;
        Runnable reload = () -> fillBooks(m, all.get());

        Runnable doSearch = () -> {
            String field;
            switch (by.getSelectedIndex()) {
                case 1: field = Library.SEARCH_ID; break;
                case 2: field = Library.SEARCH_TITLE; break;
                case 3: field = Library.SEARCH_AUTHOR; break;
                default: field = Library.SEARCH_ANY; break;
            }
            try {
                List<Book> found = library.searchBooks(field, search.getText());
                fillBooks(m, found);
                setStatus(found.size() + " book(s) found.");
            } catch (LibraryException ex) {
                error(ex.getMessage());
            }
        };
        go.addActionListener(e -> doSearch.run());
        search.addActionListener(e -> doSearch.run());
        clear.addActionListener(e -> {
            search.setText("");
            reload.run();
            setStatus("Showing all books.");
        });

        add.addActionListener(e -> {
            if (bookDialog(null)) {
                refreshAll();
            }
        });
        edit.addActionListener(e -> {
            Book b = selectedBook(t, m);
            if (b != null && bookDialog(b)) {
                refreshAll();
            }
        });
        del.addActionListener(e -> {
            Book b = selectedBook(t, m);
            if (b == null) {
                return;
            }
            if (confirm("Delete '" + b.getTitle() + "' (" + b.getId() + ")?", "Delete book")) {
                try {
                    library.deleteBook(b.getId());
                    success("Deleted book " + b.getId() + ".");
                    refreshAll();
                } catch (LibraryException ex) {
                    error(ex.getMessage());
                }
            }
        });
        t.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    edit.doClick();
                }
            }
        });

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bar.setOpaque(false);
        bar.add(search);
        bar.add(by);
        bar.add(go);
        bar.add(clear);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        actions.add(add);
        actions.add(edit);
        actions.add(del);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(bar, BorderLayout.WEST);
        top.add(actions, BorderLayout.EAST);

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);
        body.add(top, BorderLayout.NORTH);
        body.add(scroll(t), BorderLayout.CENTER);
        p.add(body, BorderLayout.CENTER);

        refreshers.add(() -> {
            if (search.getText().trim().isEmpty()) {
                reload.run();
            }
        });
        return p;
    }

    private Book selectedBook(JTable t, DefaultTableModel m) {
        int row = t.getSelectedRow();
        if (row < 0) {
            setStatus("Select a book in the table first.");
            JOptionPane.showMessageDialog(this, "Please select a book in the table first.",
                    "No book selected", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        String id = m.getValueAt(t.convertRowIndexToModel(row), 0).toString();
        return library.findBook(id);
    }

    /** Add (book == null) or edit dialog. Returns true if something was saved. */
    private boolean bookDialog(Book book) {
        boolean editing = book != null;
        JTextField id = field(18);
        JTextField title = field(18);
        JTextField author = field(18);
        JTextField category = field(18);
        JSpinner qty = new JSpinner(new SpinnerNumberModel(1, 1, Library.MAX_QUANTITY, 1));
        if (editing) {
            id.setText(book.getId());
            id.setEditable(false);
            title.setText(book.getTitle());
            author.setText(book.getAuthor());
            category.setText(book.getCategory());
            qty.setValue(book.getTotalQuantity());
        }
        JPanel form = formPanel(
                new String[]{"Book ID" + (editing ? "" : " (blank = automatic)"), "Title", "Author",
                        "Category (blank = General)", "Total copies"},
                new JComponent[]{id, title, author, category, qty});
        while (true) {
            int res = JOptionPane.showConfirmDialog(this, form, editing ? "Edit book" : "Add new book",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (res != JOptionPane.OK_OPTION) {
                return false;
            }
            try {
                int quantity = (Integer) qty.getValue();
                if (editing) {
                    library.updateBook(book.getId(), title.getText(), author.getText(),
                            category.getText(), quantity);
                    success("Updated book " + book.getId() + ".");
                } else {
                    Book added = library.addBook(id.getText(), title.getText(), author.getText(),
                            category.getText(), quantity);
                    success("Added book " + added.getId() + " - " + added.getTitle() + ".");
                }
                return true;
            } catch (LibraryException ex) {
                error(ex.getMessage()); // show the problem, then let the user correct the form
            }
        }
    }

    private static JPanel formPanel(String[] labels, JComponent[] inputs) {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(CARD);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(5, 4, 5, 4);
        gc.anchor = GridBagConstraints.WEST;
        for (int i = 0; i < labels.length; i++) {
            gc.gridx = 0;
            gc.gridy = i;
            gc.fill = GridBagConstraints.NONE;
            form.add(new JLabel(labels[i]), gc);
            gc.gridx = 1;
            gc.fill = GridBagConstraints.HORIZONTAL;
            gc.weightx = 1;
            form.add(inputs[i], gc);
        }
        return form;
    }

    // ==================================================================
    // Students
    // ==================================================================

    private JPanel buildStudentsPage() {
        JPanel p = page("Students", "Register and manage library members");
        DefaultTableModel m = model(STUDENT_COLS);
        JTable t = table(m);
        widths(t, 70, 220, 160, 220, 80);

        JTextField search = field(24);
        JButton go = button("Search", true);
        JButton clear = button("Show all", false);
        JButton add = button("+ Add student", true);
        JButton edit = button("Edit", false);
        JButton del = dangerButton("Remove");

        Runnable reload = () -> fillStudents(m, library.getStudents());
        Runnable doSearch = () -> {
            try {
                List<Student> found = library.searchStudents(search.getText());
                fillStudents(m, found);
                setStatus(found.size() + " student(s) found.");
            } catch (LibraryException ex) {
                error(ex.getMessage());
            }
        };
        go.addActionListener(e -> doSearch.run());
        search.addActionListener(e -> doSearch.run());
        clear.addActionListener(e -> {
            search.setText("");
            reload.run();
            setStatus("Showing all students.");
        });
        add.addActionListener(e -> {
            if (studentDialog(null)) {
                refreshAll();
            }
        });
        edit.addActionListener(e -> {
            Student s = selectedStudent(t, m);
            if (s != null && studentDialog(s)) {
                refreshAll();
            }
        });
        del.addActionListener(e -> {
            Student s = selectedStudent(t, m);
            if (s == null) {
                return;
            }
            if (confirm("Remove " + s.getName() + " (" + s.getId() + ")?", "Remove student")) {
                try {
                    library.removeStudent(s.getId());
                    success("Removed student " + s.getId() + ".");
                    refreshAll();
                } catch (LibraryException ex) {
                    error(ex.getMessage());
                }
            }
        });
        t.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    edit.doClick();
                }
            }
        });

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bar.setOpaque(false);
        bar.add(search);
        bar.add(go);
        bar.add(clear);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        actions.add(add);
        actions.add(edit);
        actions.add(del);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(bar, BorderLayout.WEST);
        top.add(actions, BorderLayout.EAST);

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);
        body.add(top, BorderLayout.NORTH);
        body.add(scroll(t), BorderLayout.CENTER);
        p.add(body, BorderLayout.CENTER);

        refreshers.add(() -> {
            if (search.getText().trim().isEmpty()) {
                reload.run();
            }
        });
        return p;
    }

    private Student selectedStudent(JTable t, DefaultTableModel m) {
        int row = t.getSelectedRow();
        if (row < 0) {
            setStatus("Select a student in the table first.");
            JOptionPane.showMessageDialog(this, "Please select a student in the table first.",
                    "No student selected", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return library.findStudent(m.getValueAt(t.convertRowIndexToModel(row), 0).toString());
    }

    private boolean studentDialog(Student student) {
        boolean editing = student != null;
        JTextField id = field(18);
        JTextField name = field(18);
        JTextField reg = field(18);
        JTextField contact = field(18);
        if (editing) {
            id.setText(student.getId());
            id.setEditable(false);
            name.setText(student.getName());
            reg.setText(student.getRegistrationNumber());
            contact.setText(student.getContact());
        }
        JPanel form = formPanel(
                new String[]{"Student ID" + (editing ? "" : " (blank = automatic)"), "Full name",
                        "Registration number", "Contact (phone / email)"},
                new JComponent[]{id, name, reg, contact});
        while (true) {
            int res = JOptionPane.showConfirmDialog(this, form, editing ? "Edit student" : "Add new student",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (res != JOptionPane.OK_OPTION) {
                return false;
            }
            try {
                if (editing) {
                    library.updateStudent(student.getId(), name.getText(), reg.getText(), contact.getText());
                    success("Updated student " + student.getId() + ".");
                } else {
                    Student added = library.addStudent(id.getText(), name.getText(), reg.getText(), contact.getText());
                    success("Added student " + added.getId() + " - " + added.getName() + ".");
                }
                return true;
            } catch (LibraryException ex) {
                error(ex.getMessage());
            }
        }
    }

    // ==================================================================
    // Issue & Return
    // ==================================================================

    private JPanel buildIssueReturnPage() {
        JPanel p = page("Issue & Return", "Lend books to students and take them back");

        // ----- left: issue form -----
        JComboBox<Student> studentBox = new JComboBox<>();
        JComboBox<Book> bookBox = new JComboBox<>();
        studentBox.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean sel, boolean focus) {
                Student s = (Student) value;
                return super.getListCellRendererComponent(list,
                        s == null ? "" : s.getId() + " - " + s.getName(), index, sel, focus);
            }
        });
        bookBox.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean sel, boolean focus) {
                Book b = (Book) value;
                return super.getListCellRendererComponent(list,
                        b == null ? "" : b.getId() + " - " + b.getTitle() + " (" + b.getAvailableQuantity() + " left)",
                        index, sel, focus);
            }
        });
        JLabel rules = muted("<html>Loan period: " + library.getLoanDays() + " days<br>Max "
                + Library.MAX_BOOKS_PER_STUDENT + " books per student</html>");
        JButton issue = button("Issue book", true);

        JPanel issueCard = card(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(2, 6, 2, 6);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.gridy = 0;
        gc.gridx = 0;
        gc.gridwidth = 4;
        JLabel h = new JLabel("Issue a book");
        h.setFont(BASE.deriveFont(Font.BOLD, 16f));
        issueCard.add(h, gc);
        gc.gridwidth = 1;
        gc.gridy = 1;
        gc.gridx = 0;
        gc.weightx = 1;
        issueCard.add(muted("Student"), gc);
        gc.gridx = 1;
        issueCard.add(muted("Book (only available copies)"), gc);
        gc.gridx = 2;
        gc.weightx = 0;
        issueCard.add(Box.createHorizontalStrut(1), gc);
        gc.gridx = 3;
        issueCard.add(Box.createHorizontalStrut(1), gc);
        gc.gridy = 2;
        gc.gridx = 0;
        gc.weightx = 1;
        issueCard.add(studentBox, gc);
        gc.gridx = 1;
        issueCard.add(bookBox, gc);
        gc.gridx = 2;
        gc.weightx = 0;
        issueCard.add(issue, gc);
        gc.gridx = 3;
        issueCard.add(rules, gc);

        // ----- right: transactions -----
        DefaultTableModel m = model(RECORD_COLS);
        JTable t = table(m);
        widths(t, 80, 180, 220, 100, 100, 100, 90, 130);
        JCheckBox showAll = new JCheckBox("Include returned books");
        showAll.setOpaque(false);
        JButton ret = button("Return selected book", true);

        JPanel txCard = card(new BorderLayout(0, 10));
        JPanel txTop = new JPanel(new BorderLayout());
        txTop.setOpaque(false);
        JLabel h2 = new JLabel("Transactions");
        h2.setFont(BASE.deriveFont(Font.BOLD, 16f));
        txTop.add(h2, BorderLayout.WEST);
        txTop.add(showAll, BorderLayout.EAST);
        txCard.add(txTop, BorderLayout.NORTH);
        txCard.add(scroll(t), BorderLayout.CENTER);
        JPanel txBottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        txBottom.setOpaque(false);
        txBottom.add(ret);
        txCard.add(txBottom, BorderLayout.SOUTH);

        JPanel body = new JPanel(new BorderLayout(0, 16));
        body.setOpaque(false);
        body.add(issueCard, BorderLayout.NORTH);
        body.add(txCard, BorderLayout.CENTER);
        p.add(body, BorderLayout.CENTER);

        Runnable reload = () -> {
            Object keepStudent = studentBox.getSelectedItem();
            Object keepBook = bookBox.getSelectedItem();
            studentBox.removeAllItems();
            for (Student s : library.getStudents()) {
                studentBox.addItem(s);
            }
            bookBox.removeAllItems();
            for (Book b : library.getAvailableBooks()) {
                bookBox.addItem(b);
            }
            if (keepStudent != null) {
                studentBox.setSelectedItem(keepStudent);
            }
            if (keepBook != null) {
                bookBox.setSelectedItem(keepBook);
            }
            rules.setText("<html>Loan period: " + library.getLoanDays() + " days<br>Max "
                    + Library.MAX_BOOKS_PER_STUDENT + " books per student</html>");
            fillRecords(m, showAll.isSelected() ? library.getAllRecords() : library.getActiveRecords());
        };
        refreshers.add(reload);
        showAll.addActionListener(e -> reload.run());

        issue.addActionListener(e -> {
            Student s = (Student) studentBox.getSelectedItem();
            Book b = (Book) bookBox.getSelectedItem();
            if (s == null || b == null) {
                error("Choose both a student and a book. (If the lists are empty, add students/books first.)");
                return;
            }
            try {
                IssueRecord r = library.issueBook(s.getId(), b.getId());
                success("Issued '" + b.getTitle() + "' to " + s.getName() + " - transaction "
                        + r.getRecordId() + ", due " + r.getDueDate() + ".");
                refreshAll();
                JOptionPane.showMessageDialog(this,
                        "Transaction " + r.getRecordId() + "\n'" + b.getTitle() + "' issued to " + s.getName()
                                + "\nDue date: " + r.getDueDate(),
                        "Book issued", JOptionPane.INFORMATION_MESSAGE);
            } catch (LibraryException ex) {
                error(ex.getMessage());
            }
        });

        ret.addActionListener(e -> {
            int row = t.getSelectedRow();
            if (row < 0) {
                error("Select a transaction in the table first.");
                return;
            }
            String txnId = m.getValueAt(t.convertRowIndexToModel(row), 0).toString();
            IssueRecord rec = library.findRecord(txnId);
            if (rec == null) {
                error("Transaction not found.");
                return;
            }
            if (rec.isReturned()) {
                error("Transaction " + txnId + " was already returned on " + rec.getReturnDate() + ".");
                return;
            }
            int overdue = rec.getOverdueDays(library.today());
            String msg = "Return transaction " + txnId + "?";
            if (overdue > 0) {
                msg += "\n\nThis book is " + overdue + " day(s) overdue. Fine: "
                        + money(library.calculateFine(overdue));
            }
            if (!confirm(msg, "Return book")) {
                return;
            }
            try {
                IssueRecord done = library.returnBook(txnId);
                success("Returned transaction " + txnId + ". Fine: " + money(done.getFine()) + ".");
                refreshAll();
            } catch (LibraryException ex) {
                error(ex.getMessage());
            }
        });
        return p;
    }

    // ==================================================================
    // Reports
    // ==================================================================

    private JPanel buildReportsPage() {
        JPanel p = page("Reports", "Overdue books, history and stock");

        DefaultTableModel overdueM = model(RECORD_COLS);
        DefaultTableModel historyM = model(RECORD_COLS);
        DefaultTableModel availM = model(BOOK_COLS);
        DefaultTableModel issuedM = model(BOOK_COLS);
        JTable overdueT = table(overdueM);
        JTable historyT = table(historyM);
        JTable availT = table(availM);
        JTable issuedT = table(issuedM);
        widths(overdueT, 80, 170, 200, 100, 100, 100, 90, 130);
        widths(historyT, 80, 170, 200, 100, 100, 100, 90, 130);
        widths(availT, 60, 260, 180, 120, 60, 80, 60);
        widths(issuedT, 60, 260, 180, 120, 60, 80, 60);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setBackground(CARD);
        tabs.addTab("Overdue", scroll(overdueT));
        tabs.addTab("All transactions", scroll(historyT));
        tabs.addTab("Available books", scroll(availT));
        tabs.addTab("Issued books", scroll(issuedT));
        p.add(tabs, BorderLayout.CENTER);

        refreshers.add(() -> {
            fillRecords(overdueM, library.getOverdueRecords());
            fillRecords(historyM, library.getAllRecords());
            fillBooks(availM, library.getAvailableBooks());
            fillBooks(issuedM, library.getIssuedBooks());
        });
        return p;
    }

    // ==================================================================
    // Settings
    // ==================================================================

    private JPanel buildSettingsPage() {
        JPanel p = page("Settings", "Loan period and fine rate (apply to future issues and returns)");
        JSpinner days = new JSpinner(new SpinnerNumberModel(library.getLoanDays(), 1, 365, 1));
        JSpinner fine = new JSpinner(new SpinnerNumberModel(library.getFinePerDay(), 0.0, 10000.0, 0.5));
        JButton save = button("Save settings", true);

        JPanel c = card(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(8, 4, 8, 12);
        gc.anchor = GridBagConstraints.WEST;
        gc.gridx = 0;
        gc.gridy = 0;
        c.add(new JLabel("Loan period (days)"), gc);
        gc.gridx = 1;
        c.add(days, gc);
        gc.gridx = 0;
        gc.gridy = 1;
        c.add(new JLabel("Fine per overdue day (Rs.)"), gc);
        gc.gridx = 1;
        c.add(fine, gc);
        gc.gridx = 1;
        gc.gridy = 2;
        c.add(save, gc);

        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        wrap.setOpaque(false);
        wrap.add(c);
        p.add(wrap, BorderLayout.CENTER);

        save.addActionListener(e -> {
            try {
                library.updateSettings(((Number) fine.getValue()).doubleValue(), ((Number) days.getValue()).intValue());
                success("Settings saved: " + library.getLoanDays() + " days, " + money(library.getFinePerDay()) + " per day.");
                refreshAll();
            } catch (LibraryException ex) {
                error(ex.getMessage());
            }
        });
        refreshers.add(() -> {
            days.setValue(library.getLoanDays());
            fine.setValue(library.getFinePerDay());
        });
        return p;
    }
}
