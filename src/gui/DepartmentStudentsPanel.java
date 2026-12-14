package gui;

import service.StudentService;
import service.StudentService.StudentRow;
import service.TimetableService;
import service.TimetableService.TimetableRow;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Head of Department: the students of the department. Select one to see that student's exam timetable. */
public class DepartmentStudentsPanel extends JPanel {

    private final TimetableService timetableService;
    private final DefaultTableModel studentModel = UiUtil.readOnlyModel("RegNO", "Student Name", "Programme");
    private final DefaultTableModel timetableModel = UiUtil.readOnlyModel(
            "Date", "Start", "End", "Course Code", "Course Name", "Room", "Examiner");
    private final JTable studentTable = UiUtil.makeTable(studentModel);
    private final JLabel timetableTitle = new JLabel("Select a student above to see their timetable.");
    private List<StudentRow> students = new ArrayList<>();

    public DepartmentStudentsPanel(StudentService studentService, TimetableService timetableService, String deptName) {
        super(new BorderLayout(0, 8));
        this.timetableService = timetableService;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(new JLabel("Students of " + deptName), BorderLayout.NORTH);
        top.add(UiUtil.scroll(studentTable), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.add(timetableTitle, BorderLayout.NORTH);
        bottom.add(UiUtil.scroll(UiUtil.makeTable(timetableModel)), BorderLayout.CENTER);

        add(new JSplitPane(JSplitPane.VERTICAL_SPLIT, top, bottom), BorderLayout.CENTER);

        studentTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showTimetable();
        });
        Async.run(this,
                () -> studentService.viewDepartmentStudents(deptName),
                rows -> {
                    students = rows;
                    studentModel.setRowCount(0);
                    for (StudentRow s : rows) {
                        studentModel.addRow(new Object[]{s.regNo, s.name, s.programme});
                    }
                });
    }

    private void showTimetable() {
        int row = studentTable.getSelectedRow();
        if (row < 0 || row >= students.size()) return;
        StudentRow s = students.get(row);
        Async.run(this,
                () -> timetableService.viewStudentTimetable(s.regNo),
                rows -> {
                    timetableModel.setRowCount(0);
                    for (TimetableRow r : rows) {
                        timetableModel.addRow(new Object[]{UiUtil.formatDate(r.date),
                                UiUtil.formatTime(r.start), UiUtil.formatTime(r.end), r.courseCode,
                                r.courseName == null ? "" : r.courseName, r.roomName, r.examiner});
                    }
                    timetableTitle.setText("Timetable of " + s.name + " (" + s.regNo + ")");
                });
    }
}
