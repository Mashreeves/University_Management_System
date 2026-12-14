package dao;

import service.Choice;
import service.StudentService.StudentDetail;
import service.StudentService.StudentRow;
import util.db.DBConnection;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** SQL for the students table and its related-record summary. */
public class StudentDAO {

    private final DBConnection db;

    public StudentDAO(DBConnection db) {
        this.db = db;
    }

    public List<StudentRow> byDepartment(String deptName) throws SQLException {
        String sql = "SELECT s.reg_no, s.full_name, p.programme_name "
                + "FROM students s "
                + "JOIN programmes p ON p.programme_id = s.programme_id "
                + "JOIN departments d ON d.department_id = p.department_id "
                + "WHERE d.department_name = ? ORDER BY s.reg_no";
        List<StudentRow> rows = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, deptName);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new StudentRow(rs.getString(1), rs.getString(2), rs.getString(3)));
                }
            }
        }
        return rows;
    }

    public List<StudentDetail> all() throws SQLException {
        String sql = "SELECT s.reg_no, s.full_name, p.programme_name AS programme, "
                + "d.department_name AS department, s.gender, s.email, s.year_of_study, "
                + "s.status, s.date_of_birth "
                + "FROM students s "
                + "LEFT JOIN programmes p ON p.programme_id = s.programme_id "
                + "LEFT JOIN departments d ON d.department_id = p.department_id "
                + "ORDER BY s.reg_no";
        List<StudentDetail> rows = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Date dob = rs.getDate("date_of_birth");
                String department = rs.getString("department");
                rows.add(new StudentDetail(
                        rs.getString("reg_no"),
                        rs.getString("full_name"),
                        rs.getString("programme"),
                        department == null ? "(no department)" : department,
                        rs.getString("gender"),
                        rs.getString("email") == null ? "" : rs.getString("email"),
                        rs.getInt("year_of_study"),
                        rs.getString("status"),
                        dob == null ? null : dob.toLocalDate()));
            }
        }
        return rows;
    }

    public List<Choice> listStudents() throws SQLException {
        List<Choice> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT reg_no, CONCAT(reg_no, ' - ', full_name) FROM students ORDER BY reg_no");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(new Choice(rs.getString(1), rs.getString(2)));
        }
        return list;
    }

    /** Counts the rows that the FK cascades will remove with this student. */
    public String describeRelatedRecords(String regNo) throws SQLException {
        String sql = "SELECT "
                + "(SELECT COUNT(*) FROM users WHERE student_reg_no = ?) AS accounts, "
                + "(SELECT COUNT(*) FROM complaints WHERE student_reg_no = ?) AS complaints, "
                + "(SELECT COUNT(*) FROM results r JOIN enrollments e "
                + "   ON e.enrollment_id = r.enrollment_id WHERE e.student_reg_no = ?) AS results, "
                + "(SELECT COUNT(*) FROM seat_allocations WHERE student_reg_no = ?) AS seats, "
                + "(SELECT COUNT(*) FROM enrollments WHERE student_reg_no = ?) AS registrations";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 1; i <= 5; i++) ps.setString(i, regNo);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                List<String> parts = new ArrayList<>();
                addPart(parts, rs.getInt("accounts"), "login account", "login accounts");
                addPart(parts, rs.getInt("results"), "result", "results");
                addPart(parts, rs.getInt("complaints"), "complaint", "complaints");
                addPart(parts, rs.getInt("seats"), "exam seat", "exam seats");
                addPart(parts, rs.getInt("registrations"), "course registration", "course registrations");
                return String.join(", ", parts);
            }
        }
    }

    private static void addPart(List<String> parts, int count, String one, String many) {
        if (count > 0) parts.add(count + " " + (count == 1 ? one : many));
    }

    /**
     * Inserts the student and their first course registrations in ONE transaction.
     * The enrollment trigger still checks the department rule.
     */
    public void insertWithEnrollments(String regNo, String fullName, LocalDate dateOfBirth,
                                      String gender, String email, int yearOfStudy, int programmeId,
                                      List<String> unitCodes, String year, String semester)
            throws SQLException {
        String studentSql = "INSERT INTO students "
                + "(reg_no, full_name, date_of_birth, gender, email, programme_id, year_of_study) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        String enrollmentSql = "INSERT INTO enrollments "
                + "(student_reg_no, unit_code, academic_year, semester) "
                + "VALUES (?, ?, ?, ?)";

        try (Connection conn = db.getConnection()) {
            boolean oldAutoCommit = conn.getAutoCommit();
            try {
                conn.setAutoCommit(false);
                try (PreparedStatement ps = conn.prepareStatement(studentSql)) {
                    ps.setString(1, regNo);
                    ps.setString(2, fullName);
                    ps.setDate(3, Date.valueOf(dateOfBirth));
                    ps.setString(4, gender);
                    if (email == null || email.trim().isEmpty()) {
                        ps.setNull(5, Types.VARCHAR);
                    } else {
                        ps.setString(5, email.trim());
                    }
                    ps.setInt(6, programmeId);
                    ps.setInt(7, yearOfStudy);
                    ps.executeUpdate();
                }
                if (unitCodes != null && !unitCodes.isEmpty()) {
                    try (PreparedStatement ps = conn.prepareStatement(enrollmentSql)) {
                        for (String unitCode : unitCodes) {
                            ps.setString(1, regNo);
                            ps.setString(2, unitCode);
                            ps.setString(3, year);
                            ps.setInt(4, Integer.parseInt(semester));
                            ps.addBatch();
                        }
                        ps.executeBatch();
                    }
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

    /** The FK cascades delete logins, enrollments (with results), complaints and seats. */
    public int delete(String regNo) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "DELETE FROM students WHERE reg_no = ?")) {
            ps.setString(1, regNo);
            return ps.executeUpdate();
        }
    }
}
