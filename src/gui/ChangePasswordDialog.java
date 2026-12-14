package gui;

import entity.UserAccount;
import service.AuthenticationException;
import service.AuthenticationService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.Arrays;

/** A pop-up window where a user types the old password and a new one. */
public class ChangePasswordDialog extends JDialog {

    private final AuthenticationService authService;
    private final UserAccount user;
    private final JPasswordField oldField = new JPasswordField(20);
    private final JPasswordField newField = new JPasswordField(20);
    private final JPasswordField confirmField = new JPasswordField(20);
    private final JButton saveButton = new JButton("Save");
    private boolean changed = false;

    /**
     * Shows the dialog and waits until it is closed.
     *
     * @param forced true on first login (the user must set a new password)
     * @return true if the password was changed
     */
    public static boolean show(Component parent, AuthenticationService authService,
                               UserAccount user, boolean forced) {
        Window owner = (parent instanceof Window) ? (Window) parent
                : (parent == null ? null : SwingUtilities.getWindowAncestor(parent));
        ChangePasswordDialog dialog = new ChangePasswordDialog(owner, authService, user, forced);
        dialog.setVisible(true);          // blocks here until the dialog closes
        return dialog.changed;
    }

    private ChangePasswordDialog(Window owner, AuthenticationService authService,
                                 UserAccount user, boolean forced) {
        super(owner, forced ? "Set a New Password" : "Change Password",
                ModalityType.APPLICATION_MODAL);
        this.authService = authService;
        this.user = user;

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        form.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));
        form.add(new JLabel(forced ? "Temporary password:" : "Current password:"));
        form.add(oldField);
        form.add(new JLabel("New password (8+ characters):"));
        form.add(newField);
        form.add(new JLabel("Confirm new password:"));
        form.add(confirmField);

        JButton cancelButton = new JButton("Cancel");
        saveButton.addActionListener(e -> save());
        cancelButton.addActionListener(e -> dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(cancelButton);
        buttons.add(saveButton);

        add(form, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(saveButton);
        pack();
        setLocationRelativeTo(owner);
    }

    private void save() {
        char[] oldPw = oldField.getPassword();
        char[] newPw = newField.getPassword();
        char[] confirmPw = confirmField.getPassword();
        if (!Arrays.equals(newPw, confirmPw)) {
            Arrays.fill(oldPw, '\0');
            Arrays.fill(newPw, '\0');
            Arrays.fill(confirmPw, '\0');
            JOptionPane.showMessageDialog(this, "The two new passwords do not match.",
                    "Check your entries", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Arrays.fill(confirmPw, '\0');
        saveButton.setEnabled(false);

        Async.run(this,
                () -> {
                    authService.changePassword(user.getUserId(), oldPw, newPw);
                    return null;
                },
                ignored -> {
                    Arrays.fill(oldPw, '\0');
                    Arrays.fill(newPw, '\0');
                    saveButton.setEnabled(true);
                    user.setMustChangePassword(false);
                    changed = true;
                    JOptionPane.showMessageDialog(this, "Password changed successfully.");
                    dispose();
                },
                error -> {
                    Arrays.fill(oldPw, '\0');
                    Arrays.fill(newPw, '\0');
                    saveButton.setEnabled(true);
                    if (error instanceof AuthenticationException) {
                        JOptionPane.showMessageDialog(this, error.getMessage(),
                                "Could not change password", JOptionPane.WARNING_MESSAGE);
                    } else {
                        UiUtil.showError(this, error);
                    }
                });
    }
}
