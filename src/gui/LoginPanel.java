package gui;

import entity.UserAccount;
import service.AuthenticationException;
import service.AuthenticationService;

import java.util.Arrays;

/**
 * Runs the login on a background thread, then opens the password-change dialog
 * or the right dashboard on the EDT.
 */
public class LoginPanel extends javax.swing.JPanel {

    /** Called when the user has logged in successfully. */
    public interface Listener {
        void loggedIn(UserAccount user);
    }

    private final AuthenticationService authService;
    private final Listener listener;
    private final javax.swing.JTextField usernameField = new javax.swing.JTextField(20);
    private final javax.swing.JPasswordField passwordField = new javax.swing.JPasswordField(20);
    private final javax.swing.JButton loginButton =
            Theme.kind(new javax.swing.JButton("Login"), "primary");

    public LoginPanel(AuthenticationService authService, Listener listener) {
        super(new java.awt.BorderLayout());
        this.authService = authService;
        this.listener = listener;
        add(buildBrandSide(), java.awt.BorderLayout.WEST);
        add(buildFormSide(), java.awt.BorderLayout.CENTER);
        loginButton.addActionListener(e -> handleLogin());
    }

    public javax.swing.JButton getLoginButton() {
        return loginButton;
    }

    public void focusUsername() {
        usernameField.requestFocusInWindow();
    }

    private javax.swing.JPanel buildBrandSide() {
        javax.swing.JPanel brand = new javax.swing.JPanel() {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setPaint(new java.awt.GradientPaint(0, 0, Theme.PRIMARY_DARK,
                        getWidth(), getHeight(), Theme.ACCENT_DARK));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        brand.setPreferredSize(new java.awt.Dimension(320, 440));
        brand.setLayout(new java.awt.GridBagLayout());
        brand.setBorder(javax.swing.BorderFactory.createEmptyBorder(30, 32, 30, 32));

        javax.swing.JLabel name = new javax.swing.JLabel("ResultsHub");
        name.setFont(Theme.font(java.awt.Font.BOLD, 34f));
        name.setForeground(java.awt.Color.WHITE);
        javax.swing.JLabel tagline = new javax.swing.JLabel(
                "<html>Student Results<br>Management System</html>");
        tagline.setFont(Theme.font(java.awt.Font.PLAIN, 16f));
        tagline.setForeground(Theme.HEADER_SOFT);
        javax.swing.JLabel points = new javax.swing.JLabel(
                "<html>View results<br>Exam timetable and seat<br>Complaints<br>"
                        + "Lecturer and HoD tools</html>");
        points.setFont(Theme.font(java.awt.Font.PLAIN, 13f));
        points.setForeground(Theme.HEADER_FAINT);
        javax.swing.JLabel foot = new javax.swing.JLabel("Kisii University  |  COMP 305");
        foot.setFont(Theme.font(java.awt.Font.PLAIN, 12f));
        foot.setForeground(Theme.HEADER_FAINT);

        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.gridx = 0;
        c.anchor = java.awt.GridBagConstraints.WEST;
        c.gridy = 0; c.weighty = 0;
        c.insets = new java.awt.Insets(0, 0, 6, 0); brand.add(name, c);
        c.gridy = 1; c.insets = new java.awt.Insets(0, 0, 28, 0); brand.add(tagline, c);
        c.gridy = 2; c.insets = new java.awt.Insets(0, 0, 0, 0); brand.add(points, c);
        c.gridy = 3; c.weighty = 1;
        c.anchor = java.awt.GridBagConstraints.SOUTHWEST; brand.add(foot, c);
        return brand;
    }

    private javax.swing.JPanel buildFormSide() {
        javax.swing.JPanel form = new javax.swing.JPanel(new java.awt.GridBagLayout());
        form.setBackground(Theme.CARD);
        form.setBorder(javax.swing.BorderFactory.createEmptyBorder(30, 44, 30, 44));

        javax.swing.JLabel heading = new javax.swing.JLabel("Welcome back");
        heading.setFont(Theme.font(java.awt.Font.BOLD, 26f));
        heading.setForeground(Theme.TEXT);
        javax.swing.JLabel sub = new javax.swing.JLabel("Sign in to continue");
        sub.setFont(Theme.font(java.awt.Font.PLAIN, 14f));
        sub.setForeground(Theme.MUTED);

        styleField(usernameField);
        styleField(passwordField);

        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.gridx = 0;
        c.fill = java.awt.GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.anchor = java.awt.GridBagConstraints.WEST;
        c.gridy = 0; c.insets = new java.awt.Insets(0, 0, 2, 0); form.add(heading, c);
        c.gridy = 1; c.insets = new java.awt.Insets(0, 0, 26, 0); form.add(sub, c);
        c.gridy = 2; c.insets = new java.awt.Insets(0, 0, 4, 0); form.add(label("Username"), c);
        c.gridy = 3; c.insets = new java.awt.Insets(0, 0, 14, 0); form.add(usernameField, c);
        c.gridy = 4; c.insets = new java.awt.Insets(0, 0, 4, 0); form.add(label("Password"), c);
        c.gridy = 5; c.insets = new java.awt.Insets(0, 0, 24, 0); form.add(passwordField, c);
        loginButton.setFont(Theme.font(java.awt.Font.BOLD, 14f));
        c.gridy = 6; c.insets = new java.awt.Insets(0, 0, 0, 0); form.add(loginButton, c);
        return form;
    }

    private javax.swing.JLabel label(String text) {
        javax.swing.JLabel l = new javax.swing.JLabel(text);
        l.setFont(Theme.font(java.awt.Font.BOLD, 12f));
        l.setForeground(Theme.MUTED);
        return l;
    }

    private void styleField(javax.swing.JTextField field) {
        field.setFont(Theme.font(java.awt.Font.PLAIN, 14f));
        field.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(Theme.BORDER),
                javax.swing.BorderFactory.createEmptyBorder(9, 11, 9, 11)));
    }

    /** Runs when the Login button (or Enter) is pressed. */
    public void handleLogin() {
        String username = usernameField.getText().trim();
        char[] typed = passwordField.getPassword();
        if (username.isEmpty() || typed.length == 0) {
            Arrays.fill(typed, '\0');
            showErrorMessage("Please enter your username and password.");
            return;
        }

        // The background thread needs its own copy; the field is cleared immediately.
        char[] password = typed.clone();
        Arrays.fill(typed, '\0');
        passwordField.setText("");
        loginButton.setEnabled(false);

        Async.run(this,
                () -> authService.login(username, password),
                user -> {
                    Arrays.fill(password, '\0');
                    loginButton.setEnabled(true);
                    if (authService.requirePasswordChange(user)) {
                        boolean changed = ChangePasswordDialog.show(this, authService, user, true);
                        if (!changed) {
                            showErrorMessage("You must set a new password before you can continue.");
                            return;
                        }
                    }
                    listener.loggedIn(user);
                },
                error -> {
                    Arrays.fill(password, '\0');
                    loginButton.setEnabled(true);
                    if (error instanceof AuthenticationException) {
                        showErrorMessage(error.getMessage());
                    } else {
                        UiUtil.showError(this, error);
                    }
                });
    }

    public void showErrorMessage(String message) {
        javax.swing.JOptionPane.showMessageDialog(this, message, "Login",
                javax.swing.JOptionPane.WARNING_MESSAGE);
    }
}
