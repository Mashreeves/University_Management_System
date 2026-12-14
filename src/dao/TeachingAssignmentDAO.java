package dao;

import service.TeachingAssignmentService.AssignmentRow;
import util.db.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** SQL for lecturer-to-unit assignments. */
public class TeachingAssignmentDAO {

    private final DBConnection db;

    public TeachingAssignmentDAO(DBConnection db) {
        this.db = db;
    }

    public List<AssignmentRow> list(String deptName, String year, String semester)
            throws SQLException {
        String sql = "SELECT ta.assignment_id, st.staff_id, st.full_name, ta.unit_code, cu.unit_name "
                + "FROM teaching_assignments ta "
                + "JOIN staff st ON st.staff_id = ta.staff_id "
                + "JOIN course_units cu ON cu.unit_code = ta.unit_code "
                + "JOIN departments d ON d.department_id = cu.department_id "
                + "WHERE ta.academic_year = ? AND ta.semester = ? "
                + "AND (? IS NULL OR d.department_name = ?) "
                + "ORDER BY cu.unit_code, st.full_name";
        List<AssignmentRow> rows = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, year);
            ps.setString(2, semester);
            ps.setString(3, deptName);
            ps.setString(4, deptName);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new AssignmentRow(rs.getInt(1), rs.getString(2),
                            rs.getString(3), rs.getString(4), rs.getString(5)));
                }
            }
        }
        return rows;
    }

    public void assign(String deptName, String staffId, String unitCode,
                       String year, String semester) throws SQLException {
        String sql = "INSERT INTO teaching_assignments "
                + "(staff_id, unit_code, academic_year, semester) "
                + "SELECT st.staff_id, cu.unit_code, ?, ? "
                + "FROM staff st "
                + "JOIN departments sd ON sd.department_id = st.department_id "
                + "JOIN course_units cu ON cu.unit_code = ? "
                + "JOIN departments cd ON cd.department_id = cu.department_id "
                + "WHERE st.staff_id = ? "
                + "AND (? IS NULL OR (sd.department_name = ? AND cd.department_name = ?))";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, year);
            ps.setString(2, semester);
            ps.setString(3, unitCode);
            ps.setString(4, staffId);
            ps.setString(5, deptName);
            ps.setString(6, deptName);
            ps.setString(7, deptName);
            if (ps.executeUpdate() == 0) {
                throw new IllegalArgumentException(
                        "The lecturer and the course unit must both belong to the department.");
            }
        }
    }

    public void remove(String deptName, int assignmentId) throws SQLException {
        String sql = "DELETE ta FROM teaching_assignments ta "
                + "JOIN course_units cu ON cu.unit_code = ta.unit_code "
                + "JOIN departments d ON d.department_id = cu.department_id "
                + "WHERE ta.assignment_id = ? AND (? IS NULL OR d.department_name = ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, assignmentId);
            ps.setString(2, deptName);
            ps.setString(3, deptName);
            ps.executeUpdate();
        }
    }
}
