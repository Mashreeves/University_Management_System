package gui;

import entity.UserAccount;
import util.db.DBConnection;
import service.SeatAllocationService;
import service.StudentService;
import service.TeachingAssignmentService;
import service.TimetableService;

import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.awt.Component;

/** Dashboard for administrators (role: Admin) - the person who enters the data. */
public class AdminDashboard extends BaseDashboard {

    public AdminDashboard(DBConnection db, UserAccount user) {
        super(db, user, "Admin Dashboard");
        TimetableService timetableService = new TimetableService(db);
        StudentService studentService = new StudentService(db);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("All Students", new AllStudentsPanel(studentService));
        tabs.addTab("Register Student", new RegisterStudentPanel(db));
        tabs.addTab("Course Registration", new CourseRegistrationPanel(studentService));
        tabs.addTab("Seat Allocation", new SeatAllocationPanel(new SeatAllocationService(db)));
        tabs.addTab("Exam Timetable", new TimetablePanel(timetableService::viewStaffTimetable,
                "All exams and their rooms."));
        tabs.addTab("Lecturer Assignments", new TeachingAssignmentsPanel(new TeachingAssignmentService(db), null));

        // when a tab is opened, reload its data (so a new or deleted student shows up everywhere)
        tabs.addChangeListener(e -> {
            Component selected = tabs.getSelectedComponent();
            if (selected instanceof Refreshable) {
                ((Refreshable) selected).refresh();
            }
        });
        add(tabs, BorderLayout.CENTER);
    }
}
