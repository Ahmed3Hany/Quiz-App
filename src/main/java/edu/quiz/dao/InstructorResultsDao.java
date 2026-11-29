package edu.quiz.dao;

import edu.quiz.service.GradePolicy;
import edu.quiz.util.Db;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Read-only gradebook for exams owned by the signed-in instructor. */
public final class InstructorResultsDao {
    public record ExamChoice(int id, int subjectId, String subject, String title, int year) {}
    public record ResultRow(int examId, int studentId, String studentName, String studentCode,
            String subject, String exam, int year, String score, String attendance,
            String outcome, String grade) {}
    private record Attempt(boolean submitted, BigDecimal score) {}

    public List<ExamChoice> exams(int instructorId) throws SQLException {
        String sql = "SELECT e.Exam_id,s.idSubject,s.name,e.Title,s.Academic_Year FROM TB_Exam e "
                + "INNER JOIN TB_Subject s ON e.Subject_idSubject=s.idSubject "
                + "WHERE e.TB_Instructors_Doctor_id=? ORDER BY s.name,e.Title";
        List<ExamChoice> rows = new ArrayList<>();
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, instructorId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) rows.add(new ExamChoice(r.getInt(1), r.getInt(2), r.getString(3), r.getString(4), r.getInt(5)));
            }
        }
        return rows;
    }

    public List<ResultRow> results(int instructorId) throws SQLException {
        new StudentAttemptDao().finalizeExpiredAttemptsForInstructor(instructorId);
        String sql = "SELECT st.Students_id,st.name,st.Student_code,s.name,e.Title,s.Academic_Year,"
                + "e.Exam_id,e.Total_marks,e.end_DateTime FROM (TB_Exam e "
                + "INNER JOIN TB_Subject s ON e.Subject_idSubject=s.idSubject) "
                + "INNER JOIN TB_Students st ON s.Departments_department_id=st.Departments_department_id "
                + "AND s.Academic_Year=st.Academic_Year WHERE e.TB_Instructors_Doctor_id=? "
                + "ORDER BY s.name,e.Title,st.name";
        List<ResultRow> rows = new ArrayList<>();
        Map<String, Attempt> attempts = attempts(instructorId);
        LocalDateTime now = LocalDateTime.now();
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, instructorId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    int studentId = r.getInt(1), examId = r.getInt(7), year = r.getInt(6);
                    BigDecimal maximum = r.getBigDecimal(8);
                    LocalDateTime end = toLocal(r.getTimestamp(9));
                    Attempt attempt = attempts.get(key(examId, studentId));
                    String score = "—", attendance, outcome, grade = "—";
                    if (attempt != null && attempt.submitted()) {
                        attendance = "Attended";
                        if (attempt.score() == null) { score = "Submitted"; outcome = "Submitted"; }
                        else {
                            GradePolicy.Evaluation evaluation = GradePolicy.evaluate(attempt.score(), maximum);
                            score = format(attempt.score()) + " / " + format(maximum);
                            if (evaluation == null) outcome = "Submitted";
                            else {
                                score += " (" + evaluation.percentage().stripTrailingZeros().toPlainString() + "%)";
                                outcome = evaluation.outcome();
                                grade = evaluation.category();
                            }
                        }
                    } else if (attempt != null) {
                        attendance = "Attended"; outcome = "In Progress";
                    } else if (end != null && !now.isBefore(end)) {
                        attendance = "Absent"; outcome = "Absent";
                    } else {
                        attendance = "Not Started"; outcome = "Not Started";
                    }
                    rows.add(new ResultRow(examId, studentId, r.getString(2), r.getString(3), r.getString(4),
                            r.getString(5), year, score, attendance, outcome, grade));
                }
            }
        }
        return rows;
    }

    private Map<String, Attempt> attempts(int instructorId) throws SQLException {
        Map<String, Attempt> map = new HashMap<>();
        String sql = "SELECT a.Exam_Exam_id,a.TB_Students_Students_id,a.Submit_Time,a.Status,a.Score,a.Attempt_id "
                + "FROM TB_Exam_Attempts a INNER JOIN TB_Exam e ON a.Exam_Exam_id=e.Exam_id "
                + "WHERE e.TB_Instructors_Doctor_id=? ORDER BY a.Attempt_id";
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, instructorId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    boolean submitted = r.getTimestamp(3) != null;
                    String status = r.getString(4);
                    submitted |= status != null && "Submitted".equalsIgnoreCase(status.trim());
                    map.put(key(r.getInt(1), r.getInt(2)), new Attempt(submitted, r.getBigDecimal(5)));
                }
            }
        }
        return map;
    }

    private static String key(int examId, int studentId) { return examId + ":" + studentId; }
    private static LocalDateTime toLocal(Timestamp value) { return value == null ? null : value.toLocalDateTime(); }
    private static String format(BigDecimal value) { return value == null ? "0" : value.stripTrailingZeros().toPlainString(); }
}
