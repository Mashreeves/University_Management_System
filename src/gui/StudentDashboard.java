package gui;

import entity.Complaint;
import entity.UserAccount;
import service.ComplaintService;
import service.ResultService;
import service.ResultService.ResultRow;
import service.SeatAllocationService;
import service.TimetableService;
import util.db.DBConnection;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

/**
 * The student's window:
 *  - My Results: coursework, exam, total and grade
 *  - My Complaints: submit a complaint and see the status of earlier ones
 *  - Exam Timetable and My Seat: when and where to sit each exam
 *
 * Every database call runs through {@link Async} (a SwingWorker), so the window
 * does not freeze while MySQL is working.
 */
public class StudentDashboard extends BaseDashboard {

    private final ResultService resultService;
    private final ComplaintService complaintService;

    private final DefaultTableModel resultsModel = UiUtil.readOnlyModel(
            "Course Code", "Course Name", "Coursework", "Exam", "Total", "Grade");
    private final DefaultTableModel complaintsModel = UiUtil.readOnlyModel(
            "ID", "Course", "Complaint", "Response", "Status", "Date");

    private final JLabel resultsStatus = new JLabel(" ");
    private final JComboBox<String> courseCombo = new JComboBox<>();
    private final JLabel lecturerLabel = new JLabel(" ");
    private final JTextArea descriptionArea = new JTextArea(4, 40);
    private final JButton submitButton = new JButton("Submit Complaint");
    private final List<String> courseCodes = new ArrayList<>();   // same order as the combo box

    public StudentDashboard(DBConnection db, UserAccount user) {
        super(db, user, "Student Dashboard");
        this.resultService = new ResultService(db);
        this.complaintService = new ComplaintService(db);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("My Results", buildResultsTab());
        tabs.addTab("My Complaints", buildComplaintsTab());

        TimetableService timetableService = new TimetableService(db);
        SeatAllocationService seatService = new SeatAllocationService(db);
        String regNo = user.getStudentNo();
        tabs.addTab("Exam Timetable", new TimetablePanel(
                () -> timetableService.viewStudentTimetable(regNo),
                "Exams for the course units you take."));
        tabs.addTab("My Seat", new SeatRowsPanel(
                () -> seatService.viewSeatAllocation(regNo),
                "Your seat for each exam. The administrator assigns seats before the exam."));
        add(tabs, BorderLayout.CENTER);

        viewResults();
        viewComplaints();
    }

    // ---------------- My Results ----------------

    private JPanel buildResultsTab() {
        JTable table = UiUtil.makeTable(resultsModel);
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> viewResults());

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        bottom.add(resultsStatus, BorderLayout.WEST);
        bottom.add(refresh, BorderLayout.EAST);

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        panel.add(UiUtil.scroll(table), BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    /** Asks ResultService for this student's results and fills the table. */
    public void viewResults() {
        resultsStatus.setText("Loading results...");
        Async.run(this,
                () -> resultService.viewResults(user.getStudentNo()),
                rows -> {
                    resultsModel.setRowCount(0);
                    courseCombo.removeAllItems();
                    courseCodes.clear();
                    for (ResultRow row : rows) {
                        resultsModel.addRow(new Object[]{
                                row.courseCode,
                                row.courseName,
                                mark(row.coursework),
                                mark(row.exam),
                                mark(row.total),
                                row.grade == null ? "" : row.grade
                        });
                        courseCombo.addItem(row.courseCode + " - " + row.courseName);
                        courseCodes.add(row.courseCode);
                    }
                    updateConcernedLecturer();
                    resultsStatus.setText(rows.isEmpty()
                            ? "No results have been published for you yet."
                            : rows.size() + " result(s) found.");
                });
    }

    private static String mark(Double value) {
        if (value == null) return "";
        return value == Math.rint(value) ? String.valueOf(value.intValue()) : String.valueOf(value);
    }

    // ---------------- My Complaints ----------------

    private JPanel buildComplaintsTab() {
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        Theme.kind(submitButton, "primary");
        submitButton.addActionListener(e -> submitComplaint());
        courseCombo.addActionListener(e -> updateConcernedLecturer());

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createTitledBorder("New complaint"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 6, 4, 6);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0; c.gridy = 0; form.add(new JLabel("Course unit:"), c);
        c.gridx = 1; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1; form.add(courseCombo, c);
        c.gridx = 0; c.gridy = 1; c.fill = GridBagConstraints.NONE; c.weightx = 0;
        c.anchor = GridBagConstraints.WEST; form.add(new JLabel("Concerned lecturer:"), c);
        c.gridx = 1; form.add(lecturerLabel, c);
        c.gridx = 0; c.gridy = 2; c.fill = GridBagConstraints.NONE; c.weightx = 0;
        c.anchor = GridBagConstraints.NORTHWEST; form.add(new JLabel("What is wrong?"), c);
        c.gridx = 1; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1;
        form.add(UiUtil.scroll(descriptionArea), c);
        c.gridx = 1; c.gridy = 3; c.fill = GridBagConstraints.NONE; c.weightx = 0;
        c.anchor = GridBagConstraints.EAST; form.add(submitButton, c);

        JTable table = UiUtil.makeTable(complaintsModel);
        table.getColumnModel().getColumn(0).setMaxWidth(50);

        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        panel.add(form, BorderLayout.NORTH);
        panel.add(UiUtil.scroll(table), BorderLayout.CENTER);
        return panel;
    }

    /** Shows which lecturer the complaint will concern (the one who teaches the chosen course unit). */
    private void updateConcernedLecturer() {
        int index = courseCombo.getSelectedIndex();
        if (index < 0 || index >= courseCodes.size()) {
            lecturerLabel.setText(" ");
            return;
        }
        lecturerLabel.setText("Looking up...");
        Async.run(this,
                () -> complaintService.findConcernedLecturers(courseCodes.get(index)),
                lecturerLabel::setText,
                error -> lecturerLabel.setText(" "));
    }

    /** Sends the complaint to ComplaintService, then reloads the list. */
    public void submitComplaint() {
        int index = courseCombo.getSelectedIndex();
        if (index < 0) {
            JOptionPane.showMessageDialog(this,
                    "You can only complain about a course that has a published result.");
            return;
        }
        submitButton.setEnabled(false);
        Async.run(this,
                () -> {
                    complaintService.submitComplaint(user.getStudentNo(), courseCodes.get(index),
                            descriptionArea.getText());
                    return null;
                },
                ignored -> {
                    submitButton.setEnabled(true);
                    descriptionArea.setText("");
                    JOptionPane.showMessageDialog(this, "Your complaint has been submitted.");
                    viewComplaints();
                },
                error -> {
                    submitButton.setEnabled(true);
                    UiUtil.showError(this, error);
                });
    }

    /** Loads this student's complaints into the table. */
    public void viewComplaints() {
        Async.run(this,
                () -> complaintService.viewComplaints(user.getStudentNo()),
                complaints -> {
                    complaintsModel.setRowCount(0);
                    for (Complaint c : complaints) {
                        complaintsModel.addRow(new Object[]{
                                c.getComplaintId(),
                                c.getCourseCode(),
                                c.getComplaintDescription(),
                                c.getResponse() == null ? "(no response yet)" : c.getResponse(),
                                c.getStatus(),
                                UiUtil.formatDate(c.getDateSubmitted())
                        });
                    }
                });
    }
}
