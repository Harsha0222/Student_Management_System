package com.sms.security;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class SessionManager {
    public static final String COOKIE_NAME = "SMS_SESSION";
    private static final long SESSION_TIMEOUT_MS = 30L * 60L * 1000L;
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCKOUT_MS = 60L * 1000L;

    private final SecureRandom random = new SecureRandom();
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Map<String, LoginAttempt> attempts = new ConcurrentHashMap<>();

    public static class Session {
        private final String token;
        private final String username;
        private final String csrfToken;
        private volatile long lastAccessedAt;

        public Session(String token, String username, String csrfToken) {
            this.token = token;
            this.username = username;
            this.csrfToken = csrfToken;
            this.lastAccessedAt = System.currentTimeMillis();
        }

        public String getToken() {
            return token;
        }

        public String getUsername() {
            return username;
        }

        public String getCsrfToken() {
            return csrfToken;
        }

        public boolean isExpired(long now) {
            return (now - lastAccessedAt) > SESSION_TIMEOUT_MS;
        }

        public void touch(long now) {
            this.lastAccessedAt = now;
        }

        public boolean isValidCsrf(String candidate) {
            if (candidate == null) {
                return false;
            }
            return MessageDigest.isEqual(
                    csrfToken.getBytes(StandardCharsets.UTF_8),
                    candidate.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static class LoginAttempt {
        int failures;
        long lockedUntil;
    }

    public Session createSession(String username) {
        cleanupExpired();
        String token = generateToken();
        String csrf = generateToken();
        Session session = new Session(token, username, csrf);
        sessions.put(token, session);
        return session;
    }

    public Session getSession(String token) {
        if (token == null || token.trim().isEmpty()) {
            return null;
        }
        Session session = sessions.get(token);
        if (session == null) {
            return null;
        }
        long now = System.currentTimeMillis();
        if (session.isExpired(now)) {
            sessions.remove(token);
            return null;
        }
        session.touch(now);
        return session;
    }

    public void invalidate(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    public boolean isLockedOut(String key) {
        LoginAttempt attempt = attempts.get(key);
        if (attempt == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (attempt.lockedUntil > now) {
            return true;
        }
        if (attempt.lockedUntil > 0 && attempt.lockedUntil <= now) {
            attempts.remove(key);
        }
        return false;
    }

    public void recordFailure(String key) {
        long now = System.currentTimeMillis();
        LoginAttempt attempt = attempts.computeIfAbsent(key, k -> new LoginAttempt());
        synchronized (attempt) {
            if (attempt.lockedUntil > 0 && attempt.lockedUntil <= now) {
                attempt.failures = 0;
                attempt.lockedUntil = 0;
            }
            attempt.failures++;
            if (attempt.failures >= MAX_FAILED_ATTEMPTS) {
                attempt.lockedUntil = now + LOCKOUT_MS;
            }
        }
    }

    public void clearFailures(String key) {
        attempts.remove(key);
    }

    private void cleanupExpired() {
        long now = System.currentTimeMillis();
        sessions.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
