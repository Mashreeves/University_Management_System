package dao;

import service.TimetableService.RoomUseRow;
import service.TimetableService.TimetableRow;
import util.db.DBConnection;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.util.ArrayList;
import java.util.List;

/** SQL for the exam timetable and room allocations. */
public class TimetableDAO {

    private static final String BASE =
            "SELECT ra.unit_code AS code, cu.unit_name AS unitName, rm.room_name AS roomName, "
                    + "COALESCE(st.full_name, '(no examiner)') AS examiner, "
                    + "ra.exam_date AS examDate, ra.start_time AS startTime, ra.end_time AS endTime "
                    + "FROM room_allocations ra "
                    + "JOIN rooms rm ON rm.room_id = ra.room_id "
                    + "JOIN course_units cu ON cu.unit_code = ra.unit_code "
                    + "LEFT JOIN staff st ON st.staff_id = ra.examiner_staff_id ";

    private final DBConnection db;

    public TimetableDAO(DBConnection db) {
        this.db = db;
    }

    public List<TimetableRow> forStudent(String regNo, String year, String semester)
            throws SQLException {
        String sql = BASE
                + "WHERE EXISTS (SELECT 1 FROM enrollments e "
                + "              WHERE e.student_reg_no = ? AND e.unit_code = ra.unit_code "
                + "                AND e.academic_year = ? AND e.semester = ?) "
                + "ORDER BY ra.exam_date, ra.start_time";
        List<TimetableRow> rows = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, regNo);
            ps.setString(2, year);
            ps.setString(3, semester);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(map(rs));
            }
        }
        return rows;
    }

    public List<TimetableRow> all() throws SQLException {
        return query(BASE + "ORDER BY ra.exam_date, ra.start_time");
    }

    public List<TimetableRow> forDepartment(String deptName) throws SQLException {
        String sql = BASE
                + "JOIN departments d ON d.department_id = cu.department_id "
                + "WHERE d.department_name = ? ORDER BY ra.exam_date, ra.start_time";
        return query(sql, deptName);
    }

    public List<RoomUseRow> roomUseForDepartment(String deptName) throws SQLException {
        String sql = "SELECT rm.room_name, rm.capacity, ra.unit_code, cu.unit_name, "
                + "ra.exam_date, ra.start_time, ra.end_time, "
                + "COALESCE(st.full_name, '(no examiner)') AS examiner "
                + "FROM room_allocations ra "
                + "JOIN rooms rm ON rm.room_id = ra.room_id "
                + "JOIN course_units cu ON cu.unit_code = ra.unit_code "
                + "JOIN departments d ON d.department_id = cu.department_id "
                + "LEFT JOIN staff st ON st.staff_id = ra.examiner_staff_id "
                + "WHERE d.department_name = ? ORDER BY ra.exam_date, ra.start_time";
        List<RoomUseRow> rows = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, deptName);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date date = rs.getDate("exam_date");
                    Time start = rs.getTime("start_time");
                    Time end = rs.getTime("end_time");
                    rows.add(new RoomUseRow(rs.getString(1), rs.getInt(2), rs.getString(3),
                            rs.getString(4), date == null ? null : date.toLocalDate(),
                            start == null ? null : start.toLocalTime(),
                            end == null ? null : end.toLocalTime(), rs.getString(8)));
                }
            }
        }
        return rows;
    }

    private List<TimetableRow> query(String sql, String... params) throws SQLException {
        List<TimetableRow> rows = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setString(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(map(rs));
            }
        }
        return rows;
    }

    private TimetableRow map(ResultSet rs) throws SQLException {
        Date date = rs.getDate("examDate");
        Time start = rs.getTime("startTime");
        Time end = rs.getTime("endTime");
        return new TimetableRow(rs.getString("code"), rs.getString("unitName"),
                rs.getString("roomName"), rs.getString("examiner"),
                date == null ? null : date.toLocalDate(),
                start == null ? null : start.toLocalTime(),
                end == null ? null : end.toLocalTime());
    }
}
