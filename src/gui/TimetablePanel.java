package gui;

import service.TimetableService.TimetableRow;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.sql.SQLException;
import java.util.List;

/** A table showing an exam timetable. Which exams it shows depends on the loader it is given. */
public class TimetablePanel extends JPanel {

    /** Anything that can fetch timetable rows (a StudentTimetable, StaffTimetable ...). */
    public interface Loader {
        List<TimetableRow> load() throws SQLException;
    }

    private final Loader loader;
    private final DefaultTableModel model = UiUtil.readOnlyModel(
            "Date", "Start", "End", "Course Code", "Course Name", "Room", "Examiner");
    private final JLabel status = new JLabel(" ");

    public TimetablePanel(Loader loader, String note) {
        super(new BorderLayout(0, 8));
        this.loader = loader;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> refresh());
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(status, BorderLayout.WEST);
        bottom.add(refresh, BorderLayout.EAST);

        add(new JLabel(note), BorderLayout.NORTH);
        add(new JScrollPane(UiUtil.makeTable(model)), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        refresh();
    }

    public void refresh() {
        status.setText("Loading...");
        Async.run(this,
                loader::load,
                rows -> {
                    model.setRowCount(0);
                    for (TimetableRow r : rows) {
                        model.addRow(new Object[]{
                                UiUtil.formatDate(r.date), UiUtil.formatTime(r.start), UiUtil.formatTime(r.end),
                                r.courseCode, r.courseName == null ? "" : r.courseName, r.roomName, r.examiner});
                    }
                    status.setText(rows.isEmpty() ? "No exams are scheduled yet." : rows.size() + " exam(s).");
                });
    }
}

