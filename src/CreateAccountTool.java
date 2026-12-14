import service.AuthenticationException;
import service.AuthenticationService;
import util.db.DBConnection;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.UIManager;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.util.Arrays;

/**
 * A small helper to create login accounts (with a properly HASHED password).
 * Use it to make your first Admin account and test accounts for students and staff.
 * Run: right-click -> Run 'CreateAccountTool.main()'.
 *
 * Student accounts need a studentNo that already exists in the Student table.
 * Staff / HoD accounts need a staffId that already exists in the Staff table.
 * New accounts must change their password the first time they log in.
 */
public class CreateAccountTool {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) { }

        DBConnection db;
        try {
            db = new DBConnection();
        } catch (IllegalStateException e) {
            JOptionPane.showMessageDialog(null, e.getMessage(), "Start-up problem", JOptionPane.ERROR_MESSAGE);
            return;
        }
        AuthenticationService auth = new AuthenticationService(db);

        boolean again = true;
            while (again) {
                JComboBox<String> roleBox = new JComboBox<>(new String[]{"Admin", "Student", "Staff", "HoD"});
                JTextField usernameField = new JTextField(16);
                JTextField linkField = new JTextField(16);
                JPasswordField passwordField = new JPasswordField(16);

                JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
                form.add(new JLabel("Role:"));                              form.add(roleBox);
                form.add(new JLabel("Username:"));                          form.add(usernameField);
                form.add(new JLabel("Student no. / Staff ID:"));            form.add(linkField);
                form.add(new JLabel("Temporary password (8+ chars):"));     form.add(passwordField);
                form.add(new JLabel("(leave the ID empty for Admin)"));     form.add(new JLabel(""));

                int choice = JOptionPane.showConfirmDialog(null, form, "Create account",
                        JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
                if (choice != JOptionPane.OK_OPTION) break;

                String role = (String) roleBox.getSelectedItem();
                String link = linkField.getText().trim();
                String studentNo = role.equals("Student") && !link.isEmpty() ? link : null;
                String staffId = (role.equals("Staff") || role.equals("HoD")) && !link.isEmpty() ? link : null;
                char[] password = passwordField.getPassword();

                try {
                    auth.createAccount(usernameField.getText(), password, role, studentNo, staffId);
                    again = JOptionPane.showConfirmDialog(null,
                            "Account '" + usernameField.getText().trim() + "' created.\nCreate another?",
                            "Done", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
                } catch (AuthenticationException | SQLException e) {
                    JOptionPane.showMessageDialog(null, e.getMessage(), "Could not create account",
                            JOptionPane.WARNING_MESSAGE);
                } finally {
                    Arrays.fill(password, '\0');
                }
            }
    }
}

