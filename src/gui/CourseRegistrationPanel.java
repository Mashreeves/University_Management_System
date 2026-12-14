package gui;

import service.Choice;
import service.StudentService;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Administrator: give an existing student more course units (or take one away). */
public class CourseRegistrationPanel extends JPanel implements Refreshable {

    private final StudentService service;
    private final JComboBox<Choice> studentCombo = new JComboBox<>();
    private final DefaultListModel<Choice> allUnits = new DefaultListModel<>();
    private final JList<Choice> allUnitsList = new JList<>(allUnits);
    private final DefaultListModel<Choice> registered = new DefaultListModel<>();
    private final JList<Choice> registeredList = new JList<>(registered);
    private final JLabel status = new JLabel(" ");
    private boolean refreshing = false;

    public CourseRegistrationPanel(StudentService service) {
        super(new BorderLayout(0, 8));
        this.service = service;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Student:"));
        top.add(studentCombo);

        JButton add = new JButton("Register selected course units  \u2192");
        Theme.kind(add, "primary");
        add.addActionListener(e -> addUnits());
        JPanel leftBottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        leftBottom.add(add);
        JPanel left = new JPanel(new BorderLayout());
        left.setBorder(BorderFactory.createTitledBorder("Course units of the student's department (Ctrl+click for several)"));
        left.add(UiUtil.scroll(allUnitsList), BorderLayout.CENTER);
        left.add(leftBottom, BorderLayout.SOUTH);

        JButton remove = new JButton("Remove selected");
        Theme.kind(remove, "danger");
        remove.addActionListener(e -> removeUnit());
        JPanel rightBottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        rightBottom.add(remove);
        JPanel right = new JPanel(new BorderLayout());
        right.setBorder(BorderFactory.createTitledBorder("Registered for this student"));
        right.add(UiUtil.scroll(registeredList), BorderLayout.CENTER);
        right.add(rightBottom, BorderLayout.SOUTH);

        JPanel center = new JPanel(new GridLayout(1, 2, 12, 0));
        center.add(left);
        center.add(right);

        add(top, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
        loadChoices();
    }

    private void loadChoices() {
        Async.run(this,
                service::listStudents,
                students -> {
                    for (Choice s : students) studentCombo.addItem(s);
                    studentCombo.addActionListener(e -> {
                        if (!refreshing) loadRegistered();
                    });
                    loadRegistered();
                    status.setText("A student can only take course units of their own department. Units from the "
                            + "student's programme and existing results count automatically; the right-hand list "
                            + "shows the extra ones.");
                });
    }

    /** Reloads the student list (for example after a student was registered or deleted). */
    @Override
    public void refresh() {
        Choice previous = student();
        refreshing = true;
        Async.run(this,
                service::listStudents,
                students -> {
                    studentCombo.removeAllItems();
                    for (Choice s : students) studentCombo.addItem(s);
                    if (previous != null) {
                        for (int i = 0; i < studentCombo.getItemCount(); i++) {
                            if (studentCombo.getItemAt(i).id.equals(previous.id)) {
                                studentCombo.setSelectedIndex(i);
                                break;
                            }
                        }
                    }
                    refreshing = false;
                    loadRegistered();
                },
                error -> {
                    refreshing = false;
                    UiUtil.showError(this, error);
                });
    }

    private Choice student() {
        return (Choice) studentCombo.getSelectedItem();
    }

    private void loadRegistered() {
        Choice s = student();
        if (s == null) {
            registered.clear();
            allUnits.clear();
            return;
        }
        Async.run(this,
                () -> List.of(service.listCourseUnitsForStudent(s.id),
                        service.viewRegisteredUnits(s.id)),
                lists -> {
                    allUnits.clear();
                    for (Choice u : lists.get(0)) allUnits.addElement(u);
                    registered.clear();
                    for (Choice u : lists.get(1)) registered.addElement(u);
                });
    }

    private void addUnits() {
        Choice s = student();
        if (s == null) return;
        List<String> codes = new ArrayList<>();
        for (Choice u : allUnitsList.getSelectedValuesList()) codes.add(u.id);
        if (codes.isEmpty()) {
            UiUtil.showWarning(this, "Select one or more course units on the left first.");
            return;
        }
        Async.run(this,
                () -> {
                    service.registerUnits(s.id, codes);
                    return null;
                },
                ignored -> loadRegistered());
    }

    private void removeUnit() {
        Choice s = student();
        Choice u = registeredList.getSelectedValue();
        if (s == null || u == null) {
            UiUtil.showWarning(this, "Select a registered course unit on the right first.");
            return;
        }
        Async.run(this,
                () -> {
                    service.removeRegistration(s.id, u.id);
                    return null;
                },
                ignored -> loadRegistered());
    }
}
