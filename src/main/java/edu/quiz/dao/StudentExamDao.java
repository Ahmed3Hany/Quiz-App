package edu.quiz.dao;

import edu.quiz.service.GradePolicy;
import edu.quiz.util.Db;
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

/** Loads exams assigned to the student's department and academic year. */
public final class StudentExamDao {
    public record ExamRow(int id, String subject, String title, LocalDateTime start, LocalDateTime end,
            int durationMinutes, String examStatus, String score, String outcome, String gradeCategory,
            Integer submittedAttemptId) {
        public boolean reviewable() { return submittedAttemptId != null; }
        public String scheduleStatus(LocalDateTime now) {
            if (end == null) return "Schedule incomplete";
            if (!now.isBefore(end)) return "Expired";
            if (start == null || !end.isAfter(start)) return "Schedule incomplete";
            if (now.isBefore(start)) return "Upcoming";
            return "In progress";
        }
    }

    private record AttemptSummary(int id, boolean submitted, java.math.BigDecimal score) {}

    public List<ExamRow> forStudent(int studentId) throws SQLException {
        new StudentAttemptDao().finalizeExpiredAttempts(studentId);
        Map<Integer, AttemptSummary> attempts = attemptsForStudent(studentId);
        String sql = "SELECT DISTINCT e.Exam_id,sb.name,e.Title,e.start_DateTime,e.end_DateTime,e.Duration_in_Min,e.status,e.Total_marks "
                + "FROM (TB_Exam e INNER JOIN TB_Subject sb ON e.Subject_idSubject=sb.idSubject) "
                + "INNER JOIN TB_Students st ON sb.Departments_department_id=st.Departments_department_id "
                + "WHERE st.Students_id=? AND sb.Academic_Year=st.Academic_Year "
                + "ORDER BY e.start_DateTime,sb.name,e.Title";
        List<ExamRow> rows = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        try (Connection c = Db.connect(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setInt(1, studentId);
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    int id = r.getInt(1);
                    LocalDateTime start = toLocal(r.getTimestamp(4));
                    LocalDateTime end = toLocal(r.getTimestamp(5));
                    AttemptSummary attempt = attempts.get(id);
                    String score;
                    String outcome;
                    String category = "—";
                    Integer attemptId = null;
                    if (attempt != null && attempt.submitted()) {
                        attemptId = attempt.id();
                        java.math.BigDecimal maximum = r.getBigDecimal(8);
                        score = attempt.score() == null ? "Submitted" : format(attempt.score())
                                + (maximum == null ? "" : " / " + format(maximum));
                        GradePolicy.Evaluation evaluation = GradePolicy.evaluate(attempt.score(), maximum);
                        if (evaluation == null) outcome = "Submitted";
                        else {
                            score += " (" + evaluation.percentage().stripTrailingZeros().toPlainString() + "%)";
                            outcome = evaluation.outcome();
                            category = evaluation.category();
                        }
                    } else if (attempt != null) {
                        score = "—";
                        outcome = "In Progress";
                    } else if (end != null && !now.isBefore(end)) {
                        score = "—";
                        outcome = "Absent";
                    } else {
                        score = "—";
                        outcome = "Not Started";
                    }
                    rows.add(new ExamRow(id, r.getString(2), r.getString(3), start, end,
                            r.getInt(6), r.getString(7), score, outcome, category, attemptId));
                }
            }
        }
        return rows;
    }

    private Map<Integer, AttemptSummary> attemptsForStudent(int studentId) throws SQLException {
        Map<Integer, AttemptSummary> result = new HashMap<>();
        String sql = "SELECT Attempt_id,Exam_Exam_id,Submit_Time,Status,Score FROM TB_Exam_Attempts "
                + "WHERE TB_Students_Students_id=? ORDER BY Attempt_id";
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, studentId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    int attemptId = r.getInt(1), examId = r.getInt(2);
                    boolean submitted = r.getTimestamp(3) != null;
                    String status = r.getString(4);
                    submitted |= status != null && "Submitted".equalsIgnoreCase(status.trim());
                    AttemptSummary existing = result.get(examId);
                    if (existing == null || (submitted && !existing.submitted()) || submitted == existing.submitted())
                        result.put(examId, new AttemptSummary(attemptId, submitted, r.getBigDecimal(5)));
                }
            }
        }
        return result;
    }

    private static LocalDateTime toLocal(Timestamp value) {
        return value == null ? null : value.toLocalDateTime();
    }

    private static String format(java.math.BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
