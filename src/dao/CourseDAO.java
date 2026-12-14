package dao;

import service.Choice;
import util.db.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** SQL for departments, programmes and course units. */
public class CourseDAO {

    private final DBConnection db;

    public CourseDAO(DBConnection db) {
        this.db = db;
    }

    public List<String> listDepartments() throws SQLException {
        List<String> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT department_name FROM departments ORDER BY department_name");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(rs.getString(1));
        }
        return list;
    }

    /** id = programme_id, label = name (department). */
    public List<Choice> listProgrammes() throws SQLException {
        String sql = "SELECT p.programme_id, CONCAT(p.programme_name, '   (', d.department_name, ')') "
                + "FROM programmes p JOIN departments d ON d.department_id = p.department_id "
                + "ORDER BY d.department_name, p.programme_name";
        List<Choice> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Choice(String.valueOf(rs.getInt(1)), rs.getString(2)));
            }
        }
        return list;
    }

    public boolean programmeExists(String programmeId) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT 1 FROM programmes WHERE programme_id = ?")) {
            ps.setInt(1, Integer.parseInt(programmeId));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Course units owned by the department that offers the programme. */
    public List<Choice> unitsForProgramme(String programmeId) throws SQLException {
        String sql = "SELECT cu.unit_code, CONCAT(cu.unit_code, ' - ', cu.unit_name) "
                + "FROM course_units cu "
                + "JOIN programmes p ON p.department_id = cu.department_id "
                + "WHERE p.programme_id = ? ORDER BY cu.unit_code";
        return choices(sql, programmeId);
    }

    /** Course units in the student's department (the trigger enforces the same rule). */
    public List<Choice> unitsForStudent(String regNo) throws SQLException {
        String sql = "SELECT cu.unit_code, CONCAT(cu.unit_code, ' - ', cu.unit_name) "
                + "FROM students s "
                + "JOIN programmes p ON p.programme_id = s.programme_id "
                + "JOIN course_units cu ON cu.department_id = p.department_id "
                + "WHERE s.reg_no = ? ORDER BY cu.unit_code";
        return choices(sql, regNo);
    }

    public List<Choice> allUnits() throws SQLException {
        String sql = "SELECT unit_code, CONCAT(unit_code, ' - ', unit_name) "
                + "FROM course_units ORDER BY unit_code";
        List<Choice> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(new Choice(rs.getString(1), rs.getString(2)));
        }
        return list;
    }

    public List<Choice> unitsForDepartment(String deptName) throws SQLException {
        String sql = "SELECT cu.unit_code, CONCAT(cu.unit_code, ' - ', cu.unit_name) "
                + "FROM course_units cu JOIN departments d ON d.department_id = cu.department_id "
                + "WHERE (? IS NULL OR d.department_name = ?) ORDER BY cu.unit_code";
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

    private List<Choice> choices(String sql, String param) throws SQLException {
        List<Choice> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(new Choice(rs.getString(1), rs.getString(2)));
            }
        }
        return list;
    }
}
