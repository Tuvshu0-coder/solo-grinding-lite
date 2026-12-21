// DBManager: the ONE place that knows where the database is and how to connect.
//
// Unlike Lesson 10, DAOs do not open their own connection: a DAO receives a Connection in its
// constructor. That lets one action (e.g. finishing a task: XP + quests + achievements + level)
// run several DAOs inside ONE transaction, so it is all saved or none of it is.
//
// The MySQL address, user and password come from db.properties (see db.properties.example).
// That file is not committed to Git, so your password never leaves your computer.
// On a server (Render) there is no db.properties: set DB_URL, DB_USER and DB_PASSWORD instead.
package util;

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
import java.util.Properties;

public final class DBManager {

    private static final int LOCK_WAIT_SECONDS = 10;

    private static volatile Properties settings;
    private static volatile String urlOverride;

    private DBManager() {}

    /** Reads db.properties (or the file named by -Dsg.db.config) once; on a server, the DB_* variables. */
    private static Properties settings() throws SQLException {
        if (settings == null && System.getenv("DB_URL") != null) {
            Properties p = new Properties();
            p.setProperty("url", System.getenv("DB_URL"));
            p.setProperty("user", System.getenv().getOrDefault("DB_USER", ""));
            p.setProperty("password", System.getenv().getOrDefault("DB_PASSWORD", ""));
            settings = p;
        }
        if (settings == null) {
            Path file = Path.of(System.getProperty("sg.db.config", "db.properties"));
            Properties p = new Properties();
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                p.load(in);
            } catch (IOException e) {
                throw new SQLException("Cannot read " + file.toAbsolutePath()
                        + ". Copy db.properties.example to db.properties and set your MySQL password.", e);
            }
            settings = p;
        }
        return settings;
    }


    private static String required(String key) throws SQLException {
        String value = settings().getProperty(key);
        if (value == null) throw new SQLException("db.properties has no \"" + key + "\" line.");
        return value;
    }

    /** Tests switch to the throwaway database named by "testUrl". */
    public static void useTestDatabase() throws SQLException {
        urlOverride = required("testUrl");
    }

    public static Connection getConnection() throws SQLException {
        String url = urlOverride != null ? urlOverride : required("url");
        // shortcut: a new connection per request; add a connection pool if many people use the site at once.
        Connection con = DriverManager.getConnection(url, required("user"), required("password"));
        con.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        return con;
    }

    /** A piece of work that uses one connection. */
    @FunctionalInterface
    public interface Work<T> {
        T run(Connection con) throws SQLException;
    }

    /** Runs read-only or single-statement work on a fresh connection. */
    public static <T> T read(Work<T> work) throws SQLException {
        try (Connection con = getConnection()) {
            return work.run(con);
        }
    }

    /** Runs work inside one transaction: commit if it finishes, roll back if anything throws. */
    public static <T> T transaction(Work<T> work) throws SQLException {
        try (Connection con = getConnection()) {
            lockWriter(con);
            con.setAutoCommit(false);
            try {
                T result = work.run(con);
                con.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        } // closing the connection releases the lock, after the commit
    }

    /**
     * Only one transaction at a time per database, so two requests can never both "check, then insert"
     * (duplicate daily quests, passing the daily XP cap). MySQL does not guarantee this by itself.
     */
    private static void lockWriter(Connection con) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT GET_LOCK(CONCAT('sg.', DATABASE()), ?)")) {
            ps.setInt(1, LOCK_WAIT_SECONDS);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getInt(1) != 1) throw new SQLException("The database is busy. Try again.");
            }
        }
    }
}
