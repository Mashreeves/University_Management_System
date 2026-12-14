package dao;

import entity.Complaint;
import util.db.DBConnection;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** SQL for student complaints and lecturer responses. */
public class ComplaintDAO {

    private final DBConnection db;

    public ComplaintDAO(DBConnection db) {
        this.db = db;
    }

    public void insert(String studentRegNo, String unitCode, String message)
            throws SQLException {
        String sql = "INSERT INTO complaints (student_reg_no, unit_code, message, status) "
                + "VALUES (?, ?, ?, 'Pending')";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, studentRegNo);
            ps.setString(2, unitCode);
            ps.setString(3, message);
            ps.executeUpdate();
        }
    }

    public String concernedLecturer(String unitCode, String year, String semester)
            throws SQLException {
        String assigned = "SELECT st.full_name FROM teaching_assignments ta "
                + "JOIN staff st ON st.staff_id = ta.staff_id "
                + "LEFT JOIN room_allocations ra ON ra.unit_code = ta.unit_code "
                + "  AND ra.examiner_staff_id = ta.staff_id "
                + "WHERE ta.unit_code = ? AND ta.academic_year = ? AND ta.semester = ? "
                + "ORDER BY (ra.examiner_staff_id IS NOT NULL) DESC, st.full_name LIMIT 1";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(assigned)) {
            ps.setString(1, unitCode);
            ps.setString(2, year);
            ps.setString(3, semester);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getString(1);
            }
        }

        String examiner = "SELECT st.full_name FROM room_allocations ra "
                + "JOIN staff st ON st.staff_id = ra.examiner_staff_id "
                + "WHERE ra.unit_code = ? ORDER BY ra.exam_date LIMIT 1";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(examiner)) {
            ps.setString(1, unitCode);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getString(1);
            }
        }
        return "(no lecturer assigned yet)";
    }

    public List<Complaint> forStudent(String studentRegNo) throws SQLException {
        String sql = "SELECT v.complaint_id, v.student_reg_no, v.unit_code, c.message, "
                + "v.response, v.status, v.submitted_at "
                + "FROM v_complaint_overview v "
                + "JOIN complaints c ON c.complaint_id = v.complaint_id "
                + "WHERE v.student_reg_no = ? "
                + "ORDER BY v.submitted_at DESC, v.complaint_id DESC";
        return read(sql, studentRegNo);
    }

    public List<Complaint> forStaff(String staffId, String year, String semester)
            throws SQLException {
        String sql = "SELECT c.complaint_id, c.student_reg_no, c.unit_code, c.message, "
                + "c.response, c.status, c.submitted_at "
                + "FROM complaints c "
                + "WHERE c.unit_code IN (SELECT ta.unit_code FROM teaching_assignments ta "
                + "  WHERE ta.staff_id = ? AND ta.academic_year = ? AND ta.semester = ?) "
                + "ORDER BY c.submitted_at DESC, c.complaint_id DESC";
        List<Complaint> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, staffId);
            ps.setString(2, year);
            ps.setString(3, semester);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        }
        return list;
    }

    public void respond(String staffId, int complaintId, String response, String status,
                        String year, String semester) throws SQLException {
        String sql = "UPDATE complaints SET response = ?, status = ?, "
                + "responded_by_staff_id = ?, responded_at = CURRENT_TIMESTAMP "
                + "WHERE complaint_id = ? AND unit_code IN "
                + "(SELECT ta.unit_code FROM teaching_assignments ta "
                + " WHERE ta.staff_id = ? AND ta.academic_year = ? AND ta.semester = ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, response == null || response.trim().isEmpty() ? null : response.trim());
            ps.setString(2, status);
            ps.setString(3, staffId);
            ps.setInt(4, complaintId);
            ps.setString(5, staffId);
            ps.setString(6, year);
            ps.setString(7, semester);
            if (ps.executeUpdate() == 0) {
                throw new IllegalStateException(
                        "You are not assigned to the course unit of this complaint.");
            }
        }
    }

    private List<Complaint> read(String sql, String param) throws SQLException {
        List<Complaint> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        }
        return list;
    }

    private Complaint map(ResultSet rs) throws SQLException {
        Date submitted = rs.getDate("submitted_at");
        return new Complaint(
                rs.getInt("complaint_id"),
                rs.getString("student_reg_no"),
                rs.getString("unit_code"),
                rs.getString("message"),
                rs.getString("response"),
                rs.getString("status"),
                submitted == null ? null : submitted.toLocalDate());
    }
}
