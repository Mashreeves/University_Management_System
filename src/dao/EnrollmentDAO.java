package dao;

import service.Choice;
import util.db.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** SQL for student course registrations. */
public class EnrollmentDAO {

    public static final class StudentInUnit {
        public final String regNo;
        public final String fullName;

        public StudentInUnit(String regNo, String fullName) {
            this.regNo = regNo;
            this.fullName = fullName;
        }
    }

    private final DBConnection db;

    public EnrollmentDAO(DBConnection db) {
        this.db = db;
    }

    public void enroll(String regNo, String unitCode, String year, String semester)
            throws SQLException {
        String sql = "INSERT INTO enrollments "
                + "(student_reg_no, unit_code, academic_year, semester) "
                + "VALUES (?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, regNo);
            ps.setString(2, unitCode);
            ps.setString(3, year);
            ps.setInt(4, semester(semester));
            ps.executeUpdate();
        }
    }

    /** Registers several units in one transaction (all or nothing). */
    public void enrollAll(String regNo, List<String> unitCodes, String year, String semester)
            throws SQLException {
        if (unitCodes == null || unitCodes.isEmpty()) return;
        String sql = "INSERT INTO enrollments "
                + "(student_reg_no, unit_code, academic_year, semester) "
                + "VALUES (?, ?, ?, ?)";
        try (Connection conn = db.getConnection()) {
            boolean oldAutoCommit = conn.getAutoCommit();
            try {
                conn.setAutoCommit(false);
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    for (String unitCode : unitCodes) {
                        ps.setString(1, regNo);
                        ps.setString(2, unitCode);
                        ps.setString(3, year);
                        ps.setInt(4, semester(semester));
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(oldAutoCommit);
            }
        }
    }

    /** Removes the registration; its result row is removed by the FK cascade. */
    public void drop(String regNo, String unitCode, String year, String semester)
            throws SQLException {
        String sql = "DELETE FROM enrollments "
                + "WHERE student_reg_no = ? AND unit_code = ? "
                + "AND academic_year = ? AND semester = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, regNo);
            ps.setString(2, unitCode);
            ps.setString(3, year);
            ps.setInt(4, semester(semester));
            ps.executeUpdate();
        }
    }

    public List<Choice> listForStudent(String regNo, String year, String semester)
            throws SQLException {
        String sql = "SELECT e.unit_code, CONCAT(e.unit_code, ' - ', cu.unit_name) "
                + "FROM enrollments e JOIN course_units cu ON cu.unit_code = e.unit_code "
                + "WHERE e.student_reg_no = ? AND e.academic_year = ? AND e.semester = ? "
                + "ORDER BY e.unit_code";
        List<Choice> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, regNo);
            ps.setString(2, year);
            ps.setString(3, semester);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(new Choice(rs.getString(1), rs.getString(2)));
            }
        }
        return list;
    }

    public int countForStudent(String regNo) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT COUNT(*) FROM enrollments WHERE student_reg_no = ?")) {
            ps.setString(1, regNo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Students registered for a unit in one term (the seating/eligibility list). */
    public List<StudentInUnit> studentsForUnit(String unitCode, String year, String semester)
            throws SQLException {
        String sql = "SELECT s.reg_no, s.full_name "
                + "FROM enrollments e JOIN students s ON s.reg_no = e.student_reg_no "
                + "WHERE e.unit_code = ? AND e.academic_year = ? AND e.semester = ? "
                + "ORDER BY s.reg_no";
        List<StudentInUnit> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, unitCode);
            ps.setString(2, year);
            ps.setString(3, semester);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new StudentInUnit(rs.getString(1), rs.getString(2)));
                }
            }
        }
        return list;
    }

    public Integer findEnrollmentId(String regNo, String unitCode, String year, String semester)
            throws SQLException {
        String sql = "SELECT enrollment_id FROM enrollments "
                + "WHERE student_reg_no = ? AND unit_code = ? "
                + "AND academic_year = ? AND semester = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, regNo);
            ps.setString(2, unitCode);
            ps.setString(3, year);
            ps.setInt(4, semester(semester));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : null;
            }
        }
    }

    private static int semester(String semester) {
        try {
            return Integer.parseInt(semester);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid semester: " + semester, e);
        }
    }
}
