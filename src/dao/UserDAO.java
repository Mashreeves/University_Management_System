package dao;

import entity.UserAccount;
import util.db.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** SQL for the users table. No Swing code lives here. */
public class UserDAO {

    private static final String COLUMNS =
            "user_id, username, password_hash, role_code, student_reg_no, staff_id, "
                    + "must_change_password, is_active";

    private final DBConnection db;

    public UserDAO(DBConnection db) {
        this.db = db;
    }

    public UserAccount findByUsername(String username) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM users WHERE username = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public String findPasswordHash(int userId) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT password_hash FROM users WHERE user_id = ?")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    public void updatePassword(int userId, String bcryptHash) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE users SET password_hash = ?, must_change_password = 0 WHERE user_id = ?")) {
            ps.setString(1, bcryptHash);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    /**
     * Replaces a legacy PBKDF2/SHA-256 hash with BCrypt after a successful login.
     * It deliberately does NOT clear must_change_password: the user still has to
     * choose a new password when the seed account asks for it.
     */
    public void updateHash(int userId, String bcryptHash) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE users SET password_hash = ? WHERE user_id = ?")) {
            ps.setString(1, bcryptHash);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }

    public void create(String username, String bcryptHash, String role,
                       String studentRegNo, String staffId) throws SQLException {
        String sql = "INSERT INTO users "
                + "(username, password_hash, role_code, student_reg_no, staff_id, "
                + " must_change_password, is_active) VALUES (?, ?, ?, ?, ?, 1, 1)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, bcryptHash);
            ps.setString(3, role);
            ps.setString(4, studentRegNo);
            ps.setString(5, staffId);
            ps.executeUpdate();
        }
    }

    public void touchLastLogin(int userId) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE users SET last_login = CURRENT_TIMESTAMP WHERE user_id = ?")) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        }
    }

    /** Display name for the dashboard header, or null when the account has no person link. */
    public String findStudentName(String regNo) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT full_name FROM students WHERE reg_no = ?")) {
            ps.setString(1, regNo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    public String findStaffName(String staffId) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT full_name FROM staff WHERE staff_id = ?")) {
            ps.setString(1, staffId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    private UserAccount map(ResultSet rs) throws SQLException {
        return new UserAccount(
                rs.getInt("user_id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("role_code"),
                rs.getString("student_reg_no"),
                rs.getString("staff_id"),
                rs.getBoolean("must_change_password"),
                rs.getBoolean("is_active"));
    }
}
