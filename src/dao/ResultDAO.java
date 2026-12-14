package dao;

import service.Choice;
import service.ResultService.CourseResultRow;
import service.ResultService.DepartmentResultRow;
import service.ResultService.ResultRow;
import util.db.DBConnection;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL for marks and grades.  total_mark and grade are generated columns in MySQL,
 * so this class only writes coursework_mark and exam_mark.
 */
public class ResultDAO {

    private final DBConnection db;

    public ResultDAO(DBConnection db) {
        this.db = db;
    }

    public List<ResultRow> forStudent(String regNo) throws SQLException {
        String sql = "SELECT unit_code, unit_name, coursework_mark, exam_mark, "
                + "total_mark, grade FROM v_student_transcript "
                + "WHERE reg_no = ? "
                + "ORDER BY academic_year, semester, unit_code";
        List<ResultRow> rows = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, regNo);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new ResultRow(
                            rs.getString("unit_code"), rs.getString("unit_name"),
                            decimal(rs, "coursework_mark"), decimal(rs, "exam_mark"),
                            decimal(rs, "total_mark"), rs.getString("grade")));
                }
            }
        }
        return rows;
    }

    public List<Choice> assignedUnits(String staffId, String year, String semester)
            throws SQLException {
        String sql = "SELECT cu.unit_code, CONCAT(cu.unit_code, ' - ', cu.unit_name) "
                + "FROM teaching_assignments ta JOIN course_units cu ON cu.unit_code = ta.unit_code "
                + "WHERE ta.staff_id = ? AND ta.academic_year = ? AND ta.semester = ? "
                + "ORDER BY cu.unit_code";
        List<Choice> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, staffId);
            ps.setString(2, year);
            ps.setString(3, semester);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(new Choice(rs.getString(1), rs.getString(2)));
            }
        }
        return list;
    }

    public List<CourseResultRow> forUnit(String unitCode, String year, String semester)
            throws SQLException {
        String sql = "SELECT s.reg_no, s.full_name, r.coursework_mark, r.exam_mark, "
                + "r.total_mark, r.grade "
                + "FROM enrollments e "
                + "JOIN students s ON s.reg_no = e.student_reg_no "
                + "LEFT JOIN results r ON r.enrollment_id = e.enrollment_id "
                + "WHERE e.unit_code = ? AND e.academic_year = ? AND e.semester = ? "
                + "ORDER BY s.reg_no";
        List<CourseResultRow> rows = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, unitCode);
            ps.setString(2, year);
            ps.setString(3, semester);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new CourseResultRow(
                            rs.getString("reg_no"), rs.getString("full_name"),
                            decimal(rs, "coursework_mark"), decimal(rs, "exam_mark"),
                            decimal(rs, "total_mark"), rs.getString("grade")));
                }
            }
        }
        return rows;
    }

    /**
     * Inserts or updates one result.  The database trigger checks that the lecturer is
     * assigned to this unit in this term; this method also checks it so the UI gets a
     * friendly error.
     */
    public void saveMarks(String staffId, String regNo, String unitCode,
                          double coursework, double exam, String year, String semester)
            throws SQLException {
        String assignment = "SELECT 1 FROM teaching_assignments "
                + "WHERE staff_id = ? AND unit_code = ? AND academic_year = ? AND semester = ?";
        String findEnrollment = "SELECT enrollment_id FROM enrollments "
                + "WHERE student_reg_no = ? AND unit_code = ? "
                + "AND academic_year = ? AND semester = ?";
        String upsert = "INSERT INTO results "
                + "(enrollment_id, coursework_mark, exam_mark, entered_by_staff_id) "
                + "VALUES (?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE coursework_mark = VALUES(coursework_mark), "
                + "exam_mark = VALUES(exam_mark), entered_by_staff_id = VALUES(entered_by_staff_id)";

        try (Connection conn = db.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(assignment)) {
                ps.setString(1, staffId);
                ps.setString(2, unitCode);
                ps.setString(3, year);
                ps.setString(4, semester);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalStateException(
                                "You are not assigned to this course unit in this term.");
                    }
                }
            }

            int enrollmentId;
            try (PreparedStatement ps = conn.prepareStatement(findEnrollment)) {
                ps.setString(1, regNo);
                ps.setString(2, unitCode);
                ps.setString(3, year);
                ps.setString(4, semester);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalArgumentException(
                                "The student is not registered for this course unit in this term.");
                    }
                    enrollmentId = rs.getInt(1);
                }
            }

            // The audit triggers read this connection-scoped variable.
            try (PreparedStatement set = conn.prepareStatement(
                    "SET @current_user_id = (SELECT user_id FROM users WHERE staff_id = ? LIMIT 1)")) {
                set.setString(1, staffId);
                set.execute();
            }

            try (PreparedStatement ps = conn.prepareStatement(upsert)) {
                ps.setInt(1, enrollmentId);
                ps.setBigDecimal(2, BigDecimal.valueOf(coursework));
                ps.setBigDecimal(3, BigDecimal.valueOf(exam));
                ps.setString(4, staffId);
                ps.executeUpdate();
            }
        }
    }

    public List<DepartmentResultRow> forDepartment(String deptName, String year, String semester)
            throws SQLException {
        String sql = "SELECT v.reg_no, v.full_name, v.unit_code, cu.unit_name, "
                + "v.coursework_mark, v.exam_mark, v.total_mark, v.grade "
                + "FROM v_hod_results v "
                + "JOIN course_units cu ON cu.unit_code = v.unit_code "
                + "WHERE v.department_name = ? AND v.academic_year = ? AND v.semester = ? "
                + "ORDER BY v.unit_code, v.reg_no";
        List<DepartmentResultRow> rows = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, deptName);
            ps.setString(2, year);
            ps.setString(3, semester);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new DepartmentResultRow(
                            rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                            decimal(rs, "coursework_mark"), decimal(rs, "exam_mark"),
                            decimal(rs, "total_mark"), rs.getString("grade")));
                }
            }
        }
        return rows;
    }

    private static Double decimal(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return value == null ? null : value.doubleValue();
    }
}
