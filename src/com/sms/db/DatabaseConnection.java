package com.sms.db;

import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class DatabaseConnection {
    private static final String CONFIG_PATH = "db.properties";
    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/student_db?useSSL=false";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASS = "";

    private DatabaseConnection() {
    }

    public static Connection getConnection() throws SQLException {
        loadMysqlDriver();

        Properties props = new Properties();
        try (FileInputStream fis = new FileInputStream(CONFIG_PATH)) {
            props.load(fis);
        } catch (IOException e) {
            // Fall back to environment variables or defaults
        }

        String url = resolveDbUrl(props);
        String user = firstNonEmpty(
                System.getenv("DB_USER"),
                System.getenv("DB_USERNAME"),
                props.getProperty("db.username"),
                DEFAULT_USER).trim();
        String pass = firstNonNull(
                System.getenv("DB_PASSWORD"),
                props.getProperty("db.password"),
                DEFAULT_PASS);

        return DriverManager.getConnection(url, user, pass);
    }

    private static String resolveDbUrl(Properties props) {
        String envUrl = System.getenv("DB_URL");
        if (envUrl != null && !envUrl.trim().isEmpty()) {
            return envUrl.trim();
        }

        String host = System.getenv("DB_HOST");
        if (host != null && !host.trim().isEmpty()) {
            String port = firstNonEmpty(System.getenv("DB_PORT"), "4000");
            String dbName = firstNonEmpty(System.getenv("DB_NAME"), "student_db");
            return "jdbc:mysql://" + host.trim() + ":" + port.trim() + "/" + dbName.trim()
                    + "?useSSL=true&requireSSL=true";
        }

        return props.getProperty("db.url", DEFAULT_URL).trim();
    }

    private static String firstNonEmpty(String... candidates) {
        for (String val : candidates) {
            if (val != null && !val.trim().isEmpty()) {
                return val;
            }
        }
        return "";
    }

    private static String firstNonNull(String... candidates) {
        for (String val : candidates) {
            if (val != null) {
                return val;
            }
        }
        return "";
    }

    private static void loadMysqlDriver() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            try {
                // Support older MySQL Connector/J 5.1 driver
                Class.forName("com.mysql.jdbc.Driver");
            } catch (ClassNotFoundException ex) {
                throw new SQLException("MySQL JDBC driver not found in classpath.", ex);
            }
        }
    }
}
