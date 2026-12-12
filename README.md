# Student Management System

Java + MySQL application with both a **Console interface** and a **Secure Web interface** (Create Account, Sign In, Sign Out, Add, Update, Delete, Search, Display).

## Features

- Add, update, delete, search, and display student records in MySQL via JDBC (`PreparedStatement`)
- Secure web authentication (`register.html`, `login.html`, `logout.html`) with salted `PBKDF2WithHmacSHA256` passwords, `HttpOnly; SameSite=Strict` cookies, `X-CSRF-Token` checks, and login lockout

## Run Locally

### 1. Database Setup
Run `sql/schema.sql` in MySQL and copy `db.properties.example` to `db.properties` with your MySQL credentials.

### 2. Run Console App
```powershell
java -cp "out;lib\*" com.sms.app.StudentManagementApp
```

### 3. Run Web App
```powershell
java -cp "out;lib\*" com.sms.web.StudentWebServer
```
Open `http://127.0.0.1:8080/login.html` (local default user: `admin` / `admin123`, or create a new account at `/register.html`).

## Push to GitHub & Deploy Live (TiDB Cloud + Render)

1. Push to GitHub (`.gitignore` excludes `db.properties`, `out/`, and `lib/`):
   ```powershell
   git init
   git add .
   git commit -m "Student Management System (Console + Secure Web)"
   git branch -M main
   git remote add origin https://github.com/YOUR_USERNAME/student-management-system.git
   git push -u origin main
   ```
2. Create a free MySQL-compatible cluster on [TiDB Cloud](https://tidbcloud.com/) and run `CREATE DATABASE IF NOT EXISTS student_db;`.
3. On [Render](https://render.com/), create a **Web Service** -> **Docker** -> **Free** with Health Check `/health` and env vars:
   - `DB_URL` = `jdbc:mysql://YOUR_TIDB_HOST:4000/student_db?sslMode=VERIFY_IDENTITY`
   - `DB_USER` = `YOUR_TIDB_USERNAME`
   - `DB_PASSWORD` = `YOUR_TIDB_PASSWORD`
