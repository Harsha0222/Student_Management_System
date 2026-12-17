# Student Management System

A Java and MySQL application for managing student records using JDBC. It supports both a console menu and a web interface.

## Features

- Add student details (name, age, email, course)
- Update existing student records by ID
- Delete student records with confirmation
- Search students by ID, name, email, or course
- Display all student records
- User registration, sign in, and sign out for the web interface (salted password hashing with PBKDF2 and HTTP-only session cookies)

## Project Structure

- `src/com/sms/model/Student.java` - Student model class
- `src/com/sms/db/DatabaseConnection.java` - JDBC MySQL connection helper
- `src/com/sms/dao/StudentDAO.java` - DAO interface
- `src/com/sms/dao/StudentDAOImpl.java` - SQL queries using `PreparedStatement`
- `src/com/sms/service/StudentService.java` - Input validation
- `src/com/sms/app/StudentManagementApp.java` - Console application
- `src/com/sms/security/` - Password hashing, user queries, and session handling
- `src/com/sms/web/` - Embedded HTTP server and JSON helpers
- `web/` - HTML, CSS, and JavaScript pages (`register.html`, `login.html`, `index.html`, `logout.html`)
- `sql/schema.sql` - SQL script for `student_db` (`students` and `users` tables)
- `db.properties.example` - Sample database configuration file

## Requirements

- Java 8 or newer (JDK)
- MySQL Server
- MySQL Connector/J JAR in `lib/`

## Setup

### 1. Database Setup

Run `sql/schema.sql` in MySQL:

```powershell
mysql -u root -p < sql/schema.sql
```

### 2. Configure Database Credentials

Copy `db.properties.example` to `db.properties` and enter your MySQL username and password:

```properties
db.url=jdbc:mysql://localhost:3306/student_db?useSSL=false
db.username=root
db.password=your_mysql_password
```

## Compile and Run

Open a terminal in the project folder.

### Compile

```powershell
New-Item -ItemType Directory -Force -Path out | Out-Null
javac -d out (Get-ChildItem -Recurse -Filter *.java src | ForEach-Object { $_.FullName })
```

### Run Console App

```powershell
java -cp "out;lib\*" com.sms.app.StudentManagementApp
```

Menu options:
1. Add Student
2. Update Student
3. Delete Student
4. Search Students
5. Display All Students
6. Exit

### Run Web App

```powershell
java -cp "out;lib\*" com.sms.web.StudentWebServer
```

Open `http://127.0.0.1:8080/login.html` in your browser. You can create a new account on the registration page or sign in with the default local account (`admin` / `admin123`).

*(On Linux or macOS, replace `;` with `:` in `-cp "out:lib/*"`.)*
