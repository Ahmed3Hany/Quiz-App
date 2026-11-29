package edu.quiz.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import edu.quiz.security.Passwords;
import edu.quiz.util.Db;

public final class AuthDao {
    public record User(int id, String name, String role, int departmentId, int academicYear) {
        public User(int id, String name, String role, int departmentId) {
            this(id,name,role,departmentId,-1);
        }
    }

    public Optional<User> student(String code, char[] password) throws SQLException {
        String sql = "SELECT Students_id,name,passwordHash,Departments_department_id,Academic_Year FROM TB_Students WHERE Student_code=?";
        try (Connection c = Db.connect(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, code);
            try (ResultSet r = s.executeQuery()) {
                if (!r.next() || !Passwords.verify(password, r.getString(3)))
                    return Optional.empty();
                int year=r.getInt(5);if(r.wasNull())year=-1;
                return Optional.of(new User(r.getInt(1), r.getString(2), "Student", r.getInt(4),year));
            }
        }
    }

    public Optional<User> instructor(String email, char[] password) throws SQLException {
        String sql = "SELECT Doctor_Id,name,passwordHash,Departments_department_id FROM TB_Instructors WHERE email=? ORDER BY Doctor_Id";
        try (Connection c = Db.connect(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, email);
            try (ResultSet r = s.executeQuery()) {
                if (!r.next() || !Passwords.verify(password, r.getString(3)))
                    return Optional.empty();
                return Optional.of(new User(r.getInt(1), r.getString(2), "Instructor", r.getInt(4)));
            }
        }
    }
}
