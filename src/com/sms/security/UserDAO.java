package com.sms.security;

import com.sms.db.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class UserDAO {
    private static final String CREATE_STUDENTS_TABLE =
            "CREATE TABLE IF NOT EXISTS students ("
            + "id INT AUTO_INCREMENT PRIMARY KEY, "
            + "name VARCHAR(100) NOT NULL, "
            + "age INT NOT NULL, "
            + "email VARCHAR(150) NOT NULL UNIQUE, "
            + "course VARCHAR(100) NOT NULL"
            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8";

    private static final String CREATE_USERS_TABLE =
            "CREATE TABLE IF NOT EXISTS users ("
            + "id INT AUTO_INCREMENT PRIMARY KEY, "
            + "username VARCHAR(50) NOT NULL UNIQUE, "
            + "password_hash VARCHAR(255) NOT NULL, "
            + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8";

    private static final String COUNT_USERS = "SELECT COUNT(*) FROM users";
    private static final String EXISTS_USER = "SELECT 1 FROM users WHERE username = ?";
    private static final String INSERT_USER = "INSERT INTO users (username, password_hash) VALUES (?, ?)";
    private static final String FIND_USER = "SELECT password_hash FROM users WHERE username = ?";

    public void ensureTablesAndSeed() throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement()) {
            st.executeUpdate(CREATE_STUDENTS_TABLE);
            st.executeUpdate(CREATE_USERS_TABLE);
        }

        String envAdminUser = System.getenv("ADMIN_USERNAME");
        String envAdminPass = System.getenv("ADMIN_PASSWORD");
        boolean isCloudEnv = System.getenv("PORT") != null && !System.getenv("PORT").trim().isEmpty();

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement countStmt = conn.prepareStatement(COUNT_USERS);
             ResultSet rs = countStmt.executeQuery()) {
            if (rs.next() && rs.getInt(1) == 0) {
                if (envAdminPass != null && !envAdminPass.trim().isEmpty()) {
                    String adminUser = (envAdminUser != null && !envAdminUser.trim().isEmpty())
                            ? envAdminUser.trim() : "admin";
                    createUser(adminUser, envAdminPass);
                    System.out.println("Initialized admin account from environment variables: " + adminUser);
                } else if (!isCloudEnv) {
                    createUser("admin", "admin123");
                    System.out.println("Seeded local default login -> username: admin | password: admin123");
                } else {
                    System.out.println("No default admin seeded in live mode. Use Create Account or ADMIN_PASSWORD env var.");
                }
            }
        }
    }

    public void createUser(String username, String password) throws SQLException {
        String cleanUser = username == null ? "" : username.trim();
        if (!cleanUser.matches("^[a-zA-Z0-9_.-]{3,30}$")) {
            throw new IllegalArgumentException(
                    "Username must be 3-30 characters (letters, numbers, _, ., or -).");
        }
        if (password == null || password.length() < 6 || password.length() > 100) {
            throw new IllegalArgumentException("Password must be between 6 and 100 characters.");
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement existsStmt = conn.prepareStatement(EXISTS_USER)) {
            existsStmt.setString(1, cleanUser);
            try (ResultSet rs = existsStmt.executeQuery()) {
                if (rs.next()) {
                    throw new IllegalArgumentException("Username is already taken.");
                }
            }
        }

        String hash = PasswordUtil.hashPassword(password);
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement insertStmt = conn.prepareStatement(INSERT_USER)) {
            insertStmt.setString(1, cleanUser);
            insertStmt.setString(2, hash);
            insertStmt.executeUpdate();
        }
    }

    public boolean authenticate(String username, String password) throws SQLException {
        if (username == null || password == null) {
            return false;
        }
        String cleanUser = username.trim();
        if (cleanUser.isEmpty() || password.isEmpty()) {
            return false;
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_USER)) {
            ps.setString(1, cleanUser);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String storedHash = rs.getString("password_hash");
                    return PasswordUtil.verifyPassword(password, storedHash);
                }
            }
        }
        return false;
    }
}
