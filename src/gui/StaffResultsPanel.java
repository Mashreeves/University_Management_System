package gui;

import service.Choice;
import service.ResultService;
import service.ResultService.CourseResultRow;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;

/**
 * Lecturer: choose one of your course units, then enter or edit each student's
 * coursework and exam marks.  MySQL calculates the total (30% + 70%) and the grade.
 */
public class StaffResultsPanel extends JPanel {

    private final ResultService service;
    private final String staffId;
    private final JComboBox<Choice> unitCombo = new JComboBox<>();
    private final DefaultTableModel model = UiUtil.readOnlyModel(
            "RegNO", "Student Name", "Coursework", "Exam", "Total", "Grade");
    private final JTable table = UiUtil.makeTable(model);
    private final JTextField courseworkField = new JTextField(6);
    private final JTextField examField = new JTextField(6);
    private final JLabel status = new JLabel(" ");
    private final JButton save = Theme.kind(new JButton("Save marks for selected student"), "primary");

    public StaffResultsPanel(ResultService service, String staffId) {
        super(new BorderLayout(0, 8));
        this.service = service;
        this.staffId = staffId;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Course unit:"));
        top.add(unitCombo);

        save.addActionListener(e -> saveMarks());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottom.add(new JLabel("Coursework (0-100):"));
        bottom.add(courseworkField);
        bottom.add(new JLabel("Exam (0-100):"));
        bottom.add(examField);
        bottom.add(save);
        bottom.add(status);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showSelectedMarks();
        });

        add(top, BorderLayout.NORTH);
        add(UiUtil.scroll(table), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        loadUnits();
    }

    private void loadUnits() {
        status.setText("Loading your course units...");
        Async.run(this,
                () -> service.viewAssignedUnits(staffId),
                units -> {
                    for (Choice c : units) {
                        unitCombo.addItem(c);
                    }
                    if (units.isEmpty()) {
                        status.setText("You are not assigned to any course unit yet. Ask your Head of Department.");
                        return;
                    }
                    unitCombo.addActionListener(e -> loadStudents());   // added after filling
                    loadStudents();
                });
    }

    private Choice selectedUnit() {
        return (Choice) unitCombo.getSelectedItem();
    }

    private void loadStudents() {
        Choice unit = selectedUnit();
        if (unit == null) return;
        status.setText("Loading students...");
        Async.run(this,
                () -> service.viewCourseResults(unit.id),
                rows -> {
                    model.setRowCount(0);
                    for (CourseResultRow r : rows) {
                        model.addRow(new Object[]{
                                r.regNo,
                                r.studentName,
                                mark(r.coursework),
                                mark(r.exam),
                                mark(r.total),
                                r.grade == null ? "(not entered)" : r.grade});
                    }
                    status.setText(rows.size() + " student(s). Select one, enter both marks and save.");
                });
    }

    private static String mark(Double value) {
        if (value == null) return "";
        return value == Math.rint(value) ? String.valueOf(value.intValue()) : String.valueOf(value);
    }

    private void showSelectedMarks() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        courseworkField.setText(valueAt(row, 2));
        examField.setText(valueAt(row, 3));
    }

    private String valueAt(int row, int column) {
        Object value = model.getValueAt(row, column);
        return value == null ? "" : value.toString();
    }

    private void saveMarks() {
        Choice unit = selectedUnit();
        int row = table.getSelectedRow();
        if (unit == null || row < 0) {
            UiUtil.showWarning(this, "Please select a student in the table first.");
            return;
        }
        double coursework;
        double exam;
        try {
            coursework = Double.parseDouble(courseworkField.getText().trim());
            exam = Double.parseDouble(examField.getText().trim());
        } catch (NumberFormatException e) {
            UiUtil.showWarning(this, "Enter both marks as numbers between 0 and 100.");
            return;
        }
        String regNo = valueAt(row, 0);
        save.setEnabled(false);
        status.setText("Saving...");
        Async.run(this,
                () -> {
                    service.saveMarks(staffId, regNo, unit.id, coursework, exam);
                    return null;
                },
                ignored -> {
                    save.setEnabled(true);
                    loadStudents();
                    status.setText("Saved.");
                },
                error -> {
                    save.setEnabled(true);
                    status.setText("Not saved.");
                    UiUtil.showError(this, error);
                });
    }
}
