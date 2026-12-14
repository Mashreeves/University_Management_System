package gui;

import service.SeatAllocationService.SeatRow;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.sql.SQLException;
import java.util.List;

/** A table of seats (used on the student dashboard: "My Seat"). */
public class SeatRowsPanel extends JPanel implements Refreshable {

    public interface Loader {
        List<SeatRow> load() throws SQLException;
    }

    private final Loader loader;
    private final DefaultTableModel model = UiUtil.readOnlyModel(
            "Course Code", "Course Name", "Date", "Start", "Room", "Seat");
    private final JLabel status = new JLabel(" ");

    public SeatRowsPanel(Loader loader, String note) {
        super(new BorderLayout(0, 8));
        this.loader = loader;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> refresh());
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(status, BorderLayout.WEST);
        bottom.add(refresh, BorderLayout.EAST);

        add(new JLabel(note), BorderLayout.NORTH);
        add(UiUtil.scroll(UiUtil.makeTable(model)), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        refresh();
    }

    @Override
    public void refresh() {
        status.setText("Loading...");
        Async.run(this,
                loader::load,
                rows -> {
                    model.setRowCount(0);
                    for (SeatRow r : rows) {
                        model.addRow(new Object[]{r.courseCode, r.courseName, UiUtil.formatDate(r.date),
                                UiUtil.formatTime(r.start), r.roomName, r.seatNumber});
                    }
                    status.setText(rows.isEmpty()
                            ? "No seat has been assigned to you yet." : rows.size() + " seat(s).");
                });
    }
}
