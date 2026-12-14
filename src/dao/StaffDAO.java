package dao;

import service.Choice;
import util.db.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** SQL for staff records. */
public class StaffDAO {

    private final DBConnection db;

    public StaffDAO(DBConnection db) {
        this.db = db;
    }

    public String departmentName(String staffId) throws SQLException {
        String sql = "SELECT d.department_name FROM staff st "
                + "JOIN departments d ON d.department_id = st.department_id "
                + "WHERE st.staff_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, staffId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    public List<Choice> byDepartment(String deptName) throws SQLException {
        String sql = "SELECT st.staff_id, st.full_name FROM staff st "
                + "LEFT JOIN departments d ON d.department_id = st.department_id "
                + "WHERE (? IS NULL OR d.department_name = ?) ORDER BY st.full_name";
        List<Choice> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, deptName);
            ps.setString(2, deptName);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(new Choice(rs.getString(1), rs.getString(2)));
            }
        }
        return list;
    }
}
