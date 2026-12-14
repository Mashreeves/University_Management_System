import gui.LoginForm;
import gui.Theme;
import util.db.DBConnection;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/** Start the whole application from here: right-click -> Run 'Main.main()'. */
public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Theme.apply();   // colours, fonts and rounded buttons for every window
            try {
                DBConnection db = new DBConnection();
                new LoginForm(db).displayLoginForm();
            } catch (IllegalStateException e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Start-up problem",
                        JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
