import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Chooses where the data is stored, from the command-line arguments:
 *
 *   (no arguments)       MySQL if db.properties exists, otherwise CSV files in "data"
 *   --db other.properties   MySQL using another settings file
 *   --csv [folder]       CSV files (folder defaults to "data")
 *   folder               CSV files in that folder (same as the old behaviour)
 */
public final class DataStoreFactory {

    public static final String DEFAULT_CONFIG = "db.properties";
    public static final String DEFAULT_CSV_DIR = "data";

    private DataStoreFactory() {
    }

    public static DataStore fromArgs(String[] args) throws IOException {
        boolean csv = false;
        String csvDir = null;
        String config = null;
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            if (a.equals("--csv")) {
                csv = true;
                if (i + 1 < args.length && !args[i + 1].startsWith("--")) {
                    csvDir = args[++i];
                }
            } else if (a.equals("--db")) {
                if (i + 1 >= args.length) {
                    throw new IOException("--db needs the name of a settings file, e.g. --db db.properties");
                }
                config = args[++i];
            } else if (!a.startsWith("--") && csvDir == null) {
                csv = true;
                csvDir = a;
            } else {
                throw new IOException("Unknown option: " + a);
            }
        }
        if (csv) {
            return new FileManager(csvDir != null ? csvDir : DEFAULT_CSV_DIR);
        }
        if (config != null) {
            return MySqlDataStore.fromConfig(requireFile(config));
        }
        Path defaultConfig = Paths.get(DEFAULT_CONFIG);
        if (Files.exists(defaultConfig)) {
            return MySqlDataStore.fromConfig(defaultConfig);
        }
        return new FileManager(DEFAULT_CSV_DIR);
    }

    private static Path requireFile(String name) throws IOException {
        Path p = Paths.get(name);
        if (!Files.exists(p)) {
            throw new IOException("Settings file not found: " + p.toAbsolutePath());
        }
        return p;
    }
}
