package gui;

import entity.UserAccount;
import util.db.DBConnection;
import service.StudentService;
import service.TeachingAssignmentService;
import service.TimetableService;

import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.sql.SQLException;

/**
 * HoD module (per the assignment brief): the timetable of all course units in the department,
 * and the timetables and room allocation of the department's courses and students.
 */
public class HoDDashboard extends BaseDashboard {

    public HoDDashboard(DBConnection db, UserAccount user) {
        super(db, user, "Head of Department Dashboard");
        String deptName = findDepartment(new TeachingAssignmentService(db), user.getStaffId());
        if (deptName == null) {
            add(new JLabel("  Your staff record has no department, so no department data can be shown."),
                    BorderLayout.CENTER);
            return;
        }
        TimetableService timetableService = new TimetableService(db);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Department Timetable", new TimetablePanel(
                () -> timetableService.viewDepartmentTimetable(deptName),
                "Exam timetable of all course units in " + deptName + "."));
        tabs.addTab("Room Allocation", new DepartmentRoomsPanel(timetableService, deptName));
        tabs.addTab("Department Students", new DepartmentStudentsPanel(new StudentService(db), timetableService, deptName));
        add(tabs, BorderLayout.CENTER);
    }

    private static String findDepartment(TeachingAssignmentService service, String staffId) {
        try {
            return service.getDepartmentName(staffId);
        } catch (SQLException e) {
            return null;
        }
    }
}
