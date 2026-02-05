package net.ioze.toolkit.util;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Utility for password hashing and verification.
 * Uses Spring Security's BCrypt implementation.
 */
public class CryptoUtils {

    /**
     * Private constructor to prevent instantiation.
     */
    private CryptoUtils() {}

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    /**
     * Hashes a password using BCrypt.
     *
     * @param password The plain text password.
     * @return The BCrypt hash.
     */
    public static String hashPassword(String password) {
        return ENCODER.encode(password);
    }

    /**
     * Verifies a password against a BCrypt hash.
     *
     * @param password The plain text password.
     * @param hash     The stored BCrypt hash.
     * @return True if the password matches, false otherwise.
     */
    public static boolean verifyPassword(String password, String hash) {
        return ENCODER.matches(password, hash);
    }
}
