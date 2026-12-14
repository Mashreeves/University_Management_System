package util.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * The ONE place where the application opens MySQL connections.
 *
 * <p>Configuration is read from {@code db.properties}. The file is searched in this order:</p>
 * <ol>
 *   <li>{@code ./db.properties} in the current working directory (IntelliJ project root)</li>
 *   <li>{@code db.properties} beside the compiled classes</li>
 *   <li>{@code db.properties} on the classpath (last resort; warn because it can be stale)</li>
 * </ol>
 *
 * <p>Precedence for each key is deliberate: <b>system property, then db.properties, then
 * environment variable</b>. The file is the application's configuration; environment variables
 * only fill in keys the file does not define. This prevents old shell/IDE variables such as
 * {@code DB_USERNAME} from silently hijacking the connection. Explicit overrides still work:</p>
 *
 * <pre>
 *   -Ddb.url=...  -Ddb.username=...  -Ddb.password=...
 *   DB_URL=...    DB_USERNAME=...     DB_PASSWORD=...   (used only when the file is missing the key)
 * </pre>
 *
 * <p>Callers must close every connection:</p>
 *
 * <pre>
 *   try (Connection conn = db.getConnection()) { ... }
 * </pre>
 */
public class DBConnection {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/university_db"
                    + "?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";

    private static final String FILE_NAME = "db.properties";

    private final String url;
    private final String username;
    private final String password;
    private final String configSource;
    private final boolean fileDefinesUsername;

    public DBConnection() {
        LoadedConfig loaded = load();
        Properties file = loaded.properties;
        this.configSource = loaded.source;
        this.fileDefinesUsername = !isBlank(file.getProperty("db.username"));

        this.url = choose("db.url", "DB_URL", file, DEFAULT_URL);
        this.username = choose("db.username", "DB_USERNAME", file, null);
        this.password = choose("db.password", "DB_PASSWORD", file, null);

        if (isBlank(username) || isBlank(password)) {
            throw new IllegalStateException(
                    "No database credentials configured.\n"
                            + "Configuration source: " + configSource + "\n"
                            + "Resolved db.properties path: " + resolvedFilePath() + "\n"
                            + "Username seen: " + (isBlank(username) ? "<missing>" : username) + "\n"
                            + "Copy db.properties.example to db.properties in the project root and set "
                            + "db.username / db.password. The password is never shown.");
        }
    }

    /** Opens one fresh MySQL connection. The caller must close it. */
    public Connection getConnection() throws SQLException {
        try {
            return DriverManager.getConnection(url, username, password);
        } catch (SQLException e) {
            throw new SQLException(
                    e.getMessage()
                            + " [config=" + configSource
                            + ", file=" + resolvedFilePath()
                            + ", user=" + username
                            + ", url=" + url + "]",
                    e.getSQLState(), e.getErrorCode(), e);
        }
    }

    /** A safe description for logs and tests (never includes the password). */
    public String describe() {
        return username + "@" + url
                + " (config: " + configSource
                + ", file: " + resolvedFilePath()
                + (fileDefinesUsername ? ", credentials from file" : ", credentials from override")
                + ")";
    }

    private static final class LoadedConfig {
        final Properties properties;
        final String source;
        LoadedConfig(Properties properties, String source) {
            this.properties = properties;
            this.source = source;
        }
    }

    private static LoadedConfig load() {
        List<String> tried = new ArrayList<>();

        // 1) Working directory / project root (most reliable for IntelliJ runs).
        Path cwdFile = Paths.get(FILE_NAME).toAbsolutePath().normalize();
        tried.add(cwdFile.toString());
        if (Files.isRegularFile(cwdFile)) {
            Properties p = readFile(cwdFile);
            if (!p.isEmpty()) {
                return new LoadedConfig(p, "file:" + cwdFile);
            }
        }

        // 2) Same folder as the classes/jar (useful when launched outside the project root).
        Path codeSource = codeSourceBase();
        if (codeSource != null) {
            Path besideCode = codeSource.resolve(FILE_NAME).toAbsolutePath().normalize();
            if (!besideCode.equals(cwdFile)) {
                tried.add(besideCode.toString());
                if (Files.isRegularFile(besideCode)) {
                    Properties p = readFile(besideCode);
                    if (!p.isEmpty()) {
                        return new LoadedConfig(p, "file:" + besideCode);
                    }
                }
            }
        }

        // 3) Classpath (last resort; may be a stale packaged copy).
        try (InputStream in = DBConnection.class.getClassLoader().getResourceAsStream(FILE_NAME)) {
            if (in != null) {
                Properties p = new Properties();
                p.load(in);
                trimProperties(p);
                if (!p.isEmpty()) {
                    return new LoadedConfig(p,
                            "classpath:" + FILE_NAME + " (WARNING: stale copy possible; prefer " + cwdFile + ")");
                }
            } else {
                tried.add("classpath:" + FILE_NAME);
            }
        } catch (IOException e) {
            tried.add("classpath:" + FILE_NAME + " (" + e.getMessage() + ")");
        }

        return new LoadedConfig(new Properties(), "not found; tried " + tried);
    }

    private static String choose(String fileKey, String envKey, Properties file, String fallback) {
        String systemProperty = System.getProperty(fileKey);
        if (!isBlank(systemProperty)) {
            return systemProperty.trim();
        }
        String fromFile = file.getProperty(fileKey);
        if (!isBlank(fromFile)) {
            return fromFile.trim();
        }
        String fromEnvironment = System.getenv(envKey);
        if (!isBlank(fromEnvironment)) {
            return fromEnvironment.trim();
        }
        return fallback;
    }

    private static Properties readFile(Path path) {
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            properties.load(in);
            trimProperties(properties);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + path + ": " + e.getMessage(), e);
        }
        return properties;
    }

    private static void trimProperties(Properties properties) {
        for (String name : properties.stringPropertyNames()) {
            String value = properties.getProperty(name);
            if (value != null) {
                String trimmed = value.trim();
                if (!trimmed.equals(value)) {
                    properties.setProperty(name, trimmed);
                }
            }
        }
    }

    private static Path codeSourceBase() {
        try {
            Path location = Paths.get(DBConnection.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            if (Files.isRegularFile(location)) {
                location = location.getParent(); // jar file -> its folder
            }
            return location;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String resolvedFilePath() {
        Path cwd = Paths.get(FILE_NAME).toAbsolutePath().normalize();
        if (Files.isRegularFile(cwd)) return cwd + " (exists)";
        return cwd + " (missing)";
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
