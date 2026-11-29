package edu.quiz.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import edu.quiz.security.Passwords;
import edu.quiz.util.Db;

public final class RegistrationDao {
    public void register(String name, String code, String email, String phone, String address, int department,
            int academicYear, char[] password) throws SQLException {
        if (academicYear < 1 || academicYear > 4) throw new IllegalArgumentException("Choose an academic year from 1 to 4.");
        String sql = "INSERT INTO TB_Students (name,passwordHash,Student_code,email,phone,address,Departments_department_id,Academic_Year) VALUES (?,?,?,?,?,?,?,?)";
        try (Connection c = Db.connect()) {
            ensureUnique(c,"Student_code",code,"This student code is already registered.");
            ensureUnique(c,"email",email,"This email address is already registered.");
            try (PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, name);
            s.setString(2, Passwords.hash(password));
            s.setString(3, code);
            s.setString(4, email);
            s.setString(5, phone);
            s.setString(6, address);
            s.setInt(7, department);
            s.setInt(8, academicYear);
            s.executeUpdate();
            }
        }
    }

    private void ensureUnique(Connection c,String column,String value,String message)throws SQLException{
        String sql="SELECT COUNT(*) FROM TB_Students WHERE UCASE(TRIM("+column+"))=UCASE(?)";
        try(PreparedStatement s=c.prepareStatement(sql)){
            s.setString(1,value.trim());
            try(ResultSet r=s.executeQuery()){if(r.next()&&r.getInt(1)>0)throw new IllegalArgumentException(message);}
        }
    }
}
