import dao.ResultDAO;
import dao.StudentDAO;
import entity.UserAccount;
import service.AuthenticationException;
import service.AuthenticationService;
import service.Choice;
import service.ResultService;
import util.db.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * End-to-end connection test.
 *
 * <p>Run this class's main method from the IDE.  It proves that:</p>
 * <ol>
 *   <li>Connector/J is on the classpath and MySQL answers {@code SELECT 1};</li>
 *   <li>the app is connected to {@code university_db} and sees 15 tables;</li>
 *   <li>a DAO can save a student, read it back and delete it;</li>
 *   <li>the seeded admin account can log in with BCrypt;</li>
 *   <li>students and results can be read through the DAOs.</li>
 * </ol>
 *
 * <p>The student round-trip uses a temporary row and deletes it again, so the
 * seeded data is not changed.  Exit code 0 = PASS, exit code 1 = FAIL.</p>
 */
public class ConnectionTest {

    private static final String ADMIN_USER = "admin";
    private static final String ADMIN_PASSWORD = "ChangeMe@123";
    private static final String SAMPLE_STUDENT = "INP15/0020/22";

    public static void main(String[] args) {
        DBConnection db;
        try {
            db = new DBConnection();
            System.out.println("Configuration: " + db.describe());
        } catch (IllegalStateException e) {
            System.err.println("FAIL: " + e.getMessage());
            System.exit(1);
            return;
        }

        boolean ok = false;
        try (Connection conn = db.getConnection()) {
            System.out.println("1. Connected to MySQL.");

            try (PreparedStatement ps = conn.prepareStatement("SELECT 1");
                 ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getInt(1) != 1) {
                    throw new SQLException("SELECT 1 did not return 1.");
                }
                System.out.println("2. SELECT 1 returned 1.");
            }

            String database = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT DATABASE()");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) database = rs.getString(1);
            }
            System.out.println("3. Database name: " + database);

            int tableCount = 0;
            String countSql = "SELECT COUNT(*) FROM information_schema.tables "
                    + "WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'";
            try (PreparedStatement ps = conn.prepareStatement(countSql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) tableCount = rs.getInt(1);
            }
            System.out.println("4. Table count: " + tableCount);

            if (!"university_db".equals(database)) {
                throw new SQLException("Expected database university_db but found " + database
                        + ". Check db.url in db.properties.");
            }
            if (tableCount != 15) {
                throw new SQLException("Expected 15 tables but found " + tableCount
                        + ". Run university_db.sql first.");
            }

            ok = true;
        } catch (SQLException e) {
            System.err.println("FAIL: database error " + e.getErrorCode()
                    + " (" + e.getSQLState() + "): " + e.getMessage());
        } catch (RuntimeException e) {
            System.err.println("FAIL: " + e.getMessage());
        }

        if (ok) {
            ok = roundTrip(db);
        }
        if (ok) {
            ok = loginAndRead(db);
        }

        if (ok) {
            System.out.println("\nConnectionTest PASSED.");
            System.exit(0);
        } else {
            System.err.println("\nConnectionTest FAILED. See the message above and README.md.");
            System.exit(1);
        }
    }

    /** Saves a temporary student with a DAO, reads it back, then deletes it. */
    private static boolean roundTrip(DBConnection db) {
        StudentDAO students = new StudentDAO(db);
        dao.CourseDAO courses = new dao.CourseDAO(db);
        String testRegNo = "TST" + (System.currentTimeMillis() % 10_000_000_000L);
        try {
            List<Choice> programmes = courses.listProgrammes();
            if (programmes.isEmpty()) {
                throw new SQLException("No programmes are seeded, so the round-trip cannot run.");
            }
            int programmeId = Integer.parseInt(programmes.get(0).id);

            System.out.println("5. Saving temporary student " + testRegNo + "...");
            students.insertWithEnrollments(testRegNo, "Connection Test Student",
                    LocalDate.of(2000, 1, 1), "Female", null,
                    1, programmeId, List.of(), "2026/2027", "1");

            boolean found = students.all().stream()
                    .anyMatch(s -> testRegNo.equals(s.regNo));
            if (!found) {
                throw new SQLException("The student was saved but could not be read back.");
            }
            System.out.println("   Read back: " + testRegNo + " (found in students table)");
            return true;
        } catch (SQLException e) {
            System.err.println("FAIL: student round-trip " + e.getErrorCode()
                    + " (" + e.getSQLState() + "): " + e.getMessage());
            return false;
        } catch (RuntimeException e) {
            System.err.println("FAIL: student round-trip: " + e.getMessage());
            return false;
        } finally {
            try {
                students.delete(testRegNo);
                System.out.println("   Temporary student deleted.");
            } catch (SQLException e) {
                System.err.println("WARN: could not delete " + testRegNo + ": " + e.getMessage());
            }
        }
    }

    /** Logs in as the seeded administrator and reads students and results. */
    private static boolean loginAndRead(DBConnection db) {
        try {
            AuthenticationService auth = new AuthenticationService(db);
            UserAccount admin = auth.login(ADMIN_USER, ADMIN_PASSWORD.toCharArray());
            System.out.println("6. Login OK: " + admin.getUsername()
                    + " role=" + admin.getRole());

            List<service.StudentService.StudentDetail> students = new StudentDAO(db).all();
            if (students.isEmpty()) {
                throw new SQLException("No students could be read.");
            }
            System.out.println("7. Students read: " + students.size()
                    + " (first: " + students.get(0).regNo + ")");

            ResultService results = new ResultService(db);
            List<ResultService.ResultRow> marks = results.viewResults(SAMPLE_STUDENT);
            if (marks.isEmpty()) {
                throw new SQLException("No results could be read for " + SAMPLE_STUDENT + ".");
            }
            System.out.println("8. Results read for " + SAMPLE_STUDENT + ": " + marks.size()
                    + " (first: " + marks.get(0).courseCode + " grade=" + marks.get(0).grade + ")");
            return true;
        } catch (AuthenticationException e) {
            System.err.println("FAIL: login refused: " + e.getMessage());
            return false;
        } catch (SQLException e) {
            System.err.println("FAIL: login/read " + e.getErrorCode()
                    + " (" + e.getSQLState() + "): " + e.getMessage());
            return false;
        } catch (RuntimeException e) {
            System.err.println("FAIL: login/read: " + e.getMessage());
            return false;
        }
    }
}
