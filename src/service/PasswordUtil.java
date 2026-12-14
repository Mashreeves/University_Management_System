package service;

import org.mindrot.jbcrypt.BCrypt;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Password hashing.
 *
 * <p>New passwords are stored as BCrypt hashes ({@code $2a$...}).  The verifier still
 * accepts the old PBKDF2 and SHA-256 seed formats so existing rows keep working; after
 * a successful login {@link #needsRehash(String)} tells the caller to upgrade the row.</p>
 *
 * <p>BCrypt only reads the first 72 bytes of a password.  Longer passwords are rejected
 * instead of being silently truncated.</p>
 */
public final class PasswordUtil {

    /** BCrypt cost. 12 is a reasonable 2026 default (about 250 ms per hash). */
    private static final int BCRYPT_COST = 12;
    private static final int MAX_BCRYPT_BYTES = 72;

    private static final int PBKDF2_ITERATIONS = 120_000;
    private static final int PBKDF2_KEY_BITS = 256;

    private PasswordUtil() {
    }

    /** A new BCrypt hash. Never store or log the original password. */
    public static String hash(char[] password) {
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("Password cannot be empty.");
        }
        byte[] utf8 = new String(password).getBytes(StandardCharsets.UTF_8);
        if (utf8.length > MAX_BCRYPT_BYTES) {
            throw new IllegalArgumentException("Password is too long (maximum 72 UTF-8 bytes).");
        }
        return BCrypt.hashpw(new String(password), BCrypt.gensalt(BCRYPT_COST));
    }

    /** True when the password matches a BCrypt, PBKDF2 or legacy SHA-256 hash. */
    public static boolean verify(char[] password, String stored) {
        if (password == null || stored == null) return false;
        String text = stored.trim();
        if (isBcrypt(text)) {
            try {
                return BCrypt.checkpw(new String(password), text);
            } catch (IllegalArgumentException e) {
                return false;
            }
        }
        if (text.startsWith("pbkdf2$")) {
            return verifyPbkdf2(password, text);
        }
        return verifySha256Hex(password, text);
    }

    /** True for hashes that should be replaced with BCrypt after the next successful login. */
    public static boolean needsRehash(String stored) {
        return stored == null || !isBcrypt(stored.trim());
    }

    private static boolean isBcrypt(String text) {
        return text.startsWith("$2a$") || text.startsWith("$2b$") || text.startsWith("$2y$");
    }

    private static boolean verifyPbkdf2(char[] password, String stored) {
        String[] parts = stored.split("\\$");
        if (parts.length != 4) return false;
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = pbkdf2(password, salt, iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean verifySha256Hex(char[] password, String stored) {
        if (!stored.matches("[0-9a-fA-F]{64}")) return false;
        try {
            byte[] typed = MessageDigest.getInstance("SHA-256")
                    .digest(new String(password).getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(typed, HexFormat.of().parseHex(stored));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available on this Java.", e);
        }
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, PBKDF2_KEY_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 is not available on this Java.", e);
        } finally {
            spec.clearPassword();
        }
    }
}
