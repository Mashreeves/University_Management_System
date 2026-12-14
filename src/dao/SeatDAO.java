package dao;

import service.Choice;
import service.SeatAllocationService.SeatRow;
import util.db.DBConnection;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.util.ArrayList;
import java.util.List;

/** SQL for exam room allocations and the seats inside them. */
public class SeatDAO {

    public static final class SeatAssignment {
        public final String studentRegNo;
        public final int seatNumber;

        public SeatAssignment(String studentRegNo, int seatNumber) {
            this.studentRegNo = studentRegNo;
            this.seatNumber = seatNumber;
        }
    }

    private static final String SEAT_BASE =
            "SELECT sa.seat_allocation_id, ra.unit_code, cu.unit_name, sa.student_reg_no, "
                    + "s.full_name, rm.room_name, sa.seat_number, ra.exam_date, ra.start_time "
                    + "FROM seat_allocations sa "
                    + "JOIN room_allocations ra ON ra.allocation_id = sa.allocation_id "
                    + "JOIN students s ON s.reg_no = sa.student_reg_no "
                    + "JOIN course_units cu ON cu.unit_code = ra.unit_code "
                    + "JOIN rooms rm ON rm.room_id = ra.room_id ";

    private final DBConnection db;

    public SeatDAO(DBConnection db) {
        this.db = db;
    }

    /** id = allocation_id, label = unit / room / date. */
    public List<Choice> listExams() throws SQLException {
        String sql = "SELECT ra.allocation_id, "
                + "CONCAT(ra.unit_code, ' - ', cu.unit_name, ' / ', rm.room_name, "
                + "       '  (', DATE_FORMAT(ra.exam_date, '%d %b %Y'), ')') "
                + "FROM room_allocations ra "
                + "JOIN rooms rm ON rm.room_id = ra.room_id "
                + "JOIN course_units cu ON cu.unit_code = ra.unit_code "
                + "ORDER BY ra.exam_date, ra.start_time, ra.unit_code";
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

    public String unitCodeForAllocation(int allocationId) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT unit_code FROM room_allocations WHERE allocation_id = ?")) {
            ps.setInt(1, allocationId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    public int capacity(int allocationId) throws SQLException {
        String sql = "SELECT rm.capacity FROM room_allocations ra "
                + "JOIN rooms rm ON rm.room_id = ra.room_id WHERE ra.allocation_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, allocationId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Deletes the old seating for this allocation and inserts the new plan atomically. */
    public void replaceSeats(int allocationId, List<SeatAssignment> seats) throws SQLException {
        try (Connection conn = db.getConnection()) {
            boolean oldAutoCommit = conn.getAutoCommit();
            try {
                conn.setAutoCommit(false);
                try (PreparedStatement delete = conn.prepareStatement(
                        "DELETE FROM seat_allocations WHERE allocation_id = ?")) {
                    delete.setInt(1, allocationId);
                    delete.executeUpdate();
                }
                try (PreparedStatement insert = conn.prepareStatement(
                        "INSERT INTO seat_allocations "
                                + "(allocation_id, student_reg_no, seat_number) VALUES (?, ?, ?)")) {
                    for (SeatAssignment seat : seats) {
                        insert.setInt(1, allocationId);
                        insert.setString(2, seat.studentRegNo);
                        insert.setInt(3, seat.seatNumber);
                        insert.addBatch();
                    }
                    insert.executeBatch();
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

    public List<SeatRow> viewAllocation(int allocationId) throws SQLException {
        return read(SEAT_BASE + "WHERE ra.allocation_id = ? "
                + "ORDER BY rm.room_name, sa.seat_number", allocationId);
    }

    public List<SeatRow> forStudent(String regNo) throws SQLException {
        String sql = "SELECT v.unit_code, cu.unit_name, v.student_reg_no, s.full_name, "
                + "v.room_name, v.seat_number, v.exam_date, v.start_time "
                + "FROM v_student_exam_seat v "
                + "JOIN students s ON s.reg_no = v.student_reg_no "
                + "JOIN course_units cu ON cu.unit_code = v.unit_code "
                + "WHERE v.student_reg_no = ? "
                + "ORDER BY v.exam_date, v.start_time";
        return read(sql, regNo);
    }

    private List<SeatRow> read(String sql, Object param) throws SQLException {
        List<SeatRow> rows = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (param instanceof Integer) {
                ps.setInt(1, (Integer) param);
            } else {
                ps.setString(1, (String) param);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date date = rs.getDate("exam_date");
                    Time start = rs.getTime("start_time");
                    rows.add(new SeatRow(
                            rs.getString("unit_code"), rs.getString("unit_name"),
                            rs.getString("student_reg_no"), rs.getString("full_name"),
                            rs.getString("room_name"), rs.getString("seat_number"),
                            date == null ? null : date.toLocalDate(),
                            start == null ? null : start.toLocalTime()));
                }
            }
        }
        return rows;
    }
}
