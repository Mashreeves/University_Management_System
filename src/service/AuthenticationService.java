package service;

import dao.UserDAO;
import entity.UserAccount;
import util.db.DBConnection;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Arrays;

/**
 * Login, password change and account creation.
 *
 * <p>All SQL lives in {@link UserDAO}.  Passwords are verified with BCrypt and are
 * upgraded automatically when an old PBKDF2/SHA-256 hash is still in the table.</p>
 */
public class AuthenticationService {

    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final String INVALID_LOGIN = "Invalid username or password.";

    private final DBConnection db;
    private final UserDAO users;

    public AuthenticationService(DBConnection db) {
        this.db = db;
        this.users = new UserDAO(db);
    }

    /** Checks the username and password. Returns the account, or throws if refused. */
    public UserAccount login(String username, char[] password)
            throws AuthenticationException, SQLException {
        UserAccount account = users.findByUsername(username);
        if (account == null || !PasswordUtil.verify(password, account.getPasswordHash())) {
            throw new AuthenticationException(INVALID_LOGIN);
        }
        if (!account.isActive()) {
            throw new AuthenticationException(
                    "This account is deactivated. Please contact the administrator.");
        }

        // Upgrade a legacy PBKDF2/SHA-256 row now that the correct password is known.
        if (PasswordUtil.needsRehash(account.getPasswordHash())) {
            String upgraded = PasswordUtil.hash(password);
            users.updateHash(account.getUserId(), upgraded);
            account.setPasswordHash(upgraded);
        }
        users.touchLastLogin(account.getUserId());
        return account;
    }

    /** True if the user must choose a new password before using the system. */
    public boolean requirePasswordChange(UserAccount account) {
        return account.isMustChangePassword();
    }

    /** Which dashboard to open: Admin, Student, Staff or HoD. */
    public String checkUserRole(UserAccount account) {
        return account.getRole();
    }

    /** Changes a password after checking the old one. */
    public void changePassword(int userId, char[] oldPassword, char[] newPassword)
            throws AuthenticationException, SQLException {
        if (newPassword.length < MIN_PASSWORD_LENGTH) {
            throw new AuthenticationException(
                    "The new password must be at least " + MIN_PASSWORD_LENGTH + " characters long.");
        }
        String currentHash = users.findPasswordHash(userId);
        if (currentHash == null || !PasswordUtil.verify(oldPassword, currentHash)) {
            throw new AuthenticationException("The current password is not correct.");
        }
        if (Arrays.equals(oldPassword, newPassword)) {
            throw new AuthenticationException("The new password must be different from the old one.");
        }
        try {
            users.updatePassword(userId, PasswordUtil.hash(newPassword));
        } catch (IllegalArgumentException e) {
            throw new AuthenticationException(e.getMessage());
        }
    }

    /**
     * Creates a login account (used by CreateAccountTool and RegisterStudentPanel).
     * Rules: Admin -> no student/staff link; Student -> student link only;
     * Staff/HoD -> staff link only.  The new account must change its password.
     */
    public void createAccount(String username, char[] password, String role,
                              String studentRegNo, String staffId)
            throws AuthenticationException, SQLException {
        if (username == null || username.trim().isEmpty()) {
            throw new AuthenticationException("Username cannot be empty.");
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            throw new AuthenticationException(
                    "The password must be at least " + MIN_PASSWORD_LENGTH + " characters long.");
        }
        UserAccount draft = new UserAccount(0, username, "", role, studentRegNo, staffId, true, true);
        if (!draft.hasValidLinks()) {
            throw new AuthenticationException(
                    "Wrong links for role " + role + ". Admin: none; Student: reg_no only; "
                            + "Staff/HoD: staff_id only.");
        }
        String hash;
        try {
            hash = PasswordUtil.hash(password);
        } catch (IllegalArgumentException e) {
            throw new AuthenticationException(e.getMessage());
        }
        try {
            users.create(username.trim(), hash, role, studentRegNo, staffId);
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new AuthenticationException(
                    "That username is already used, or the student/staff link is already attached "
                            + "to another account.");
        }
    }

    /** The name to show on the dashboard ("Administrator" if the account has no person link). */
    public String getDisplayName(UserAccount account) {
        try {
            if (account.getStudentNo() != null) {
                String name = users.findStudentName(account.getStudentNo());
                return name == null ? account.getUsername() : name;
            }
            if (account.getStaffId() != null) {
                String name = users.findStaffName(account.getStaffId());
                return name == null ? account.getUsername() : name;
            }
        } catch (SQLException e) {
            return account.getUsername();
        }
        return "Administrator";
    }
}
