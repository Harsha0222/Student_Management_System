package com.sms.dao;

import com.sms.model.Student;
import java.sql.SQLException;
import java.util.List;

public interface StudentDAO {
    boolean addStudent(Student student) throws SQLException;

    boolean updateStudent(Student student) throws SQLException;

    boolean deleteStudent(int id) throws SQLException;

    Student getStudentById(int id) throws SQLException;

    List<Student> searchStudents(String keyword) throws SQLException;

    List<Student> getAllStudents() throws SQLException;
}
