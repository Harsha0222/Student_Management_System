package com.sms.dao;

import com.sms.db.DatabaseConnection;
import com.sms.model.Student;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class StudentDAOImpl implements StudentDAO {

    private static final String INSERT_QUERY =
            "INSERT INTO students (name, age, email, course) VALUES (?, ?, ?, ?)";
    private static final String UPDATE_QUERY =
            "UPDATE students SET name = ?, age = ?, email = ?, course = ? WHERE id = ?";
    private static final String DELETE_QUERY =
            "DELETE FROM students WHERE id = ?";
    private static final String FIND_BY_ID_QUERY =
            "SELECT id, name, age, email, course FROM students WHERE id = ?";
    private static final String SEARCH_QUERY =
            "SELECT id, name, age, email, course FROM students "
            + "WHERE CAST(id AS CHAR) = ? OR LOWER(name) LIKE ? OR LOWER(email) LIKE ? OR LOWER(course) LIKE ? "
            + "ORDER BY id ASC";
    private static final String SELECT_ALL_QUERY =
            "SELECT id, name, age, email, course FROM students ORDER BY id ASC";

    @Override
    public boolean addStudent(Student student) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(INSERT_QUERY, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, student.getName());
            ps.setInt(2, student.getAge());
            ps.setString(3, student.getEmail());
            ps.setString(4, student.getCourse());

            int rows = ps.executeUpdate();
            if (rows > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        student.setId(keys.getInt(1));
                    }
                }
                return true;
            }
            return false;
        }
    }

    @Override
    public boolean updateStudent(Student student) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(UPDATE_QUERY)) {

            ps.setString(1, student.getName());
            ps.setInt(2, student.getAge());
            ps.setString(3, student.getEmail());
            ps.setString(4, student.getCourse());
            ps.setInt(5, student.getId());

            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean deleteStudent(int id) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(DELETE_QUERY)) {

            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public Student getStudentById(int id) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_BY_ID_QUERY)) {

            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return extractStudent(rs);
                }
            }
        }
        return null;
    }

    @Override
    public List<Student> searchStudents(String keyword) throws SQLException {
        List<Student> list = new ArrayList<>();
        String term = keyword.trim();
        String likePattern = "%" + term.toLowerCase() + "%";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SEARCH_QUERY)) {

            ps.setString(1, term);
            ps.setString(2, likePattern);
            ps.setString(3, likePattern);
            ps.setString(4, likePattern);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(extractStudent(rs));
                }
            }
        }
        return list;
    }

    @Override
    public List<Student> getAllStudents() throws SQLException {
        List<Student> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_ALL_QUERY);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(extractStudent(rs));
            }
        }
        return list;
    }

    private Student extractStudent(ResultSet rs) throws SQLException {
        return new Student(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getInt("age"),
                rs.getString("email"),
                rs.getString("course")
        );
    }
}
