package service;

import dao.ComplaintDAO;
import entity.Complaint;
import util.AcademicTerm;
import util.db.DBConnection;

import java.sql.SQLException;
import java.util.List;

/** Complaints about results. SQL lives in {@link ComplaintDAO}. */
public class ComplaintService {

    private final ComplaintDAO complaints;

    public ComplaintService(DBConnection db) {
        this.complaints = new ComplaintDAO(db);
    }

    public void submitComplaint(String studentRegNo, String unitCode, String description)
            throws SQLException {
        if (unitCode == null || unitCode.isEmpty()) {
            throw new IllegalArgumentException("Please choose a course unit.");
        }
        if (description == null || description.trim().isEmpty()) {
            throw new IllegalArgumentException("Please describe the problem.");
        }
        complaints.insert(studentRegNo, unitCode, description.trim());
    }

    public String findConcernedLecturers(String unitCode) throws SQLException {
        return complaints.concernedLecturer(unitCode,
                AcademicTerm.YEAR, AcademicTerm.SEMESTER);
    }

    public List<Complaint> viewComplaints(String studentRegNo) throws SQLException {
        return complaints.forStudent(studentRegNo);
    }

    public List<Complaint> viewComplaintsForStaff(String staffId) throws SQLException {
        return complaints.forStaff(staffId, AcademicTerm.YEAR, AcademicTerm.SEMESTER);
    }

    public void respondToComplaint(String staffId, int complaintId, String response, String status)
            throws SQLException {
        if (!Complaint.isValidStatus(status)) {
            throw new IllegalArgumentException("Invalid status: " + status);
        }
        complaints.respond(staffId, complaintId, response, status,
                AcademicTerm.YEAR, AcademicTerm.SEMESTER);
    }
}
