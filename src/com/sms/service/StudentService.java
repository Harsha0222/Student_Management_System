package com.sms.service;

import com.sms.dao.StudentDAO;
import com.sms.dao.StudentDAOImpl;
import com.sms.model.Student;

import java.sql.SQLException;
import java.util.List;

public class StudentService {
    private final StudentDAO studentDAO;

    public StudentService() {
        this.studentDAO = new StudentDAOImpl();
    }

    public boolean addStudent(Student student) throws SQLException {
        validate(student);
        return studentDAO.addStudent(student);
    }

    public boolean updateStudent(Student student) throws SQLException {
        if (student == null || student.getId() <= 0) {
            throw new IllegalArgumentException("Student ID must be greater than 0.");
        }
        validate(student);
        return studentDAO.updateStudent(student);
    }

    public boolean deleteStudent(int id) throws SQLException {
        if (id <= 0) {
            throw new IllegalArgumentException("Student ID must be greater than 0.");
        }
        return studentDAO.deleteStudent(id);
    }

    public Student getStudentById(int id) throws SQLException {
        if (id <= 0) {
            throw new IllegalArgumentException("Student ID must be greater than 0.");
        }
        return studentDAO.getStudentById(id);
    }

    public List<Student> searchStudents(String keyword) throws SQLException {
        if (keyword == null || keyword.trim().isEmpty()) {
            throw new IllegalArgumentException("Please enter a search keyword.");
        }
        return studentDAO.searchStudents(keyword.trim());
    }

    public List<Student> getAllStudents() throws SQLException {
        return studentDAO.getAllStudents();
    }

    private void validate(Student student) {
        if (student == null) {
            throw new IllegalArgumentException("Student cannot be null.");
        }
        if (isBlank(student.getName())) {
            throw new IllegalArgumentException("Name cannot be empty.");
        }
        if (student.getAge() < 5 || student.getAge() > 120) {
            throw new IllegalArgumentException("Age must be between 5 and 120.");
        }
        if (isBlank(student.getEmail()) || !student.getEmail().contains("@") || !student.getEmail().contains(".")) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        if (isBlank(student.getCourse())) {
            throw new IllegalArgumentException("Course cannot be empty.");
        }

        student.setName(student.getName().trim());
        student.setEmail(student.getEmail().trim());
        student.setCourse(student.getCourse().trim());
    }

    private boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
