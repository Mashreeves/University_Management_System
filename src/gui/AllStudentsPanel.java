package gui;

import service.StudentService;
import service.StudentService.StudentDetail;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Administrator: every student of every department (each student belongs to ONE department). Search, filter by department,
 * click a column title to sort, and delete the selected student.
 */
public class AllStudentsPanel extends JPanel implements Refreshable {

    private static final String ALL_DEPARTMENTS = "All departments";

    private final StudentService service;
    private final DefaultTableModel model = UiUtil.readOnlyModel(
            "RegNO", "Student Name", "Programme", "Department", "Gender", "Email",
            "Year", "Status", "Date of Birth");
    private final JTable table = UiUtil.makeTable(model);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private final JTextField searchField = new JTextField(18);
    private final JComboBox<String> departmentCombo = new JComboBox<>();
    private final JLabel count = new JLabel(" ");

    public AllStudentsPanel(StudentService service) {
        super(new BorderLayout(0, 10));
        this.service = service;
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        table.setRowSorter(sorter);
        int[] widths = {120, 170, 230, 210, 80, 210, 60, 90, 110};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        JButton refreshButton = new JButton("Refresh");
        refreshButton.addActionListener(e -> refresh());
        JButton deleteButton = Theme.kind(new JButton("Delete selected student"), "danger");
        deleteButton.addActionListener(e -> deleteSelected());

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        toolbar.setOpaque(false);
        toolbar.add(new JLabel("Search:"));
        toolbar.add(searchField);
        toolbar.add(new JLabel("Department:"));
        toolbar.add(departmentCombo);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        buttons.add(refreshButton);
        buttons.add(deleteButton);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(toolbar, BorderLayout.WEST);
        top.add(buttons, BorderLayout.EAST);

        count.setForeground(Theme.MUTED);
        add(top, BorderLayout.NORTH);
        add(UiUtil.scroll(table), BorderLayout.CENTER);
        add(count, BorderLayout.SOUTH);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
        loadDepartments();
        refresh();
    }

    private void loadDepartments() {
        Async.run(this,
                service::listDepartments,
                departments -> {
                    departmentCombo.addItem(ALL_DEPARTMENTS);
                    for (String d : departments) {
                        departmentCombo.addItem(d);
                    }
                    departmentCombo.addActionListener(e -> applyFilter());
                });
    }

    @Override
    public void refresh() {
        Async.run(this,
                service::viewAllStudents,
                rows -> {
                    model.setRowCount(0);
                    for (StudentDetail s : rows) {
                        model.addRow(new Object[]{s.regNo, s.name, s.programme, s.departments, s.gender,
                                s.email, s.yearOfStudy, s.status, UiUtil.formatDate(s.dateOfBirth)});
                    }
                    applyFilter();
                });
    }

    private void applyFilter() {
        List<RowFilter<DefaultTableModel, Integer>> filters = new ArrayList<>();
        String text = searchField.getText().trim();
        if (!text.isEmpty()) {
            filters.add(RowFilter.regexFilter("(?i)" + Pattern.quote(text), 0, 1, 2));
        }
        String department = (String) departmentCombo.getSelectedItem();
        if (department != null && !ALL_DEPARTMENTS.equals(department)) {
            filters.add(RowFilter.regexFilter("^" + Pattern.quote(department) + "$", 3));
        }
        sorter.setRowFilter(filters.isEmpty() ? null : RowFilter.andFilter(filters));
        count.setText(table.getRowCount() + " of " + model.getRowCount() + " students shown");
    }

    private void deleteSelected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            UiUtil.showWarning(this, "Select a student in the table first.");
            return;
        }
        int row = table.convertRowIndexToModel(viewRow);
        String regNo = model.getValueAt(row, 0).toString();
        String name = model.getValueAt(row, 1).toString();

        Async.run(this,
                () -> service.describeRelatedRecords(regNo),
                related -> {
                    String message = "Delete " + name + " (" + regNo + ")?\n\n"
                            + (related.isEmpty() ? "" : "This will also permanently delete: " + related + ".\n\n")
                            + "This cannot be undone.";
                    Object[] options = {"Delete", "Cancel"};
                    int choice = JOptionPane.showOptionDialog(this, message, "Delete student",
                            JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]);
                    if (choice != 0) {
                        return;
                    }
                    Async.run(this,
                            () -> {
                                service.deleteStudent(regNo);
                                return null;
                            },
                            ignored -> {
                                refresh();
                                JOptionPane.showMessageDialog(this, name + " has been deleted.");
                            },
                            error -> {
                                UiUtil.showError(this, error);
                                refresh();
                            });
                });
    }
}
