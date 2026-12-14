package gui;

import entity.UserAccount;
import service.AuthenticationService;
import util.db.DBConnection;

import javax.swing.JFrame;
import javax.swing.JOptionPane;

/** The window that holds the login screen. After a successful login the right dashboard opens. */
public class LoginForm extends JFrame {

    private final DBConnection db;
    private final AuthenticationService authService;
    private final LoginPanel panel;

    public LoginForm(DBConnection db) {
        super("ResultsHub - Login");
        this.db = db;
        this.authService = new AuthenticationService(db);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        panel = new LoginPanel(authService, this::openDashboard);
        setContentPane(panel);
        getRootPane().setDefaultButton(panel.getLoginButton());   // pressing Enter also logs in
        setResizable(false);
    }

    /** Shows the window in the middle of the screen. */
    public void displayLoginForm() {
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
        panel.focusUsername();
    }

    /** Opens the dashboard that matches the user's role, then closes this window. */
    public void openDashboard(UserAccount user) {
        BaseDashboard dashboard;
        switch (authService.checkUserRole(user)) {
            case "Student": dashboard = new StudentDashboard(db, user); break;
            case "Staff":   dashboard = new StaffDashboard(db, user);   break;
            case "HoD":     dashboard = new HoDDashboard(db, user);     break;
            case "Admin":   dashboard = new AdminDashboard(db, user);   break;
            default:
                JOptionPane.showMessageDialog(this, "Unknown role: " + user.getRole());
                return;
        }
        dispose();
        dashboard.displayDashboard();
    }
}
