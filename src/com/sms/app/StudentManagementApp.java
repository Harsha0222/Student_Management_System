package com.sms.app;

import com.sms.db.DatabaseConnection;
import com.sms.model.Student;
import com.sms.service.StudentService;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

public class StudentManagementApp {
    private static final String TABLE_BORDER =
            "+------+----------------------+-----+----------------------------+----------------------+";

    private final StudentService service = new StudentService();
    private final Scanner scanner = new Scanner(System.in);

    public static void main(String[] args) {
        new StudentManagementApp().run();
    }

    public void run() {
        System.out.println("==========================================");
        System.out.println("        STUDENT MANAGEMENT SYSTEM         ");
        System.out.println("==========================================");

        if (!checkDbConnection()) {
            System.out.println("Exiting application. Check db.properties and MySQL server.");
            scanner.close();
            return;
        }

        boolean running = true;
        while (running) {
            showMenu();
            int choice = readInt("Enter your choice (1-6): ");

            switch (choice) {
                case 1:
                    addStudent();
                    break;
                case 2:
                    updateStudent();
                    break;
                case 3:
                    deleteStudent();
                    break;
                case 4:
                    searchStudents();
                    break;
                case 5:
                    displayAllStudents();
                    break;
                case 6:
                    running = false;
                    System.out.println("Goodbye!");
                    break;
                default:
                    System.out.println("Invalid option. Choose a number from 1 to 6.");
            }
        }
        scanner.close();
    }

    private boolean checkDbConnection() {
        try (Connection conn = DatabaseConnection.getConnection()) {
            if (conn != null && !conn.isClosed()) {
                System.out.println("Connected to MySQL database successfully.");
                return true;
            }
        } catch (SQLException e) {
            System.err.println("Database connection failed: " + e.getMessage());
        }
        return false;
    }

    private void showMenu() {
        System.out.println();
        System.out.println("--- Main Menu ---");
        System.out.println("1. Add Student");
        System.out.println("2. Update Student");
        System.out.println("3. Delete Student");
        System.out.println("4. Search Students");
        System.out.println("5. Display All Students");
        System.out.println("6. Exit");
    }

    private void addStudent() {
        System.out.println("\n--- Add New Student ---");
        String name = readText("Name: ");
        int age = readInt("Age: ");
        String email = readText("Email: ");
        String course = readText("Course: ");

        Student student = new Student(name, age, email, course);
        try {
            if (service.addStudent(student)) {
                System.out.println("Student added successfully with ID: " + student.getId());
            } else {
                System.out.println("Could not add student.");
            }
        } catch (IllegalArgumentException e) {
            System.out.println("Invalid input: " + e.getMessage());
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
        }
    }

    private void updateStudent() {
        System.out.println("\n--- Update Student Record ---");
        int id = readInt("Enter Student ID to update: ");

        try {
            Student current = service.getStudentById(id);
            if (current == null) {
                System.out.println("No student found with ID: " + id);
                return;
            }

            System.out.println("Leave blank and press Enter to keep current value:");
            String name = readTextOrDefault("Name", current.getName());
            int age = readIntOrDefault("Age", current.getAge());
            String email = readTextOrDefault("Email", current.getEmail());
            String course = readTextOrDefault("Course", current.getCourse());

            Student updated = new Student(id, name, age, email, course);
            if (service.updateStudent(updated)) {
                System.out.println("Student record updated successfully.");
            } else {
                System.out.println("Could not update student.");
            }
        } catch (IllegalArgumentException e) {
            System.out.println("Invalid input: " + e.getMessage());
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
        }
    }

    private void deleteStudent() {
        System.out.println("\n--- Delete Student Record ---");
        int id = readInt("Enter Student ID to delete: ");

        try {
            Student current = service.getStudentById(id);
            if (current == null) {
                System.out.println("No student found with ID: " + id);
                return;
            }

            System.out.println("Found: " + current);
            String confirm = readText("Are you sure you want to delete this record? (y/n): ");
            if (!confirm.equalsIgnoreCase("y")) {
                System.out.println("Deletion cancelled.");
                return;
            }

            if (service.deleteStudent(id)) {
                System.out.println("Student deleted successfully.");
            } else {
                System.out.println("Could not delete student.");
            }
        } catch (IllegalArgumentException e) {
            System.out.println("Invalid input: " + e.getMessage());
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
        }
    }

    private void searchStudents() {
        System.out.println("\n--- Search Students ---");
        String keyword = readText("Enter Student ID, Name, Email, or Course: ");

        try {
            List<Student> matches = service.searchStudents(keyword);
            if (matches.isEmpty()) {
                System.out.println("No matching students found.");
            } else {
                System.out.println("Found " + matches.size() + " matching student(s):");
                printTable(matches);
            }
        } catch (IllegalArgumentException e) {
            System.out.println("Invalid input: " + e.getMessage());
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
        }
    }

    private void displayAllStudents() {
        System.out.println("\n--- All Students ---");
        try {
            List<Student> students = service.getAllStudents();
            if (students.isEmpty()) {
                System.out.println("No student records found.");
            } else {
                printTable(students);
            }
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
        }
    }

    private void printTable(List<Student> students) {
        System.out.println(TABLE_BORDER);
        System.out.printf("| %-4s | %-20s | %-3s | %-26s | %-20s |%n",
                "ID", "Name", "Age", "Email", "Course");
        System.out.println(TABLE_BORDER);

        for (Student s : students) {
            System.out.printf("| %-4d | %-20s | %-3d | %-26s | %-20s |%n",
                    s.getId(),
                    fit(s.getName(), 20),
                    s.getAge(),
                    fit(s.getEmail(), 26),
                    fit(s.getCourse(), 20));
        }
        System.out.println(TABLE_BORDER);
    }

    private String fit(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        if (value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen - 3) + "...";
    }

    private String readText(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    private String readTextOrDefault(String label, String currentValue) {
        System.out.print(label + " [" + currentValue + "]: ");
        String line = scanner.nextLine().trim();
        return line.isEmpty() ? currentValue : line;
    }

    private int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            }
        }
    }

    private int readIntOrDefault(String label, int currentValue) {
        while (true) {
            System.out.print(label + " [" + currentValue + "]: ");
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) {
                return currentValue;
            }
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number or press Enter to keep current value.");
            }
        }
    }
}
