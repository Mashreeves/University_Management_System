package gui;

import entity.Complaint;
import service.ComplaintService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Lecturer: read complaints about your course units, write a response and update the status. */
public class StaffComplaintsPanel extends JPanel {

    private final ComplaintService service;
    private final String staffId;
    private final DefaultTableModel model = UiUtil.readOnlyModel(
            "ID", "Student", "Course", "Complaint", "Response", "Status", "Date");
    private final JTable table = UiUtil.makeTable(model);
    private final JTextArea responseArea = new JTextArea(3, 40);
    private final JComboBox<String> statusCombo = new JComboBox<>(
            new String[]{Complaint.PENDING, Complaint.UNDER_REVIEW, Complaint.RESOLVED, Complaint.REJECTED});
    private final JLabel status = new JLabel(" ");
    private List<Complaint> current = new ArrayList<>();

    public StaffComplaintsPanel(ComplaintService service, String staffId) {
        super(new BorderLayout(0, 8));
        this.service = service;
        this.staffId = staffId;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        responseArea.setLineWrap(true);
        responseArea.setWrapStyleWord(true);
        JButton save = new JButton("Save response");
        save.addActionListener(e -> saveResponse());
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> load());

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Status:"));
        controls.add(statusCombo);
        controls.add(save);
        controls.add(refresh);
        controls.add(status);

        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.setBorder(BorderFactory.createTitledBorder("Response to the selected complaint"));
        bottom.add(new JScrollPane(responseArea), BorderLayout.CENTER);
        bottom.add(controls, BorderLayout.SOUTH);

        table.getColumnModel().getColumn(0).setMaxWidth(50);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showSelected();
        });

        add(new JScrollPane(table), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        load();
    }

    private void load() {
        Async.run(this,
                () -> service.viewComplaintsForStaff(staffId),
                complaints -> {
                    current = complaints;
                    model.setRowCount(0);
                    for (Complaint c : complaints) {
                        model.addRow(new Object[]{c.getComplaintId(), c.getStudentNo(), c.getCourseCode(),
                                c.getComplaintDescription(), c.getResponse() == null ? "" : c.getResponse(),
                                c.getStatus(), UiUtil.formatDate(c.getDateSubmitted())});
                    }
                    status.setText(complaints.isEmpty()
                            ? "No complaints for your course units." : complaints.size() + " complaint(s).");
                });
    }

    private void showSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= current.size()) return;
        Complaint c = current.get(row);
        responseArea.setText(c.getResponse() == null ? "" : c.getResponse());
        statusCombo.setSelectedItem(c.getStatus());
    }

    private void saveResponse() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= current.size()) {
            UiUtil.showWarning(this, "Please select a complaint first.");
            return;
        }
        int complaintId = current.get(row).getComplaintId();
        String response = responseArea.getText();
        String chosenStatus = (String) statusCombo.getSelectedItem();
        Async.run(this,
                () -> {
                    service.respondToComplaint(staffId, complaintId, response, chosenStatus);
                    return null;
                },
                ignored -> {
                    load();
                    table.setRowSelectionInterval(row, row);
                    status.setText("Saved.");
                });
    }
}
