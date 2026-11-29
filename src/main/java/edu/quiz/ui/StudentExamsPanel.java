package edu.quiz.ui;

import edu.quiz.dao.StudentExamDao;
import edu.quiz.dao.StudentAttemptDao;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/** Student's exams for the department and academic year on their account. */
public final class StudentExamsPanel extends JPanel {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final int studentId;
    private final StudentExamDao dao = new StudentExamDao();
    private final JTable table;
    private final JButton startButton;
    private final JButton reviewButton;
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"Exam ID", "Attempt ID", "Reviewable", "Subject", "Exam", "Start", "End", "Schedule", "Exam status", "Score", "Result", "Grade"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };

    public StudentExamsPanel(int studentId) {
        super(new BorderLayout(8, 8));
        this.studentId = studentId;
        setOpaque(false);

        table = new JTable(model);
        table.setRowHeight(30);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(false);
        table.removeColumn(table.getColumnModel().getColumn(2));
        table.removeColumn(table.getColumnModel().getColumn(1));
        table.removeColumn(table.getColumnModel().getColumn(0));
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        startButton = Theme.button("Start / resume selected exam", true);
        startButton.setEnabled(false);
        startButton.addActionListener(e -> openSelected());
        reviewButton = Theme.button("Review submitted exam", false);
        reviewButton.setEnabled(false);
        reviewButton.addActionListener(e -> reviewSelected());
        JButton refresh = Theme.button("Refresh exams", false);
        refresh.addActionListener(e -> reload());
        actions.add(startButton);
        actions.add(reviewButton);
        actions.add(refresh);
        add(actions, BorderLayout.SOUTH);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateReviewButton();
        });
        reload();
    }

    private void openSelected() {
        int selected = table.getSelectedRow();
        if (selected < 0) {
            Theme.error(this, "Select an exam first.");
            return;
        }
        int modelRow = table.convertRowIndexToModel(selected);
        Object value = model.getValueAt(modelRow, 0);
        if (!(value instanceof Integer examId)) {
            Theme.error(this, "Select an exam row, not the empty-state message.");
            return;
        }
        try {
            StudentAttemptDao.Session session = new StudentAttemptDao().startOrResume(studentId, examId);
            new StudentExamFrame(studentId, session, this::reload).setVisible(true);
        } catch (IllegalArgumentException ex) {
            Theme.error(this, ex.getMessage());
        } catch (SQLException ex) {
            Theme.error(this, "The exam could not be opened. Check the database connection.");
            System.err.println(ex.getMessage());
        }
    }

    private void reviewSelected() {
        int selected = table.getSelectedRow();
        if (selected < 0) return;
        int modelRow = table.convertRowIndexToModel(selected);
        Object value = model.getValueAt(modelRow, 1);
        if (!(value instanceof Integer attemptId) || !Boolean.TRUE.equals(model.getValueAt(modelRow, 2))) {
            Theme.error(this, "Review is available only after this exam has been submitted.");
            return;
        }
        try {
            var review = new StudentAttemptDao().reviewSubmittedAttempt(studentId, attemptId);
            new StudentExamReviewFrame(review).setVisible(true);
        } catch (IllegalArgumentException ex) {
            Theme.error(this, ex.getMessage());
        } catch (SQLException ex) {
            Theme.error(this, "The submitted exam review could not be loaded.");
            System.err.println(ex.getMessage());
        }
    }

    private void updateReviewButton() {
        int selected = table.getSelectedRow();
        if (selected < 0) { startButton.setEnabled(false); reviewButton.setEnabled(false); return; }
        int row = table.convertRowIndexToModel(selected);
        boolean validExam = model.getValueAt(row, 0) instanceof Integer;
        boolean submitted = Boolean.TRUE.equals(model.getValueAt(row, 2));
        startButton.setEnabled(validExam && !submitted);
        reviewButton.setEnabled(validExam && submitted);
    }

    private void reload() {
        model.setRowCount(0);
        try {
            List<StudentExamDao.ExamRow> exams = dao.forStudent(studentId);
            LocalDateTime now = LocalDateTime.now();
            for (StudentExamDao.ExamRow exam : exams) {
                model.addRow(new Object[]{exam.id(), exam.submittedAttemptId(), exam.reviewable(), exam.subject(), exam.title(),
                        format(exam.start()), format(exam.end()), exam.scheduleStatus(now),
                        exam.examStatus() == null ? "Not set" : exam.examStatus(), exam.score(), exam.outcome(), exam.gradeCategory()});
            }
            if (exams.isEmpty()) {
                model.addRow(new Object[]{null, null, false, "", "No exams match your department and academic year", "", "", "", "", "", "", ""});
            }
        } catch (SQLException ex) {
            model.addRow(new Object[]{null, null, false, "", "Exams could not be loaded. Check the database connection.", "", "", "", "", "", "", ""});
            System.err.println(ex.getMessage());
        }
        updateReviewButton();
    }

    private static String format(LocalDateTime value) {
        return value == null ? "Not set" : value.format(DATE_FORMAT);
    }
}
