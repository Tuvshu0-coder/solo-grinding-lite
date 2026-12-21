// DBManager: the ONE place that knows where the database is and how to connect.
//
// Unlike Lesson 10, DAOs do not open their own connection: a DAO receives a Connection in its
// constructor. That lets one action (e.g. finishing a task: XP + quests + achievements + level)
// run several DAOs inside ONE transaction, so it is all saved or none of it is.
//
// The database is an H2 file on this computer (no database server): see dataDir().
package util;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.locks.ReentrantLock;

public final class DBManager {

    // MySQL mode keeps the MySQL SQL in the DAOs working; the identifier settings let
    // `User` and User mean the same table, and NON_KEYWORDS lets columns be called rank, value...
    private static final String OPTIONS = ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE"
            + ";NON_KEYWORDS=USER,VALUE,RANK,ROLE";

    /** One writer at a time, so two requests can never both "check, then insert" (duplicate daily quests...). */
    private static final ReentrantLock WRITER = new ReentrantLock();

    // DB_CLOSE_DELAY=-1: keep the file open while the app runs; otherwise H2 reopens it on every request (~0.3 s)
    private static volatile String url = "jdbc:h2:file:" + dataDir().resolve("solo-grinding") + ";DB_CLOSE_DELAY=-1" + OPTIONS;

    private DBManager() {}

    /** Where the app keeps its data: %APPDATA%\SoloGrinding on Windows, ~/.solo-grinding elsewhere. */
    public static Path dataDir() {
        String appData = System.getenv("APPDATA");
        return appData != null ? Path.of(appData, "SoloGrinding") : Path.of(System.getProperty("user.home"), ".solo-grinding");
    }

    /** Tests switch to a throwaway in-memory database. */
    public static void useTestDatabase() {
        url = "jdbc:h2:mem:solo_grinding_test;DB_CLOSE_DELAY=-1" + OPTIONS;
    }

    public static Connection getConnection() throws SQLException {
        Connection con = DriverManager.getConnection(url, "sa", "");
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
        WRITER.lock(); // shortcut: a lock inside this program only; fine because the app is the only user of its file
        try (Connection con = getConnection()) {
            con.setAutoCommit(false);
            try {
                T result = work.run(con);
                con.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        } finally {
            WRITER.unlock();
        }
    }
}
