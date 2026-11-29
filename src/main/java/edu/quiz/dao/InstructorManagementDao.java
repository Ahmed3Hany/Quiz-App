package edu.quiz.dao;

import edu.quiz.util.Db;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

/** Instructor operations are always scoped to the authenticated instructor id. */
public final class InstructorManagementDao {
    public record Choice(int id, String label) { @Override public String toString() { return label; } }
    public record ExamRow(int id, String title, int duration, LocalDateTime start, LocalDateTime end,
            double totalMarks, String status, boolean shuffle, int subjectId, String subjectName, int academicYear) {}
    public record QuestionRow(int id, int examId, String examTitle, String subjectName, String text, String type, double marks, int order) {}
    public record OptionRow(int id, int questionId, String questionLabel, String text, boolean correct) {}

    public List<Choice> subjects(int instructorId) throws SQLException {
        String sql="SELECT s.idSubject,s.name,d.name,s.Academic_Year FROM TB_Doctors_Subjects ds "
                +"INNER JOIN TB_Subject s ON ds.Subject_idSubject=s.idSubject "
                +"INNER JOIN TB_Department d ON s.Departments_department_id=d.department_id "
                +"WHERE ds.Doctors_Doctor_Id=? AND s.Academic_Year BETWEEN 1 AND 4 ORDER BY s.name,d.name";
        List<Choice> result=new ArrayList<>();Set<Integer> seen=new HashSet<>();
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){
            p.setInt(1,instructorId);try(ResultSet r=p.executeQuery()){while(r.next()){int id=r.getInt(1);if(seen.add(id))result.add(new Choice(id,r.getString(2)+" / Year "+r.getInt(4)+" / "+r.getString(3)));}}
        }
        return disambiguate(result);
    }

    public List<ExamRow> exams(int instructorId)throws SQLException{
        String sql="SELECT e.Exam_id,e.Title,e.Duration_in_Min,e.start_DateTime,e.end_DateTime,e.Total_marks,e.status,e.Shuffle_Questions,e.Subject_idSubject,s.name,s.Academic_Year "
                +"FROM TB_Exam e INNER JOIN TB_Subject s ON e.Subject_idSubject=s.idSubject "
                +"WHERE e.TB_Instructors_Doctor_id=? ORDER BY e.start_DateTime,e.Exam_id";
        List<ExamRow> rows=new ArrayList<>();
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){
            p.setInt(1,instructorId);try(ResultSet r=p.executeQuery()){while(r.next()){int year=r.getInt(11);if(r.wasNull())year=0;rows.add(new ExamRow(r.getInt(1),r.getString(2),r.getInt(3),toLocal(r.getTimestamp(4)),toLocal(r.getTimestamp(5)),r.getDouble(6),r.getString(7),r.getBoolean(8),r.getInt(9),r.getString(10)+" / Year "+(year==0?"not set":year),year));}}
        }
        return rows;
    }

    public void saveExam(int instructorId,Integer examId,String title,int subjectId,int duration,LocalDateTime start,
            LocalDateTime end,double totalMarks,String status,boolean shuffle)throws SQLException{
        title=required(title,"Exam title");status=required(status,"Exam status");
        if(title.length()>150)throw new IllegalArgumentException("Exam title cannot exceed 150 characters.");
        if(status.length()>20)throw new IllegalArgumentException("Exam status cannot exceed 20 characters.");
        if(duration<=0)throw new IllegalArgumentException("Duration must be greater than zero.");
        if(start==null||end==null||!end.isAfter(start))throw new IllegalArgumentException("End date and time must be after start date and time.");
        if(!Double.isFinite(totalMarks)||totalMarks<=0||totalMarks>999999.99)throw new IllegalArgumentException("Total marks must be greater than zero and at most 999999.99.");
        requireAssignedSubject(instructorId,subjectId);
        if(examId!=null&&allocatedMarks(examId,null).compareTo(BigDecimal.valueOf(totalMarks))>0)
            throw new IllegalArgumentException("Total marks cannot be lower than the marks already assigned to questions.");
        if(hasDuplicateExam(instructorId,examId,title,subjectId,start))throw new IllegalArgumentException("An exam with this title, subject, and start time already exists.");
        String sql;
        if(examId==null){sql="INSERT INTO TB_Exam (Title,Duration_in_Min,start_DateTime,end_DateTime,Total_marks,status,Shuffle_Questions,Subject_idSubject,TB_Instructors_Doctor_id) VALUES (?,?,?,?,?,?,?,?,?)";}
        else{requireOwnedExam(instructorId,examId);sql="UPDATE TB_Exam SET Title=?,Duration_in_Min=?,start_DateTime=?,end_DateTime=?,Total_marks=?,status=?,Shuffle_Questions=?,Subject_idSubject=? WHERE Exam_id=? AND TB_Instructors_Doctor_id=?";}
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){
            p.setString(1,title);p.setInt(2,duration);p.setTimestamp(3,Timestamp.valueOf(start));p.setTimestamp(4,Timestamp.valueOf(end));p.setDouble(5,totalMarks);p.setString(6,status);p.setInt(7,shuffle?1:0);p.setInt(8,subjectId);
            if(examId==null)p.setInt(9,instructorId);else{p.setInt(9,examId);p.setInt(10,instructorId);}
            if(p.executeUpdate()!=1)throw new SQLException("Exam was not saved.");
        }
    }

    public void deleteExam(int instructorId,int examId)throws SQLException{
        requireOwnedExam(instructorId,examId);
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement("DELETE FROM TB_Exam WHERE Exam_id=? AND TB_Instructors_Doctor_id=?")){p.setInt(1,examId);p.setInt(2,instructorId);p.executeUpdate();}
    }

    public List<QuestionRow> questions(int instructorId)throws SQLException{return questions(instructorId,null);}
    public List<QuestionRow> questions(int instructorId,Integer examFilter)throws SQLException{
        String sql="SELECT q.Question_id,q.TB_Exam_Exam_id,e.Title,s.name,s.Academic_Year,q.Question_TXT,q.Question_Type,q.Marks,q.Question_Order "
                +"FROM (TB_Exams_Questions q INNER JOIN TB_Exam e ON q.TB_Exam_Exam_id=e.Exam_id) INNER JOIN TB_Subject s ON e.Subject_idSubject=s.idSubject "
                +"WHERE e.TB_Instructors_Doctor_id=?"+(examFilter==null?"":" AND e.Exam_id=?")+" ORDER BY s.name,e.Title,q.Question_Order,q.Question_id";
        List<QuestionRow> rows=new ArrayList<>();
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){p.setInt(1,instructorId);if(examFilter!=null)p.setInt(2,examFilter);try(ResultSet r=p.executeQuery()){while(r.next()){BigDecimal marks=r.getBigDecimal(8);int year=r.getInt(5);boolean noYear=r.wasNull();String subject=r.getString(4)+" / Year "+(noYear?"not set":year);rows.add(new QuestionRow(r.getInt(1),r.getInt(2),r.getString(3),subject,r.getString(6),r.getString(7),marks==null?0:marks.doubleValue(),r.getInt(9)));}}}
        return rows;
    }

    public List<Choice> examChoices(int instructorId)throws SQLException{
        List<Choice> choices=new ArrayList<>();for(ExamRow e:exams(instructorId))choices.add(new Choice(e.id(),e.subjectName()+" / "+e.title()));return disambiguate(choices);
    }

    public void saveQuestion(int instructorId,Integer questionId,int examId,String text,String type,BigDecimal marks,int order)throws SQLException{
        text=required(text,"Question text");type=required(type,"Question type");
        if(text.length()>255)throw new IllegalArgumentException("Question text cannot exceed 255 characters.");
        if(type.length()>45)throw new IllegalArgumentException("Question type cannot exceed 45 characters.");
        if(marks==null||marks.signum()<=0)throw new IllegalArgumentException("Question marks must be greater than zero.");
        try{marks=marks.setScale(2,RoundingMode.UNNECESSARY);}catch(ArithmeticException ex){throw new IllegalArgumentException("Question marks can have at most two decimal places.");}
        if(marks.precision()>6)throw new IllegalArgumentException("Question marks must fit the DECIMAL(6,2) field.");
        if(order<1)throw new IllegalArgumentException("Question order must be 1 or greater.");
        requireOwnedExam(instructorId,examId);
        if(questionId!=null)requireOwnedQuestion(instructorId,questionId);
        BigDecimal newAllocated=allocatedMarks(examId,questionId).add(marks);
        if(newAllocated.compareTo(examTotal(examId))>0)throw new IllegalArgumentException("Question marks would exceed the exam total marks.");
        if(questionOrderExists(examId,order,questionId))throw new IllegalArgumentException("This question order is already used in the selected exam.");
        String sql=questionId==null
                ?"INSERT INTO TB_Exams_Questions (Question_TXT,Question_Type,Marks,Question_Order,TB_Exam_Exam_id) VALUES (?,?,?,?,?)"
                :"UPDATE TB_Exams_Questions SET Question_TXT=?,Question_Type=?,Marks=?,Question_Order=?,TB_Exam_Exam_id=? WHERE Question_id=?";
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){
            p.setString(1,text);p.setString(2,type);p.setBigDecimal(3,marks);p.setInt(4,order);p.setInt(5,examId);if(questionId!=null)p.setInt(6,questionId);p.executeUpdate();
        }
    }

    public void deleteQuestion(int instructorId,int questionId)throws SQLException{
        requireOwnedQuestion(instructorId,questionId);
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement("DELETE FROM TB_Exams_Questions WHERE Question_id=?")){p.setInt(1,questionId);p.executeUpdate();}
    }

    public List<Choice> questionChoices(int instructorId)throws SQLException{return questionChoices(instructorId,null);}
    public List<Choice> questionChoices(int instructorId,Integer examFilter)throws SQLException{
        String sql="SELECT q.Question_id,e.Title,q.Question_Order,q.Question_TXT,s.name,s.Academic_Year FROM (TB_Exams_Questions q INNER JOIN TB_Exam e ON q.TB_Exam_Exam_id=e.Exam_id) INNER JOIN TB_Subject s ON e.Subject_idSubject=s.idSubject WHERE e.TB_Instructors_Doctor_id=?"+(examFilter==null?"":" AND e.Exam_id=?")+" ORDER BY s.name,e.Title,q.Question_Order";
        List<Choice> choices=new ArrayList<>();
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){p.setInt(1,instructorId);if(examFilter!=null)p.setInt(2,examFilter);try(ResultSet r=p.executeQuery()){while(r.next()){String text=r.getString(4);if(text.length()>65)text=text.substring(0,62)+"...";int year=r.getInt(6);boolean noYear=r.wasNull();String subject=r.getString(5)+" / Year "+(noYear?"not set":year);choices.add(new Choice(r.getInt(1),subject+" / "+r.getString(2)+" / Q"+r.getInt(3)+" / "+text));}}}
        return disambiguate(choices);
    }

    public List<OptionRow> options(int instructorId)throws SQLException{return options(instructorId,null,null);}
    public List<OptionRow> options(int instructorId,Integer examFilter,Integer questionFilter)throws SQLException{
        String sql="SELECT o.Option_id,o.TB_Exams_Questions_Question_id,e.Title,q.Question_Order,o.Option_Text,o.Is_Correct "
                +"FROM (TB_Question_Option o INNER JOIN TB_Exams_Questions q ON o.TB_Exams_Questions_Question_id=q.Question_id) "
                +"INNER JOIN TB_Exam e ON q.TB_Exam_Exam_id=e.Exam_id INNER JOIN TB_Subject s ON e.Subject_idSubject=s.idSubject WHERE e.TB_Instructors_Doctor_id=?"+(examFilter==null?"":" AND e.Exam_id=?")+(questionFilter==null?"":" AND q.Question_id=?")+" ORDER BY s.name,e.Title,q.Question_Order,o.Option_id";
        List<OptionRow> rows=new ArrayList<>();
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){int i=1;p.setInt(i++,instructorId);if(examFilter!=null)p.setInt(i++,examFilter);if(questionFilter!=null)p.setInt(i,questionFilter);try(ResultSet r=p.executeQuery()){while(r.next())rows.add(new OptionRow(r.getInt(1),r.getInt(2),r.getString(3)+" / Q"+r.getInt(4),r.getString(5),r.getBoolean(6)));}}
        return rows;
    }

    public void saveOption(int instructorId,Integer optionId,int questionId,String text,boolean correct)throws SQLException{
        text=required(text,"Option text");if(text.length()>500)throw new IllegalArgumentException("Option text cannot exceed 500 characters.");
        requireOwnedQuestion(instructorId,questionId);
        if(optionId!=null)requireOwnedOption(instructorId,optionId);
        if(duplicateOption(questionId,optionId,text))throw new IllegalArgumentException("This option already exists for the selected question.");
        if((optionId==null||optionQuestionId(optionId)!=questionId)&&optionCount(questionId,null)>=4)
            throw new IllegalArgumentException("A question can have at most 4 options. Delete an existing option before adding another.");
        if(correct&&correctOptionCount(questionId,optionId)>0)
            throw new IllegalArgumentException("This question already has a correct option. Mark only one option as correct.");
        String sql=optionId==null
                ?"INSERT INTO TB_Question_Option (Option_Text,Is_Correct,TB_Exams_Questions_Question_id) VALUES (?,?,?)"
                :"UPDATE TB_Question_Option SET Option_Text=?,Is_Correct=?,TB_Exams_Questions_Question_id=? WHERE Option_id=?";
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){p.setString(1,text);p.setBoolean(2,correct);p.setInt(3,questionId);if(optionId!=null)p.setInt(4,optionId);p.executeUpdate();}
    }

    public void deleteOption(int instructorId,int optionId)throws SQLException{
        String sql="DELETE FROM TB_Question_Option WHERE Option_id=? AND TB_Exams_Questions_Question_id IN (SELECT q.Question_id FROM TB_Exams_Questions q INNER JOIN TB_Exam e ON q.TB_Exam_Exam_id=e.Exam_id WHERE e.TB_Instructors_Doctor_id=?)";
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){p.setInt(1,optionId);p.setInt(2,instructorId);if(p.executeUpdate()!=1)throw new SQLException("Option not found for this instructor.");}
    }

    private void requireAssignedSubject(int instructorId,int subjectId)throws SQLException{
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement("SELECT COUNT(*) FROM TB_Doctors_Subjects WHERE Doctors_Doctor_Id=? AND Subject_idSubject=?")){p.setInt(1,instructorId);p.setInt(2,subjectId);try(ResultSet r=p.executeQuery()){if(!r.next()||r.getInt(1)==0)throw new IllegalArgumentException("This subject is not assigned to your instructor account. Ask an administrator to assign it first.");}}
    }
    private void requireOwnedExam(int instructorId,int examId)throws SQLException{
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement("SELECT COUNT(*) FROM TB_Exam WHERE Exam_id=? AND TB_Instructors_Doctor_id=?")){p.setInt(1,examId);p.setInt(2,instructorId);try(ResultSet r=p.executeQuery()){if(!r.next()||r.getInt(1)==0)throw new IllegalArgumentException("This exam is not available to your instructor account.");}}
    }
    private void requireOwnedQuestion(int instructorId,int questionId)throws SQLException{
        String sql="SELECT COUNT(*) FROM TB_Exams_Questions q INNER JOIN TB_Exam e ON q.TB_Exam_Exam_id=e.Exam_id WHERE q.Question_id=? AND e.TB_Instructors_Doctor_id=?";
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){p.setInt(1,questionId);p.setInt(2,instructorId);try(ResultSet r=p.executeQuery()){if(!r.next()||r.getInt(1)==0)throw new IllegalArgumentException("This question is not available to your instructor account.");}}
    }
    private void requireOwnedOption(int instructorId,int optionId)throws SQLException{
        String sql="SELECT COUNT(*) FROM (TB_Question_Option o INNER JOIN TB_Exams_Questions q ON o.TB_Exams_Questions_Question_id=q.Question_id) INNER JOIN TB_Exam e ON q.TB_Exam_Exam_id=e.Exam_id WHERE o.Option_id=? AND e.TB_Instructors_Doctor_id=?";
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){p.setInt(1,optionId);p.setInt(2,instructorId);try(ResultSet r=p.executeQuery()){if(!r.next()||r.getInt(1)==0)throw new IllegalArgumentException("This answer option is not available to your instructor account.");}}
    }
    private boolean hasDuplicateExam(int instructorId,Integer examId,String title,int subjectId,LocalDateTime start)throws SQLException{
        String sql="SELECT COUNT(*) FROM TB_Exam WHERE TB_Instructors_Doctor_id=? AND Subject_idSubject=? AND UCASE(TRIM(Title))=UCASE(?) AND start_DateTime=?"+(examId==null?"":" AND Exam_id<>?");
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){p.setInt(1,instructorId);p.setInt(2,subjectId);p.setString(3,title);p.setTimestamp(4,Timestamp.valueOf(start));if(examId!=null)p.setInt(5,examId);try(ResultSet r=p.executeQuery()){return r.next()&&r.getInt(1)>0;}}
    }
    private boolean questionOrderExists(int examId,int order,Integer questionId)throws SQLException{
        String sql="SELECT COUNT(*) FROM TB_Exams_Questions WHERE TB_Exam_Exam_id=? AND Question_Order=?"+(questionId==null?"":" AND Question_id<>?");
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){p.setInt(1,examId);p.setInt(2,order);if(questionId!=null)p.setInt(3,questionId);try(ResultSet r=p.executeQuery()){return r.next()&&r.getInt(1)>0;}}
    }
    private BigDecimal allocatedMarks(int examId,Integer excludeQuestionId)throws SQLException{
        String sql="SELECT SUM(Marks) FROM TB_Exams_Questions WHERE TB_Exam_Exam_id=?"+(excludeQuestionId==null?"":" AND Question_id<>?");
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){p.setInt(1,examId);if(excludeQuestionId!=null)p.setInt(2,excludeQuestionId);try(ResultSet r=p.executeQuery()){if(!r.next())return BigDecimal.ZERO;BigDecimal value=r.getBigDecimal(1);return value==null?BigDecimal.ZERO:value;}}
    }
    private BigDecimal examTotal(int examId)throws SQLException{
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement("SELECT Total_marks FROM TB_Exam WHERE Exam_id=?")){p.setInt(1,examId);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("This exam is not available.");return BigDecimal.valueOf(r.getDouble(1));}}
    }
    private int optionQuestionId(int optionId)throws SQLException{
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement("SELECT TB_Exams_Questions_Question_id FROM TB_Question_Option WHERE Option_id=?")){
            p.setInt(1,optionId);try(ResultSet r=p.executeQuery()){if(!r.next())throw new IllegalArgumentException("This answer option is no longer available.");return r.getInt(1);}
        }
    }
    private int optionCount(int questionId,Integer excludeOptionId)throws SQLException{
        String sql="SELECT COUNT(*) FROM TB_Question_Option WHERE TB_Exams_Questions_Question_id=?"+(excludeOptionId==null?"":" AND Option_id<>?");
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){
            p.setInt(1,questionId);if(excludeOptionId!=null)p.setInt(2,excludeOptionId);
            try(ResultSet r=p.executeQuery()){return r.next()?r.getInt(1):0;}
        }
    }
    private int correctOptionCount(int questionId,Integer excludeOptionId)throws SQLException{
        String sql="SELECT COUNT(*) FROM TB_Question_Option WHERE TB_Exams_Questions_Question_id=? AND Is_Correct<>0"+(excludeOptionId==null?"":" AND Option_id<>?");
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){
            p.setInt(1,questionId);if(excludeOptionId!=null)p.setInt(2,excludeOptionId);
            try(ResultSet r=p.executeQuery()){return r.next()?r.getInt(1):0;}
        }
    }
    private boolean duplicateOption(int questionId,Integer optionId,String text)throws SQLException{
        String sql="SELECT COUNT(*) FROM TB_Question_Option WHERE TB_Exams_Questions_Question_id=? AND UCASE(TRIM(Option_Text))=UCASE(?)"+(optionId==null?"":" AND Option_id<>?");
        try(Connection c=Db.connect();PreparedStatement p=c.prepareStatement(sql)){p.setInt(1,questionId);p.setString(2,text);if(optionId!=null)p.setInt(3,optionId);try(ResultSet r=p.executeQuery()){return r.next()&&r.getInt(1)>0;}}
    }
    private static String required(String text,String field){if(text==null||text.trim().isEmpty())throw new IllegalArgumentException(field+" is required.");return text.trim();}
    private static LocalDateTime toLocal(Timestamp timestamp){return timestamp==null?null:timestamp.toLocalDateTime();}
    private static List<Choice> disambiguate(List<Choice> values){
        Map<String,Long> counts=new HashMap<>();for(Choice value:values)counts.merge(value.label(),1L,Long::sum);
        List<Choice> result=new ArrayList<>();for(Choice value:values)result.add(counts.get(value.label())>1?new Choice(value.id(),value.label()+" (ID "+value.id()+")"):value);return result;
    }
}
