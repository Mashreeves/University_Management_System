import service.PasswordUtil;
import util.db.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * Finds out WHY a login is refused. Edit the two lines below, then run:
 * right-click -> Run 'LoginDiagnostic.main()'. It prints a short report.
 * It never prints a full password hash.
 */
public class LoginDiagnostic {

    // ===== EDIT THESE TWO LINES =====
    static final String USERNAME = "INP15/0020/22";
    static final String PASSWORD = "inp15/0020/22";
    // ================================

    public static void main(String[] args) {
        // 1. Is the new PasswordUtil (BCrypt + legacy support) the one that is running?
        boolean newCode = PasswordUtil.verify("admin".toCharArray(),
                "8c6976e5b5410415bde908bd4dee15dfb167a9c873fc4bb8a81f6f2ab448a918");
        System.out.println("1. Updated PasswordUtil in use? "
                + (newCode ? "YES" : "NO - an old class is still being compiled/run"));

        DBConnection db = new DBConnection();
        try (Connection conn = db.getConnection()) {
            System.out.println("2. Connected to database: " + conn.getCatalog());

            String sql = "SELECT user_id, username, password_hash, role_code, "
                    + "must_change_password, is_active FROM users WHERE username = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, USERNAME.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        System.out.println("3. Username '" + USERNAME + "' NOT FOUND in users.");
                        System.out.println("   Usernames that do exist:");
                        try (ResultSet all = conn.createStatement().executeQuery(
                                "SELECT username FROM users ORDER BY user_id")) {
                            while (all.next()) System.out.println("     - " + all.getString(1));
                        }
                        return;
                    }
                    String hash = rs.getString("password_hash");
                    String kind = hash == null ? "empty"
                            : hash.trim().startsWith("$2") ? "BCrypt (app format)"
                            : hash.trim().startsWith("pbkdf2$") ? "PBKDF2 (old app format)"
                            : hash.trim().matches("[0-9a-fA-F]{64}") ? "SHA-256 hex (legacy seed)"
                            : "UNKNOWN format";
                    System.out.println("3. Username found. role=" + rs.getString("role_code")
                            + ", active=" + rs.getBoolean("is_active")
                            + ", mustChangePassword=" + rs.getBoolean("must_change_password"));
                    System.out.println("4. Stored hash: format=" + kind
                            + ", length=" + (hash == null ? 0 : hash.length())
                            + ", starts with " + (hash == null ? "-"
                            : hash.substring(0, Math.min(7, hash.length()))));
                    boolean ok = PasswordUtil.verify(PASSWORD.toCharArray(), hash);
                    System.out.println("5. Password matches? " + (ok ? "YES" : "NO"));
                    if (!ok) {
                        boolean lower = PasswordUtil.verify(
                                USERNAME.trim().toLowerCase().toCharArray(), hash);
                        System.out.println("   Does the lowercase username work as the password? "
                                + (lower ? "YES" : "NO"));
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("Problem: " + e.getMessage());
        }
    }
}
