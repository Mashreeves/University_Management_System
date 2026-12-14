package service;

import dao.TimetableDAO;
import util.AcademicTerm;
import util.db.DBConnection;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Exam timetable and room allocation. SQL lives in {@link TimetableDAO}. */
public class TimetableService {

    /** One line of the timetable. */
    public static class TimetableRow {
        public final String courseCode;
        public final String courseName;
        public final String roomName;
        public final String examiner;
        public final LocalDate date;
        public final LocalTime start;
        public final LocalTime end;

        public TimetableRow(String courseCode, String courseName, String roomName, String examiner,
                            LocalDate date, LocalTime start, LocalTime end) {
            this.courseCode = courseCode;
            this.courseName = courseName;
            this.roomName = roomName;
            this.examiner = examiner;
            this.date = date;
            this.start = start;
            this.end = end;
        }
    }

    /** One line of the HoD's room-allocation view. */
    public static class RoomUseRow {
        public final String roomName;
        public final int capacity;
        public final String courseCode;
        public final String courseName;
        public final LocalDate date;
        public final LocalTime start;
        public final LocalTime end;
        public final String examiner;

        public RoomUseRow(String roomName, int capacity, String courseCode, String courseName,
                          LocalDate date, LocalTime start, LocalTime end, String examiner) {
            this.roomName = roomName;
            this.capacity = capacity;
            this.courseCode = courseCode;
            this.courseName = courseName;
            this.date = date;
            this.start = start;
            this.end = end;
            this.examiner = examiner;
        }
    }

    private final TimetableDAO timetable;

    public TimetableService(DBConnection db) {
        this.timetable = new TimetableDAO(db);
    }

    /** Exams for the units the student is registered for in the current term. */
    public List<TimetableRow> viewStudentTimetable(String regNo) throws SQLException {
        return timetable.forStudent(regNo, AcademicTerm.YEAR, AcademicTerm.SEMESTER);
    }

    public List<TimetableRow> viewStaffTimetable() throws SQLException {
        return timetable.all();
    }

    public List<TimetableRow> viewDepartmentTimetable(String deptName) throws SQLException {
        return timetable.forDepartment(deptName);
    }

    public List<RoomUseRow> viewDepartmentRoomAllocation(String deptName) throws SQLException {
        return timetable.roomUseForDepartment(deptName);
    }
}
