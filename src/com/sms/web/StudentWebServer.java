package com.sms.web;

import com.sms.db.DatabaseConnection;
import com.sms.model.Student;
import com.sms.security.SessionManager;
import com.sms.security.SessionManager.Session;
import com.sms.security.UserDAO;
import com.sms.service.StudentService;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

public class StudentWebServer {
    private static final int DEFAULT_PORT = 8080;
    private static final int MAX_BODY_BYTES = 64 * 1024;
    private static final File WEB_ROOT = new File("web").getAbsoluteFile();

    private final StudentService studentService = new StudentService();
    private final UserDAO userDAO = new UserDAO();
    private final SessionManager sessionManager = new SessionManager();
    private final String bindHost;
    private final int port;

    public StudentWebServer() {
        this("127.0.0.1", DEFAULT_PORT);
    }

    public StudentWebServer(String bindHost, int port) {
        this.bindHost = bindHost;
        this.port = port;
    }

    public static void main(String[] args) throws Exception {
        String envPort = System.getenv("PORT");
        String host = "127.0.0.1";
        int port = DEFAULT_PORT;

        if (envPort != null && !envPort.trim().isEmpty()) {
            host = "0.0.0.0";
            port = Integer.parseInt(envPort.trim());
        } else if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }

        new StudentWebServer(host, port).start();
    }

    public void start() throws Exception {
        try (Connection conn = DatabaseConnection.getConnection()) {
            if (conn == null || conn.isClosed()) {
                throw new SQLException("Unable to open MySQL connection.");
            }
        }
        userDAO.ensureTablesAndSeed();

        HttpServer server = HttpServer.create(new InetSocketAddress(bindHost, port), 0);
        server.setExecutor(Executors.newFixedThreadPool(8));

        server.createContext("/health", this::handleHealth);
        server.createContext("/api/register", this::handleRegister);
        server.createContext("/api/login", this::handleLogin);
        server.createContext("/api/logout", this::handleLogout);
        server.createContext("/api/me", this::handleMe);
        server.createContext("/api/students", this::handleStudents);
        server.createContext("/", this::handlePagesAndAssets);

        server.start();
        System.out.println("====================================================");
        System.out.println(" Student Management System Web Server is running");
        System.out.println(" Listening on http://" + bindHost + ":" + port + "/login.html");
        System.out.println("====================================================");
    }

    private void handleHealth(HttpExchange ex) throws IOException {
        sendJson(ex, 200, "{\"status\":\"ok\"}");
    }

    private void handlePagesAndAssets(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }

        String path = ex.getRequestURI().getPath();
        Session session = getAuthenticatedSession(ex);

        if ("/".equals(path)) {
            redirect(ex, session != null ? "/index.html" : "/login.html");
            return;
        }
        if (("/login.html".equals(path) || "/register.html".equals(path)) && session != null) {
            redirect(ex, "/index.html");
            return;
        }
        if ("/index.html".equals(path) && session == null) {
            redirect(ex, "/login.html");
            return;
        }

        serveStaticFile(ex, path.substring(1));
    }

    private void handleRegister(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }

        String rateKey = "reg:" + getClientIp(ex);
        if (sessionManager.isLockedOut(rateKey)) {
            sendJson(ex, 429, JsonUtil.errorJson("Too many attempts. Wait 60 seconds and try again."));
            return;
        }

        try {
            Map<String, String> body = JsonUtil.parseObject(readBody(ex));
            String username = body.get("username");
            String password = body.get("password");
            String confirmPassword = body.get("confirmPassword");

            if (password == null || !password.equals(confirmPassword)) {
                throw new IllegalArgumentException("Passwords do not match.");
            }

            userDAO.createUser(username, password);
            sessionManager.clearFailures(rateKey);
            sendJson(ex, 201, "{\"ok\":true}");
        } catch (IllegalArgumentException e) {
            sessionManager.recordFailure(rateKey);
            sendJson(ex, 400, JsonUtil.errorJson(e.getMessage()));
        } catch (SQLException e) {
            sendJson(ex, 500, JsonUtil.errorJson("Database error while creating account."));
        }
    }

    private void handleLogin(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }

        String clientIp = getClientIp(ex);
        try {
            Map<String, String> body = JsonUtil.parseObject(readBody(ex));
            String username = body.get("username");
            String password = body.get("password");
            String cleanUser = username == null ? "" : username.trim().toLowerCase();
            String rateKey = "login:" + clientIp + ":" + cleanUser;

            if (sessionManager.isLockedOut(rateKey)) {
                sendJson(ex, 429, JsonUtil.errorJson("Too many failed attempts. Wait 60 seconds and try again."));
                return;
            }

            if (!userDAO.authenticate(username, password)) {
                sessionManager.recordFailure(rateKey);
                sendJson(ex, 401, JsonUtil.errorJson("Invalid username or password."));
                return;
            }

            sessionManager.clearFailures(rateKey);
            Session session = sessionManager.createSession(username.trim());
            ex.getResponseHeaders().add("Set-Cookie", buildSessionCookie(ex, session.getToken(), -1));

            String json = "{\"ok\":true,\"username\":\"" + JsonUtil.escape(session.getUsername())
                    + "\",\"csrfToken\":\"" + JsonUtil.escape(session.getCsrfToken()) + "\"}";
            sendJson(ex, 200, json);
        } catch (IllegalArgumentException e) {
            sendJson(ex, 400, JsonUtil.errorJson(e.getMessage()));
        } catch (SQLException e) {
            sendJson(ex, 500, JsonUtil.errorJson("Database error during login."));
        }
    }

    private void handleLogout(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }

        Session session = getAuthenticatedSession(ex);
        if (session != null) {
            String csrfHeader = ex.getRequestHeaders().getFirst("X-CSRF-Token");
            if (!session.isValidCsrf(csrfHeader)) {
                sendJson(ex, 403, JsonUtil.errorJson("Invalid CSRF token."));
                return;
            }
            sessionManager.invalidate(session.getToken());
        }

        ex.getResponseHeaders().add("Set-Cookie", buildSessionCookie(ex, "", 0));
        sendJson(ex, 200, "{\"ok\":true}");
    }

    private void handleMe(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, JsonUtil.errorJson("Method not allowed."));
            return;
        }
        Session session = getAuthenticatedSession(ex);
        if (session == null) {
            sendJson(ex, 401, JsonUtil.errorJson("Not authenticated."));
            return;
        }
        String json = "{\"username\":\"" + JsonUtil.escape(session.getUsername())
                + "\",\"csrfToken\":\"" + JsonUtil.escape(session.getCsrfToken()) + "\"}";
        sendJson(ex, 200, json);
    }

    private void handleStudents(HttpExchange ex) throws IOException {
        Session session = getAuthenticatedSession(ex);
        if (session == null) {
            sendJson(ex, 401, JsonUtil.errorJson("Session expired. Please sign in again."));
            return;
        }

        String method = ex.getRequestMethod().toUpperCase();
        if (!"GET".equals(method)) {
            String csrfHeader = ex.getRequestHeaders().getFirst("X-CSRF-Token");
            if (!session.isValidCsrf(csrfHeader)) {
                sendJson(ex, 403, JsonUtil.errorJson("Invalid security token. Refresh the page."));
                return;
            }
        }

        String path = ex.getRequestURI().getPath();
        try {
            if ("GET".equals(method) && "/api/students".equals(path)) {
                String query = extractQueryParam(ex.getRequestURI().getRawQuery(), "q");
                List<Student> students = (query == null || query.trim().isEmpty())
                        ? studentService.getAllStudents()
                        : studentService.searchStudents(query);
                sendJson(ex, 200, JsonUtil.studentsToJson(students));
            } else if ("POST".equals(method) && "/api/students".equals(path)) {
                Student student = studentFromBody(readBody(ex), 0);
                if (studentService.addStudent(student)) {
                    sendJson(ex, 201, JsonUtil.studentToJson(student));
                } else {
                    sendJson(ex, 500, JsonUtil.errorJson("Failed to add student."));
                }
            } else if ("PUT".equals(method) && path.startsWith("/api/students/")) {
                int id = parseIdFromPath(path);
                Student student = studentFromBody(readBody(ex), id);
                if (studentService.updateStudent(student)) {
                    sendJson(ex, 200, JsonUtil.studentToJson(student));
                } else {
                    sendJson(ex, 404, JsonUtil.errorJson("Student not found."));
                }
            } else if ("DELETE".equals(method) && path.startsWith("/api/students/")) {
                int id = parseIdFromPath(path);
                if (studentService.deleteStudent(id)) {
                    sendJson(ex, 200, "{\"ok\":true}");
                } else {
                    sendJson(ex, 404, JsonUtil.errorJson("Student not found."));
                }
            } else {
                sendJson(ex, 404, JsonUtil.errorJson("Endpoint not found."));
            }
        } catch (IllegalArgumentException e) {
            sendJson(ex, 400, JsonUtil.errorJson(e.getMessage()));
        } catch (SQLException e) {
            String msg = e.getMessage() != null && e.getMessage().toLowerCase().contains("duplicate")
                    ? "A student with that email already exists."
                    : "Database error.";
            sendJson(ex, 400, JsonUtil.errorJson(msg));
        }
    }

    private Student studentFromBody(String body, int id) {
        Map<String, String> fields = JsonUtil.parseObject(body);
        String name = fields.get("name");
        String ageRaw = fields.get("age");
        String email = fields.get("email");
        String course = fields.get("course");

        int age;
        try {
            age = Integer.parseInt(ageRaw == null ? "" : ageRaw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Age must be a valid number.");
        }

        return id > 0
                ? new Student(id, name, age, email, course)
                : new Student(name, age, email, course);
    }

    private int parseIdFromPath(String path) {
        String idPart = path.substring("/api/students/".length());
        try {
            return Integer.parseInt(idPart);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid student ID.");
        }
    }

    private Session getAuthenticatedSession(HttpExchange ex) {
        String cookieHeader = ex.getRequestHeaders().getFirst("Cookie");
        if (cookieHeader == null) {
            return null;
        }
        String[] cookies = cookieHeader.split(";");
        for (String cookie : cookies) {
            String[] pair = cookie.trim().split("=", 2);
            if (pair.length == 2 && SessionManager.COOKIE_NAME.equals(pair[0].trim())) {
                return sessionManager.getSession(pair[1].trim());
            }
        }
        return null;
    }

    private String buildSessionCookie(HttpExchange ex, String value, int maxAgeSeconds) {
        StringBuilder sb = new StringBuilder();
        sb.append(SessionManager.COOKIE_NAME).append("=").append(value);
        sb.append("; HttpOnly; SameSite=Strict; Path=/");
        if (isHttpsRequest(ex)) {
            sb.append("; Secure");
        }
        if (maxAgeSeconds >= 0) {
            sb.append("; Max-Age=").append(maxAgeSeconds);
        }
        return sb.toString();
    }

    private boolean isHttpsRequest(HttpExchange ex) {
        String proto = ex.getRequestHeaders().getFirst("X-Forwarded-Proto");
        return "https".equalsIgnoreCase(proto);
    }

    private String getClientIp(HttpExchange ex) {
        String forwarded = ex.getRequestHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.trim().isEmpty()) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        return ex.getRemoteAddress().getAddress().getHostAddress();
    }

    private void serveStaticFile(HttpExchange ex, String relativePath) throws IOException {
        if (relativePath == null || relativePath.isEmpty() || relativePath.contains("..")) {
            sendText(ex, 404, "Not found");
            return;
        }
        File target = new File(WEB_ROOT, relativePath).getCanonicalFile();
        File root = WEB_ROOT.getCanonicalFile();
        if (!target.getPath().startsWith(root.getPath() + File.separator) || !target.isFile()) {
            sendText(ex, 404, "Not found");
            return;
        }

        byte[] bytes = Files.readAllBytes(target.toPath());
        Headers headers = ex.getResponseHeaders();
        applySecurityHeaders(ex, headers);
        headers.set("Content-Type", contentType(target.getName()));
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String contentType(String name) {
        if (name.endsWith(".html")) return "text/html; charset=UTF-8";
        if (name.endsWith(".css")) return "text/css; charset=UTF-8";
        if (name.endsWith(".js")) return "application/javascript; charset=UTF-8";
        return "application/octet-stream";
    }

    private void redirect(HttpExchange ex, String location) throws IOException {
        Headers headers = ex.getResponseHeaders();
        applySecurityHeaders(ex, headers);
        headers.set("Location", location);
        ex.sendResponseHeaders(302, -1);
        ex.close();
    }

    private void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        Headers headers = ex.getResponseHeaders();
        applySecurityHeaders(ex, headers);
        headers.set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendText(HttpExchange ex, int status, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        Headers headers = ex.getResponseHeaders();
        applySecurityHeaders(ex, headers);
        headers.set("Content-Type", "text/plain; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void applySecurityHeaders(HttpExchange ex, Headers headers) {
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("X-Frame-Options", "DENY");
        headers.set("Referrer-Policy", "no-referrer");
        headers.set("Content-Security-Policy",
                "default-src 'self'; script-src 'self'; style-src 'self'; frame-ancestors 'none'");
        headers.set("Cache-Control", "no-store, no-cache, must-revalidate");
        headers.set("Pragma", "no-cache");
        if (isHttpsRequest(ex)) {
            headers.set("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        }
    }

    private String readBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[2048];
            int total = 0;
            int n;
            while ((n = is.read(buf)) != -1) {
                total += n;
                if (total > MAX_BODY_BYTES) {
                    throw new IllegalArgumentException("Request body too large.");
                }
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private String extractQueryParam(String rawQuery, String key) throws IOException {
        if (rawQuery == null || rawQuery.isEmpty()) {
            return null;
        }
        for (String pair : rawQuery.split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length == 2 && key.equals(URLDecoder.decode(parts[0], "UTF-8"))) {
                return URLDecoder.decode(parts[1], "UTF-8");
            }
        }
        return null;
    }
}
