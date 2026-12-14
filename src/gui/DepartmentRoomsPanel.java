package gui;

import service.TimetableService;
import service.TimetableService.RoomUseRow;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.sql.SQLException;
import java.util.List;

/** Head of Department: which rooms are used by the department's course units, and when. */
public class DepartmentRoomsPanel extends JPanel {

    private final TimetableService service;
    private final String deptName;
    private final DefaultTableModel model = UiUtil.readOnlyModel(
            "Room", "Capacity", "Course Code", "Course Name", "Date", "Start", "End", "Examiner");
    private final JLabel status = new JLabel(" ");

    public DepartmentRoomsPanel(TimetableService service, String deptName) {
        super(new BorderLayout(0, 8));
        this.service = service;
        this.deptName = deptName;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> load());
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(status, BorderLayout.WEST);
        bottom.add(refresh, BorderLayout.EAST);

        add(new JLabel("Room allocation for the course units of " + deptName + "."), BorderLayout.NORTH);
        add(UiUtil.scroll(UiUtil.makeTable(model)), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        load();
    }

    private void load() {
        status.setText("Loading...");
        Async.run(this,
                () -> service.viewDepartmentRoomAllocation(deptName),
                rows -> {
                    model.setRowCount(0);
                    for (RoomUseRow r : rows) {
                        model.addRow(new Object[]{r.roomName, r.capacity, r.courseCode, r.courseName,
                                UiUtil.formatDate(r.date), UiUtil.formatTime(r.start),
                                UiUtil.formatTime(r.end), r.examiner});
                    }
                    status.setText(rows.size() + " room allocation(s).");
                });
    }
}
