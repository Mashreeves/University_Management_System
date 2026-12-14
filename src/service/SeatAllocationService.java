package service;

import dao.EnrollmentDAO;
import dao.SeatDAO;
import util.AcademicTerm;
import util.db.DBConnection;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Gives every student of one exam allocation a seat in that room.
 * SQL lives in {@link SeatDAO}; the seating plan is pure Java and easy to test.
 */
public class SeatAllocationService {

    public static class SeatRow {
        public final String courseCode;
        public final String courseName;
        public final String studentNo;
        public final String studentName;
        public final String roomName;
        public final String seatNumber;
        public final LocalDate date;
        public final LocalTime start;

        public SeatRow(String courseCode, String courseName, String studentNo, String studentName,
                       String roomName, String seatNumber, LocalDate date, LocalTime start) {
            this.courseCode = courseCode;
            this.courseName = courseName;
            this.studentNo = studentNo;
            this.studentName = studentName;
            this.roomName = roomName;
            this.seatNumber = seatNumber;
            this.date = date;
            this.start = start;
        }
    }

    /** A room used by an exam, with its number of seats. */
    public static class RoomSlot {
        public final String roomId;
        public final int capacity;

        public RoomSlot(String roomId, int capacity) {
            this.roomId = roomId;
            this.capacity = capacity;
        }
    }

    /** One planned seat: this student sits in this room at this seat. */
    public static class Assignment {
        public final String studentNo;
        public final String roomId;
        public final int seatNumber;

        public Assignment(String studentNo, String roomId, int seatNumber) {
            this.studentNo = studentNo;
            this.roomId = roomId;
            this.seatNumber = seatNumber;
        }
    }

    /** Fills the first room completely, then the next, in the order of the student list. */
    public static List<Assignment> planSeats(List<RoomSlot> rooms, List<String> students) {
        int totalSeats = 0;
        for (RoomSlot room : rooms) totalSeats += room.capacity;
        if (students.size() > totalSeats) {
            throw new IllegalStateException("Not enough seats: " + students.size()
                    + " students but only " + totalSeats + " seats in the allocated room(s).");
        }
        List<Assignment> plan = new ArrayList<>();
        int next = 0;
        for (RoomSlot room : rooms) {
            for (int seat = 0; seat < room.capacity && next < students.size(); seat++) {
                plan.add(new Assignment(students.get(next++), room.roomId, seat + 1));
            }
        }
        return plan;
    }

    private final SeatDAO seats;
    private final EnrollmentDAO enrollments;

    public SeatAllocationService(DBConnection db) {
        this.seats = new SeatDAO(db);
        this.enrollments = new EnrollmentDAO(db);
    }

    /** Exams that have a room allocation. The Choice id is the allocation_id. */
    public List<Choice> listExams() throws SQLException {
        return seats.listExams();
    }

    public int checkRoomCapacity(String allocationId) throws SQLException {
        return seats.capacity(parseId(allocationId));
    }

    public int countStudents(String allocationId) throws SQLException {
        int id = parseId(allocationId);
        String unitCode = seats.unitCodeForAllocation(id);
        if (unitCode == null) return 0;
        return enrollments.studentsForUnit(unitCode, AcademicTerm.YEAR,
                AcademicTerm.SEMESTER).size();
    }

    /** Works out the seating and saves it, replacing any earlier seating of this allocation. */
    public List<SeatRow> allocateSeats(String allocationId) throws SQLException {
        int id = parseId(allocationId);
        int capacity = seats.capacity(id);
        if (capacity <= 0) {
            throw new IllegalStateException("No room has been allocated to this exam yet.");
        }
        String unitCode = seats.unitCodeForAllocation(id);
        if (unitCode == null) {
            throw new IllegalStateException("That exam allocation no longer exists.");
        }
        List<String> studentNos = new ArrayList<>();
        for (EnrollmentDAO.StudentInUnit student : enrollments.studentsForUnit(
                unitCode, AcademicTerm.YEAR, AcademicTerm.SEMESTER)) {
            studentNos.add(student.regNo);
        }
        if (studentNos.isEmpty()) {
            throw new IllegalStateException("No students are registered for this course unit.");
        }

        List<Assignment> plan = planSeats(
                List.of(new RoomSlot(String.valueOf(id), capacity)), studentNos);
        List<SeatDAO.SeatAssignment> rows = new ArrayList<>();
        for (Assignment assignment : plan) {
            rows.add(new SeatDAO.SeatAssignment(assignment.studentNo, assignment.seatNumber));
        }
        seats.replaceSeats(id, rows);
        return viewAllocation(allocationId);
    }

    public List<SeatRow> viewAllocation(String allocationId) throws SQLException {
        return seats.viewAllocation(parseId(allocationId));
    }

    public List<SeatRow> viewSeatAllocation(String studentRegNo) throws SQLException {
        return seats.forStudent(studentRegNo);
    }

    private static int parseId(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid exam allocation: " + value);
        }
    }
}
