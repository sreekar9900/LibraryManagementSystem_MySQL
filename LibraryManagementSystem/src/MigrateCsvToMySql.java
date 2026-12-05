import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * One-time tool: copies the existing CSV data (books, students, issue records and
 * settings) into the MySQL database described by db.properties.
 *
 * Usage:  java -cp "bin;lib/*" MigrateCsvToMySql [csvFolder] [--db settingsFile]
 *
 * It refuses to run if the database already contains data, so nothing is overwritten.
 */
public class MigrateCsvToMySql {

    public static void main(String[] args) {
        String csvDir = DataStoreFactory.DEFAULT_CSV_DIR;
        String config = DataStoreFactory.DEFAULT_CONFIG;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--db") && i + 1 < args.length) {
                config = args[++i];
            } else if (!args[i].startsWith("--")) {
                csvDir = args[i];
            }
        }
        try {
            if (!Files.isDirectory(Paths.get(csvDir))) {
                throw new IOException("CSV folder not found: " + Paths.get(csvDir).toAbsolutePath());
            }
            Path configFile = Paths.get(config);
            if (!Files.exists(configFile)) {
                throw new IOException("Settings file not found: " + configFile.toAbsolutePath());
            }

            FileManager csv = new FileManager(csvDir);
            csv.initialize();
            List<String> warnings = new ArrayList<>();
            List<Book> books = csv.loadBooks(warnings);
            List<Student> students = csv.loadStudents(warnings);
            List<IssueRecord> records = csv.loadRecords(warnings);
            Properties settings = csv.loadSettings(warnings);
            for (String w : warnings) {
                System.out.println("Warning: " + w);
            }

            MySqlDataStore db = MySqlDataStore.fromConfig(configFile);
            db.initialize();
            List<String> ignore = new ArrayList<>();
            if (!db.loadBooks(ignore).isEmpty() || !db.loadStudents(ignore).isEmpty()
                    || !db.loadRecords(ignore).isEmpty()) {
                System.out.println("The database already contains data, so nothing was copied.");
                System.out.println("(Use an empty database to migrate.)");
                System.exit(1);
            }
            db.saveAll(books, students, records);
            if (settings.getProperty("loanDays") != null && settings.getProperty("finePerDay") != null) {
                db.saveSettings(Integer.parseInt(settings.getProperty("loanDays").trim()),
                        Double.parseDouble(settings.getProperty("finePerDay").trim()));
            }
            System.out.println("Copied to " + db.describe() + ":");
            System.out.println("  " + books.size() + " books, " + students.size() + " students, "
                    + records.size() + " issue records.");
        } catch (IOException | RuntimeException e) {
            System.out.println("Migration failed: " + e.getMessage());
            System.exit(1);
        }
    }
}
