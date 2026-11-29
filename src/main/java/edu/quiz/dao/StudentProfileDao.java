package edu.quiz.dao;

import edu.quiz.util.Db;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public final class StudentProfileDao {
    public void setAcademicYear(int studentId,int year)throws SQLException{
        if(year<1||year>4)throw new IllegalArgumentException("Choose an academic year from 1 to 4.");
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement("UPDATE TB_Students SET Academic_Year=? WHERE Students_id=?")){
            p.setInt(1,year);p.setInt(2,studentId);if(p.executeUpdate()!=1)throw new SQLException("Student record was not found.");
        }
    }
}
