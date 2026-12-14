package service;

import dao.CourseDAO;
import dao.EnrollmentDAO;
import dao.StudentDAO;
import util.AcademicTerm;
import util.db.DBConnection;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDate;
import java.util.List;

/**
 * Administrator student operations.  SQL is in the DAO classes; this class holds the
 * business rules and translates database errors into messages the Swing panels show.
 */
public class StudentService {

    /** One student in the department list. */
    public static class StudentRow {
        public final String regNo;
        public final String name;
        public final String programme;

        public StudentRow(String regNo, String name, String programme) {
            this.regNo = regNo;
            this.name = name;
            this.programme = programme;
        }
    }

    /** One student with every detail, for the administrator's "All Students" table. */
    public static class StudentDetail {
        public final String regNo;
        public final String name;
        public final String programme;
        public final String departments;
        public final String gender;
        public final String email;
        public final int yearOfStudy;
        public final String status;
        public final LocalDate dateOfBirth;

        public StudentDetail(String regNo, String name, String programme, String departments,
                             String gender, String email, int yearOfStudy, String status,
                             LocalDate dateOfBirth) {
            this.regNo = regNo;
            this.name = name;
            this.programme = programme;
            this.departments = departments;
            this.gender = gender;
            this.email = email;
            this.yearOfStudy = yearOfStudy;
            this.status = status;
            this.dateOfBirth = dateOfBirth;
        }
    }

    private final StudentDAO students;
    private final CourseDAO courses;
    private final EnrollmentDAO enrollments;

    public StudentService(DBConnection db) {
        this.students = new StudentDAO(db);
        this.courses = new CourseDAO(db);
        this.enrollments = new EnrollmentDAO(db);
    }

    public List<StudentRow> viewDepartmentStudents(String deptName) throws SQLException {
        return students.byDepartment(deptName);
    }

    public List<StudentDetail> viewAllStudents() throws SQLException {
        return students.all();
    }

    public List<String> listDepartments() throws SQLException {
        return courses.listDepartments();
    }

    public String describeRelatedRecords(String regNo) throws SQLException {
        return students.describeRelatedRecords(regNo);
    }

    /** The database foreign keys cascade to logins, enrollments/results, complaints and seats. */
    public void deleteStudent(String regNo) throws SQLException {
        if (students.delete(regNo) == 0) {
            throw new IllegalStateException("That student no longer exists.");
        }
    }

    /** The programmes, each shown with its department, for the Register Student drop-down. */
    public List<Choice> listProgrammeChoices() throws SQLException {
        return courses.listProgrammes();
    }

    public List<Choice> listCourseUnitsForProgramme(String programmeId) throws SQLException {
        return courses.unitsForProgramme(programmeId);
    }

    public List<Choice> listCourseUnitsForStudent(String regNo) throws SQLException {
        return courses.unitsForStudent(regNo);
    }

    public List<Choice> listCourseUnits() throws SQLException {
        return courses.allUnits();
    }

    public List<Choice> listStudents() throws SQLException {
        return students.listStudents();
    }

    public List<Choice> viewRegisteredUnits(String regNo) throws SQLException {
        return enrollments.listForStudent(regNo, AcademicTerm.YEAR, AcademicTerm.SEMESTER);
    }

    /**
     * Saves a new student and registers them for the chosen course units in one transaction.
     * programmeId is the programmes.programme_id value shown in the combo box.
     */
    public void registerStudent(String regNo, String fullName, LocalDate dateOfBirth, String gender,
                                String email, int yearOfStudy, String programmeId,
                                List<String> unitCodes)
            throws SQLException {
        if (regNo == null || regNo.trim().isEmpty()) {
            throw new IllegalArgumentException("Please enter the RegNO.");
        }
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new IllegalArgumentException("Please enter the student's full name.");
        }
        if (dateOfBirth == null) {
            throw new IllegalArgumentException("Please enter the date of birth.");
        }
        if (yearOfStudy < 1 || yearOfStudy > 8) {
            throw new IllegalArgumentException("Year of study must be between 1 and 8.");
        }
        if (programmeId == null || programmeId.trim().isEmpty()) {
            throw new IllegalArgumentException("Please choose the programme.");
        }

        int id;
        try {
            id = Integer.parseInt(programmeId);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Please choose a valid programme.");
        }
        if (!courses.programmeExists(programmeId)) {
            throw new IllegalArgumentException("The programme is not linked to a department yet.");
        }

        try {
            students.insertWithEnrollments(regNo.trim(), fullName.trim(), dateOfBirth,
                    gender, email, yearOfStudy, id, unitCodes,
                    AcademicTerm.YEAR, AcademicTerm.SEMESTER);
        } catch (SQLIntegrityConstraintViolationException e) {
            throw duplicateStudentMessage(e, regNo.trim());
        } catch (SQLException e) {
            if ("45000".equals(e.getSQLState())) {
                throw new IllegalArgumentException(e.getMessage());
            }
            throw e;
        }
    }

    private static RuntimeException duplicateStudentMessage(
            SQLIntegrityConstraintViolationException e, String regNo) {
        String detail = e.getMessage() == null ? "" : e.getMessage();
        if (detail.contains("uq_students_email")) {
            return new IllegalStateException(
                    "That email address is already used by another student.");
        }
        return new IllegalStateException("A student with RegNO " + regNo + " already exists.");
    }

    public void registerUnits(String regNo, List<String> unitCodes) throws SQLException {
        try {
            enrollments.enrollAll(regNo, unitCodes, AcademicTerm.YEAR, AcademicTerm.SEMESTER);
        } catch (SQLException e) {
            if (isDuplicateKey(e)) {
                throw new IllegalArgumentException(
                        "The student is already registered for one of these course units in this term.");
            }
            if ("45000".equals(e.getSQLState())) {
                throw new IllegalArgumentException(e.getMessage());
            }
            throw e;
        }
    }

    /**
     * True when the error (or a batch/next exception inside it) is MySQL error 1062,
     * a duplicate key.  Batch inserts wrap the real error in a BatchUpdateException,
     * so checking only the top-level exception is not enough.
     */
    private static boolean isDuplicateKey(SQLException error) {
        for (SQLException e = error; e != null; e = e.getNextException()) {
            if (e.getErrorCode() == 1062) return true;
        }
        for (Throwable t = error.getCause(); t != null; t = t.getCause()) {
            if (t instanceof SQLException se && se.getErrorCode() == 1062) return true;
        }
        return false;
    }

    public void removeRegistration(String regNo, String unitCode) throws SQLException {
        enrollments.drop(regNo, unitCode, AcademicTerm.YEAR, AcademicTerm.SEMESTER);
    }
}
