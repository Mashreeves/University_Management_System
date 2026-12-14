package service;

import dao.CourseDAO;
import dao.StaffDAO;
import dao.TeachingAssignmentDAO;
import util.AcademicTerm;
import util.db.DBConnection;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;

/**
 * Which lecturer teaches which course unit.  Used by the administrator
 * (deptName == null means all departments) and by the HoD screens.
 */
public class TeachingAssignmentService {

    public static class AssignmentRow {
        public final int assignmentId;
        public final String staffId;
        public final String staffName;
        public final String courseCode;
        public final String courseName;

        public AssignmentRow(int assignmentId, String staffId, String staffName,
                             String courseCode, String courseName) {
            this.assignmentId = assignmentId;
            this.staffId = staffId;
            this.staffName = staffName;
            this.courseCode = courseCode;
            this.courseName = courseName;
        }
    }

    private final TeachingAssignmentDAO assignments;
    private final StaffDAO staff;
    private final CourseDAO courses;

    public TeachingAssignmentService(DBConnection db) {
        this.assignments = new TeachingAssignmentDAO(db);
        this.staff = new StaffDAO(db);
        this.courses = new CourseDAO(db);
    }

    public String getDepartmentName(String staffId) throws SQLException {
        return staff.departmentName(staffId);
    }

    public List<AssignmentRow> viewAssignments(String deptName) throws SQLException {
        return assignments.list(deptName, AcademicTerm.YEAR, AcademicTerm.SEMESTER);
    }

    public List<Choice> listDepartmentStaff(String deptName) throws SQLException {
        return staff.byDepartment(deptName);
    }

    public List<Choice> listDepartmentUnits(String deptName) throws SQLException {
        return courses.unitsForDepartment(deptName);
    }

    public void assignLecturer(String deptName, String staffId, String courseCode)
            throws SQLException {
        try {
            assignments.assign(deptName, staffId, courseCode,
                    AcademicTerm.YEAR, AcademicTerm.SEMESTER);
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new IllegalStateException("This lecturer is already assigned to that course unit.");
        }
    }

    public void removeAssignment(String deptName, int assignmentId) throws SQLException {
        assignments.remove(deptName, assignmentId);
    }
}
