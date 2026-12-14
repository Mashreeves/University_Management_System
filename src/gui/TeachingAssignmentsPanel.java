package gui;

import service.Choice;
import service.TeachingAssignmentService;
import service.TeachingAssignmentService.AssignmentRow;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Administrator: decide which lecturer teaches which course unit (deptName null = all departments). */
public class TeachingAssignmentsPanel extends JPanel {

    private final TeachingAssignmentService service;
    private final String deptName;
    private final DefaultTableModel model = UiUtil.readOnlyModel("Lecturer", "Course Code", "Course Name");
    private final JTable table = UiUtil.makeTable(model);
    private final JComboBox<Choice> staffCombo = new JComboBox<>();
    private final JComboBox<Choice> unitCombo = new JComboBox<>();
    private final JLabel status = new JLabel(" ");
    private List<AssignmentRow> current = new ArrayList<>();

    public TeachingAssignmentsPanel(TeachingAssignmentService service, String deptName) {
        super(new BorderLayout(0, 8));
        this.service = service;
        this.deptName = deptName;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JButton assign = new JButton("Assign");
        Theme.kind(assign, "primary");
        assign.addActionListener(e -> assign());
        JButton remove = new JButton("Remove selected");
        Theme.kind(remove, "danger");
        remove.addActionListener(e -> remove());

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Lecturer:"));
        controls.add(staffCombo);
        controls.add(new JLabel("Course unit:"));
        controls.add(unitCombo);
        controls.add(assign);
        controls.add(remove);

        JPanel south = new JPanel(new BorderLayout());
        south.add(controls, BorderLayout.NORTH);
        south.add(status, BorderLayout.SOUTH);

        add(new JLabel(deptName == null ? "All departments - decide which lecturer teaches which course unit"
                : "Department: " + deptName), BorderLayout.NORTH);
        add(UiUtil.scroll(table), BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
        loadChoices();
        load();
    }

    private void loadChoices() {
        Async.run(this,
                () -> List.of(service.listDepartmentStaff(deptName),
                        service.listDepartmentUnits(deptName)),
                lists -> {
                    for (Choice c : lists.get(0)) staffCombo.addItem(c);
                    for (Choice c : lists.get(1)) unitCombo.addItem(c);
                });
    }

    private void load() {
        Async.run(this,
                () -> service.viewAssignments(deptName),
                rows -> {
                    current = rows;
                    model.setRowCount(0);
                    for (AssignmentRow r : rows) {
                        model.addRow(new Object[]{r.staffName, r.courseCode, r.courseName});
                    }
                    status.setText(rows.size() + " assignment(s).");
                });
    }

    private void assign() {
        Choice staff = (Choice) staffCombo.getSelectedItem();
        Choice unit = (Choice) unitCombo.getSelectedItem();
        if (staff == null || unit == null) {
            UiUtil.showWarning(this, "Choose a lecturer and a course unit.");
            return;
        }
        Async.run(this,
                () -> {
                    service.assignLecturer(deptName, staff.id, unit.id);
                    return null;
                },
                ignored -> load());
    }

    private void remove() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= current.size()) {
            UiUtil.showWarning(this, "Select an assignment in the table first.");
            return;
        }
        int assignmentId = current.get(row).assignmentId;
        Async.run(this,
                () -> {
                    service.removeAssignment(deptName, assignmentId);
                    return null;
                },
                ignored -> load());
    }
}
