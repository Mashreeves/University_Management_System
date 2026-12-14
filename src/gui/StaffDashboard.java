package gui;

import entity.UserAccount;
import util.db.DBConnection;
import service.ResultService;
import service.TimetableService;

import javax.swing.JTabbedPane;
import java.awt.BorderLayout;

/**
 * Staff module (per the assignment brief): view and edit the results of the papers they teach,
 * and view the exam/test timetable of the faculty.
 */
public class StaffDashboard extends BaseDashboard {

    public StaffDashboard(DBConnection db, UserAccount user) {
        super(db, user, "Staff Dashboard");
        TimetableService timetableService = new TimetableService(db);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Results", new StaffResultsPanel(new ResultService(db), user.getStaffId()));
        tabs.addTab("Exam Timetable", new TimetablePanel(timetableService::viewStaffTimetable,
                "Exam and test timetable of the whole faculty."));
        add(tabs, BorderLayout.CENTER);
    }
}
