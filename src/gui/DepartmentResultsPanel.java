package gui;

import service.ResultService;
import service.ResultService.DepartmentResultRow;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;

/** Head of Department: results of the department's course units (read-only). */
public class DepartmentResultsPanel extends JPanel {

    private final ResultService service;
    private final String deptName;
    private final DefaultTableModel model = UiUtil.readOnlyModel(
            "RegNO", "Student Name", "Course Code", "Course Name",
            "Coursework", "Exam", "Total", "Grade");
    private final JLabel status = new JLabel(" ");

    public DepartmentResultsPanel(ResultService service, String deptName) {
        super(new BorderLayout(0, 8));
        this.service = service;
        this.deptName = deptName;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> load());
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(status, BorderLayout.WEST);
        bottom.add(refresh, BorderLayout.EAST);

        add(new JLabel("Department: " + deptName + "  (read-only - Heads of Department cannot edit results)"),
                BorderLayout.NORTH);
        add(new JScrollPane(UiUtil.makeTable(model)), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        load();
    }

    private void load() {
        status.setText("Loading...");
        Async.run(this,
                () -> service.viewDepartmentResults(deptName),
                rows -> {
                    model.setRowCount(0);
                    for (DepartmentResultRow r : rows) {
                        model.addRow(new Object[]{
                                r.regNo,
                                r.studentName == null ? "" : r.studentName,
                                r.courseCode,
                                r.courseName,
                                mark(r.coursework),
                                mark(r.exam),
                                mark(r.total),
                                r.grade == null ? "" : r.grade
                        });
                    }
                    status.setText(rows.size() + " result(s).");
                });
    }

    private static String mark(Double value) {
        if (value == null) return "";
        return value == Math.rint(value) ? String.valueOf(value.intValue()) : String.valueOf(value);
    }
}
