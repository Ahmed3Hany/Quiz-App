package edu.quiz.dao;

import edu.quiz.util.Db;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Student attempt lifecycle and answer persistence, scoped to the signed-in student. */
public final class StudentAttemptDao {
    public record Option(int id, String text) {}
    public record Question(int id, String text, String type, BigDecimal marks, int order, List<Option> options) {}
    public record Answer(String text, Integer optionId) {}
    public record Session(int examId, String examTitle, int attemptId, LocalDateTime deadline,
            List<Question> questions, Map<Integer, Answer> answers) {}
    public record SubmitResult(BigDecimal score, boolean automatic) {}
    public record ReviewItem(int order, String question, BigDecimal maximumMarks, String studentAnswer,
            String correctAnswer, String result, BigDecimal marksAwarded) {}
    public record Review(int examId, String examTitle, BigDecimal score, BigDecimal totalMarks,
            List<ReviewItem> questions) {}

    private record Exam(int id, String title, int duration, LocalDateTime start, LocalDateTime end, boolean shuffle) {}
    private record Attempt(int id, LocalDateTime start, LocalDateTime deadline) {}

    public Session startOrResume(int studentId, int examId) throws SQLException {
        Exam exam = eligibleExam(studentId, examId);
        Attempt attempt = latestAttempt(studentId, examId);
        LocalDateTime now = LocalDateTime.now();
        List<Question> questions;

        if (attempt != null) {
            LocalDateTime deadline = deadline(attempt.start(), exam);
            if (!now.isBefore(deadline)) {
                markSubmitted(studentId, attempt.id(), deadline);
                throw new IllegalArgumentException("The exam time has ended. Your attempt was submitted automatically.");
            }
            attempt = new Attempt(attempt.id(), attempt.start(), deadline);
            questions = loadQuestions(examId, exam.shuffle());
        } else {
            validateCanStart(exam, now);
            questions = loadQuestions(examId, exam.shuffle());
            if (questions.isEmpty()) throw new IllegalArgumentException("This exam has no questions yet.");
            attempt = createAttempt(studentId, examId, now);
            attempt = new Attempt(attempt.id(), attempt.start(), deadline(attempt.start(), exam));
        }

        if (questions.isEmpty()) throw new IllegalArgumentException("This exam has no questions available.");
        Map<Integer, Answer> answers = loadAnswers(attempt.id());
        return new Session(examId, exam.title(), attempt.id(), attempt.deadline(), questions, answers);
    }

    public void saveAnswer(int studentId, int attemptId, int questionId, String answerText,
            Integer optionId) throws SQLException {
        Attempt attempt = activeAttempt(studentId, attemptId);
        if (!LocalDateTime.now().isBefore(attempt.deadline())) {
            markSubmitted(studentId, attemptId, attempt.deadline());
            throw new IllegalArgumentException("The exam time has ended. Your attempt was submitted automatically.");
        }

        int examId = attemptExamId(studentId, attemptId);
        BigDecimal marksAwarded = null;
        String textToSave = answerText;
        if (optionId != null) {
            String sql = "SELECT q.Marks,o.Is_Correct FROM TB_Exams_Questions q "
                    + "INNER JOIN TB_Question_Option o ON q.Question_id=o.TB_Exams_Questions_Question_id "
                    + "WHERE q.Question_id=? AND q.TB_Exam_Exam_id=? AND o.Option_id=?";
            try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
                p.setInt(1, questionId); p.setInt(2, examId); p.setInt(3, optionId);
                try (ResultSet r = p.executeQuery()) {
                    if (!r.next()) throw new IllegalArgumentException("This option does not belong to the selected question.");
                    BigDecimal questionMarks = r.getBigDecimal(1);
                    marksAwarded = r.getBoolean(2) ? questionMarks : BigDecimal.ZERO;
                }
            }
            textToSave = null;
        } else {
            String sql = "SELECT Marks FROM TB_Exams_Questions WHERE Question_id=? AND TB_Exam_Exam_id=?";
            try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
                p.setInt(1, questionId); p.setInt(2, examId);
                try (ResultSet r = p.executeQuery()) {
                    if (!r.next()) throw new IllegalArgumentException("This question does not belong to the active exam.");
                }
            }
        }

        Integer answerId = existingAnswerId(attemptId, questionId);
        String sql = answerId == null
                ? "INSERT INTO Student_Answers (Answer_Text,Marks_Awarded,TB_Exam_Attempts_Attempt_id,TB_Exams_Questions_Question_id,TB_Question_Option_Option_id) VALUES (?,?,?,?,?)"
                : "UPDATE Student_Answers SET Answer_Text=?,Marks_Awarded=?,TB_Exam_Attempts_Attempt_id=?,TB_Exams_Questions_Question_id=?,TB_Question_Option_Option_id=? WHERE Answers_id=?";
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            if (textToSave == null) p.setNull(1, Types.LONGVARCHAR); else p.setString(1, textToSave);
            if (marksAwarded == null) p.setNull(2, Types.DECIMAL); else p.setBigDecimal(2, marksAwarded);
            p.setInt(3, attemptId); p.setInt(4, questionId);
            if (optionId == null) p.setNull(5, Types.INTEGER); else p.setInt(5, optionId);
            if (answerId != null) p.setInt(6, answerId);
            p.executeUpdate();
        }
    }

    public SubmitResult submit(int studentId, int attemptId) throws SQLException {
        Attempt attempt = activeAttempt(studentId, attemptId);
        LocalDateTime now = LocalDateTime.now();
        boolean automatic = !now.isBefore(attempt.deadline());
        LocalDateTime submittedAt = automatic ? attempt.deadline() : now;
        return markSubmitted(studentId, attemptId, submittedAt, automatic);
    }

    /** Completes timed-out attempts before the student results list is displayed. */
    public void finalizeExpiredAttempts(int studentId) throws SQLException {
        String sql = "SELECT a.Attempt_id,a.Start_Time,e.Duration_in_Min,e.end_DateTime,a.Status "
                + "FROM TB_Exam_Attempts a INNER JOIN TB_Exam e ON a.Exam_Exam_id=e.Exam_id "
                + "WHERE a.TB_Students_Students_id=? AND a.Submit_Time IS NULL ORDER BY a.Attempt_id";
        List<Attempt> expired = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, studentId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    String status = r.getString(5);
                    if (status != null && "Submitted".equalsIgnoreCase(status.trim())) continue;
                    LocalDateTime start = toLocal(r.getTimestamp(2));
                    int duration = r.getInt(3);
                    boolean durationMissing = r.wasNull();
                    LocalDateTime end = toLocal(r.getTimestamp(4));
                    if (start == null || durationMissing || duration <= 0 || end == null) continue;
                    LocalDateTime durationEnd = start.plusMinutes(duration);
                    LocalDateTime deadline = durationEnd.isBefore(end) ? durationEnd : end;
                    if (!now.isBefore(deadline)) expired.add(new Attempt(r.getInt(1), start, deadline));
                }
            }
        }
        for (Attempt attempt : expired) markSubmitted(studentId, attempt.id(), attempt.deadline());
    }

    /** Completes timed-out attempts belonging to exams owned by an instructor. */
    public void finalizeExpiredAttemptsForInstructor(int instructorId) throws SQLException {
        record Expired(int studentId, int attemptId, LocalDateTime deadline) {}
        String sql = "SELECT a.Attempt_id,a.TB_Students_Students_id,a.Start_Time,e.Duration_in_Min,e.end_DateTime,a.Status "
                + "FROM TB_Exam_Attempts a INNER JOIN TB_Exam e ON a.Exam_Exam_id=e.Exam_id "
                + "WHERE e.TB_Instructors_Doctor_id=? AND a.Submit_Time IS NULL ORDER BY a.Attempt_id";
        List<Expired> expired = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, instructorId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    String status = r.getString(6);
                    if (status != null && "Submitted".equalsIgnoreCase(status.trim())) continue;
                    LocalDateTime start = toLocal(r.getTimestamp(3));
                    int duration = r.getInt(4);
                    boolean durationMissing = r.wasNull();
                    LocalDateTime end = toLocal(r.getTimestamp(5));
                    if (start == null || durationMissing || duration <= 0 || end == null) continue;
                    LocalDateTime durationEnd = start.plusMinutes(duration);
                    LocalDateTime deadline = durationEnd.isBefore(end) ? durationEnd : end;
                    if (!now.isBefore(deadline)) expired.add(new Expired(r.getInt(2), r.getInt(1), deadline));
                }
            }
        }
        for (Expired attempt : expired) markSubmitted(attempt.studentId(), attempt.attemptId(), attempt.deadline());
    }

    /** Returns detailed review data only for a submitted attempt belonging to this student. */
    public Review reviewSubmittedAttempt(int studentId, int attemptId) throws SQLException {
        String sql = "SELECT a.Score,e.Exam_id,e.Title,e.Total_marks "
                + "FROM ((TB_Exam_Attempts a INNER JOIN TB_Exam e ON a.Exam_Exam_id=e.Exam_id) "
                + "INNER JOIN TB_Subject sb ON e.Subject_idSubject=sb.idSubject) "
                + "INNER JOIN TB_Students st ON a.TB_Students_Students_id=st.Students_id "
                + "WHERE a.Attempt_id=? AND a.TB_Students_Students_id=? "
                + "AND (a.Submit_Time IS NOT NULL OR UCASE(TRIM(a.Status))='SUBMITTED') "
                + "AND sb.Departments_department_id=st.Departments_department_id AND sb.Academic_Year=st.Academic_Year";
        BigDecimal score;
        int examId;
        String title;
        BigDecimal total;
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, attemptId); p.setInt(2, studentId);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) throw new IllegalArgumentException("Review is available only for your submitted exams.");
                score = r.getBigDecimal(1); examId = r.getInt(2); title = r.getString(3);
                total = BigDecimal.valueOf(r.getDouble(4));
            }
        }

        List<Question> questions = loadQuestions(examId, false);
        Map<Integer, ReviewAnswer> answers = loadReviewAnswers(attemptId);
        Map<Integer, List<ReviewOption>> options = loadReviewOptions(examId);
        List<ReviewItem> items = new ArrayList<>();
        for (Question question : questions) {
            ReviewAnswer answer = answers.get(question.id());
            List<ReviewOption> choices = options.getOrDefault(question.id(), List.of());
            List<String> correctChoices = choices.stream().filter(ReviewOption::correct).map(ReviewOption::text).toList();
            String correctAnswer = String.join("; ", correctChoices);
            String studentAnswer = "No answer";
            String result = "Not answered";
            BigDecimal awarded = answer == null ? BigDecimal.ZERO : answer.marksAwarded();
            if (answer != null && answer.optionId() != null) {
                ReviewOption selected = choices.stream().filter(option -> option.id() == answer.optionId()).findFirst().orElse(null);
                if (selected != null) {
                    studentAnswer = selected.text();
                    result = selected.correct() ? "Correct" : "Incorrect";
                    if (awarded == null) awarded = selected.correct() ? question.marks() : BigDecimal.ZERO;
                } else {
                    studentAnswer = "Selected option unavailable";
                    result = "Incorrect";
                    if (awarded == null) awarded = BigDecimal.ZERO;
                }
            } else if (answer != null && answer.text() != null && !answer.text().isBlank()) {
                studentAnswer = answer.text();
                if (answer.marksAwarded() == null) {
                    result = "Not auto-graded";
                } else if (answer.marksAwarded().signum() == 0) {
                    result = "Incorrect";
                } else if (question.marks() != null && answer.marksAwarded().compareTo(question.marks()) >= 0) {
                    result = "Correct";
                } else {
                    result = "Partially correct";
                }
            }
            items.add(new ReviewItem(question.order(), question.text(), question.marks(), studentAnswer,
                    correctAnswer, result, awarded));
        }
        return new Review(examId, title, score == null ? BigDecimal.ZERO : score, total, List.copyOf(items));
    }

    private Exam eligibleExam(int studentId, int examId) throws SQLException {
        String sql = "SELECT e.Exam_id,e.Title,e.Duration_in_Min,e.start_DateTime,e.end_DateTime,e.Shuffle_Questions "
                + "FROM (TB_Exam e INNER JOIN TB_Subject sb ON e.Subject_idSubject=sb.idSubject) "
                + "INNER JOIN TB_Students st ON sb.Departments_department_id=st.Departments_department_id "
                + "WHERE e.Exam_id=? AND st.Students_id=? AND sb.Academic_Year=st.Academic_Year";
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, examId); p.setInt(2, studentId);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) throw new IllegalArgumentException("This exam is not assigned to your department and academic year.");
                int duration = r.getInt(3);
                if (r.wasNull()) duration = 0;
                return new Exam(r.getInt(1), r.getString(2), duration, toLocal(r.getTimestamp(4)),
                        toLocal(r.getTimestamp(5)), r.getBoolean(6));
            }
        }
    }

    private Attempt latestAttempt(int studentId, int examId) throws SQLException {
        String sql = "SELECT Attempt_id,Start_Time,Submit_Time,Status FROM TB_Exam_Attempts "
                + "WHERE Exam_Exam_id=? AND TB_Students_Students_id=? ORDER BY Attempt_id DESC";
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, examId); p.setInt(2, studentId);
            try (ResultSet r = p.executeQuery()) {
                Attempt latest = null;
                while (r.next()) {
                    int id = r.getInt(1);
                    LocalDateTime start = toLocal(r.getTimestamp(2));
                    LocalDateTime submit = toLocal(r.getTimestamp(3));
                    String status = r.getString(4);
                    if (submit != null || (status != null && "Submitted".equalsIgnoreCase(status.trim())))
                        throw new IllegalArgumentException("You have already submitted this exam.");
                    if (latest == null) latest = new Attempt(id, start, null);
                }
                return latest;
            }
        }
    }

    private Attempt createAttempt(int studentId, int examId, LocalDateTime start) throws SQLException {
        String sql = "INSERT INTO TB_Exam_Attempts (Start_Time,Submit_Time,Score,Status,Warnings_Count,Exam_Exam_id,TB_Students_Students_id) VALUES (?,NULL,0,?,0,?,?)";
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setTimestamp(1, Timestamp.valueOf(start)); p.setString(2, "In Progress");
            p.setInt(3, examId); p.setInt(4, studentId);
            if (p.executeUpdate() != 1) throw new SQLException("Could not start the exam attempt.");
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT @@IDENTITY")) {
                if (r.next()) return new Attempt(r.getInt(1), start, null);
            }
        }
        throw new SQLException("The attempt was created but its identifier could not be read.");
    }

    private void validateCanStart(Exam exam, LocalDateTime now) {
        if (exam.duration() <= 0 || exam.start() == null || exam.end() == null || !exam.end().isAfter(exam.start()))
            throw new IllegalArgumentException("This exam does not have a valid schedule.");
        if (now.isBefore(exam.start())) throw new IllegalArgumentException("This exam has not started yet.");
        if (!now.isBefore(exam.end())) throw new IllegalArgumentException("This exam is no longer available.");
    }

    private LocalDateTime deadline(LocalDateTime attemptStart, Exam exam) {
        if (attemptStart == null || exam.duration() <= 0 || exam.end() == null)
            throw new IllegalArgumentException("The exam attempt has an invalid schedule.");
        LocalDateTime durationEnd = attemptStart.plusMinutes(exam.duration());
        return durationEnd.isBefore(exam.end()) ? durationEnd : exam.end();
    }

    private Attempt activeAttempt(int studentId, int attemptId) throws SQLException {
        String sql = "SELECT a.Start_Time,a.Submit_Time,a.Status,e.Exam_id,e.Duration_in_Min,e.end_DateTime "
                + "FROM (TB_Exam_Attempts a INNER JOIN TB_Exam e ON a.Exam_Exam_id=e.Exam_id) "
                + "INNER JOIN TB_Students st ON a.TB_Students_Students_id=st.Students_id "
                + "WHERE a.Attempt_id=? AND a.TB_Students_Students_id=? "
                + "AND e.Subject_idSubject IN (SELECT s.idSubject FROM TB_Subject s WHERE s.Departments_department_id=st.Departments_department_id AND s.Academic_Year=st.Academic_Year)";
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, attemptId); p.setInt(2, studentId);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) throw new IllegalArgumentException("This exam attempt is not available to your account.");
                LocalDateTime submitted = toLocal(r.getTimestamp(2));
                String status = r.getString(3);
                if (submitted != null || (status != null && "Submitted".equalsIgnoreCase(status.trim())))
                    throw new IllegalArgumentException("This exam attempt has already been submitted.");
                LocalDateTime start = toLocal(r.getTimestamp(1));
                int duration = r.getInt(5);
                LocalDateTime end = toLocal(r.getTimestamp(6));
                if (start == null || duration <= 0 || end == null)
                    throw new IllegalArgumentException("The exam attempt has an invalid schedule.");
                LocalDateTime durationEnd = start.plusMinutes(duration);
                LocalDateTime deadline = durationEnd.isBefore(end) ? durationEnd : end;
                return new Attempt(attemptId, start, deadline);
            }
        }
    }

    private int attemptExamId(int studentId, int attemptId) throws SQLException {
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(
                "SELECT Exam_Exam_id FROM TB_Exam_Attempts WHERE Attempt_id=? AND TB_Students_Students_id=?")) {
            p.setInt(1, attemptId); p.setInt(2, studentId);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) throw new IllegalArgumentException("This exam attempt is not available to your account.");
                return r.getInt(1);
            }
        }
    }

    private List<Question> loadQuestions(int examId, boolean shuffle) throws SQLException {
        String sql = "SELECT q.Question_id,q.Question_TXT,q.Question_Type,q.Marks,q.Question_Order,o.Option_id,o.Option_Text "
                + "FROM TB_Exams_Questions q LEFT JOIN TB_Question_Option o "
                + "ON q.Question_id=o.TB_Exams_Questions_Question_id WHERE q.TB_Exam_Exam_id=? "
                + "ORDER BY q.Question_Order,q.Question_id,o.Option_id";
        Map<Integer, QuestionBuilder> grouped = new LinkedHashMap<>();
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, examId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    int id = r.getInt(1);
                    QuestionBuilder question = grouped.get(id);
                    if (question == null) {
                        question = new QuestionBuilder(id, r.getString(2), r.getString(3),
                                r.getBigDecimal(4), r.getInt(5));
                        grouped.put(id, question);
                    }
                    int optionId = r.getInt(6);
                    if (!r.wasNull()) question.options.add(new Option(optionId, r.getString(7)));
                }
            }
        }
        List<Question> result = new ArrayList<>();
        for (QuestionBuilder q : grouped.values()) result.add(q.build());
        if (shuffle) Collections.shuffle(result);
        return result;
    }

    private Map<Integer, Answer> loadAnswers(int attemptId) throws SQLException {
        Map<Integer, Answer> answers = new LinkedHashMap<>();
        String sql = "SELECT TB_Exams_Questions_Question_id,Answer_Text,TB_Question_Option_Option_id "
                + "FROM Student_Answers WHERE TB_Exam_Attempts_Attempt_id=? ORDER BY Answers_id";
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, attemptId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    int option = r.getInt(3); Integer optionId = r.wasNull() ? null : option;
                    answers.put(r.getInt(1), new Answer(r.getString(2), optionId));
                }
            }
        }
        return answers;
    }

    private Map<Integer, ReviewAnswer> loadReviewAnswers(int attemptId) throws SQLException {
        Map<Integer, ReviewAnswer> answers = new LinkedHashMap<>();
        String sql = "SELECT TB_Exams_Questions_Question_id,Answer_Text,TB_Question_Option_Option_id,Marks_Awarded "
                + "FROM Student_Answers WHERE TB_Exam_Attempts_Attempt_id=? ORDER BY Answers_id";
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, attemptId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    int option = r.getInt(3); Integer optionId = r.wasNull() ? null : option;
                    answers.put(r.getInt(1), new ReviewAnswer(r.getString(2), optionId, r.getBigDecimal(4)));
                }
            }
        }
        return answers;
    }

    private Map<Integer, List<ReviewOption>> loadReviewOptions(int examId) throws SQLException {
        Map<Integer, List<ReviewOption>> options = new LinkedHashMap<>();
        String sql = "SELECT o.Option_id,o.TB_Exams_Questions_Question_id,o.Option_Text,o.Is_Correct "
                + "FROM TB_Question_Option o INNER JOIN TB_Exams_Questions q "
                + "ON o.TB_Exams_Questions_Question_id=q.Question_id "
                + "WHERE q.TB_Exam_Exam_id=? ORDER BY q.Question_Order,o.Option_id";
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, examId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) options.computeIfAbsent(r.getInt(2), key -> new ArrayList<>())
                        .add(new ReviewOption(r.getInt(1), r.getString(3), r.getBoolean(4)));
            }
        }
        return options;
    }

    private Integer existingAnswerId(int attemptId, int questionId) throws SQLException {
        String sql = "SELECT Answers_id FROM Student_Answers WHERE TB_Exam_Attempts_Attempt_id=? AND TB_Exams_Questions_Question_id=? ORDER BY Answers_id";
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, attemptId); p.setInt(2, questionId);
            try (ResultSet r = p.executeQuery()) { return r.next() ? r.getInt(1) : null; }
        }
    }

    private SubmitResult markSubmitted(int studentId, int attemptId, LocalDateTime submittedAt) throws SQLException {
        return markSubmitted(studentId, attemptId, submittedAt, true);
    }

    private SubmitResult markSubmitted(int studentId, int attemptId, LocalDateTime submittedAt,
            boolean automatic) throws SQLException {
        BigDecimal score;
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(
                "SELECT SUM(Marks_Awarded) FROM Student_Answers WHERE TB_Exam_Attempts_Attempt_id=?")) {
            p.setInt(1, attemptId);
            try (ResultSet r = p.executeQuery()) { r.next(); score = r.getBigDecimal(1); }
        }
        if (score == null) score = BigDecimal.ZERO;
        String sql = "UPDATE TB_Exam_Attempts SET Submit_Time=?,Score=?,Status='Submitted' WHERE Attempt_id=? AND TB_Students_Students_id=? AND Submit_Time IS NULL";
        try (Connection c = Db.connect(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setTimestamp(1, Timestamp.valueOf(submittedAt)); p.setBigDecimal(2, score);
            p.setInt(3, attemptId); p.setInt(4, studentId);
            if (p.executeUpdate() != 1) throw new IllegalArgumentException("This exam attempt has already been submitted.");
        }
        return new SubmitResult(score, automatic);
    }

    private static LocalDateTime toLocal(Timestamp value) { return value == null ? null : value.toLocalDateTime(); }
    private record ReviewAnswer(String text, Integer optionId, BigDecimal marksAwarded) {}
    private record ReviewOption(int id, String text, boolean correct) {}
    private static final class QuestionBuilder {
        final int id; final String text; final String type; final BigDecimal marks; final int order;
        final List<Option> options = new ArrayList<>();
        QuestionBuilder(int id, String text, String type, BigDecimal marks, int order) {
            this.id=id; this.text=text; this.type=type; this.marks=marks; this.order=order;
        }
        Question build() { return new Question(id,text,type,marks,order,List.copyOf(options)); }
    }
}
