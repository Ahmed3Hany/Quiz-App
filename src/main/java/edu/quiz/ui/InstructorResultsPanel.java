package edu.quiz.ui;

import edu.quiz.dao.InstructorResultsDao;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/** Instructor gradebook with client-side filters over authorized exam results. */
public final class InstructorResultsPanel extends JPanel {
    private record ExamFilter(Integer id, String label) { @Override public String toString() { return label; } }
    private record SubjectFilter(Integer id, String label) { @Override public String toString() { return label; } }
    private record YearFilter(Integer year, String label) { @Override public String toString() { return label; } }
    private record TextFilter(String key, String label) { @Override public String toString() { return label; } }

    private final int instructorId;
    private final InstructorResultsDao dao = new InstructorResultsDao();
    private List<InstructorResultsDao.ResultRow> rows = List.of();
    private List<InstructorResultsDao.ExamChoice> examChoices = List.of();
    private final JComboBox<TextFilter> outcome = new JComboBox<>();
    private final JComboBox<SubjectFilter> subject = new JComboBox<>();
    private final JComboBox<ExamFilter> exam = new JComboBox<>();
    private final JComboBox<YearFilter> year = new JComboBox<>();
    private final JComboBox<TextFilter> grade = new JComboBox<>();
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{
            "Student name", "Student code", "Subject", "Exam", "Academic year", "Score", "Attendance", "Result", "Grade"
    }, 0) { @Override public boolean isCellEditable(int row, int column) { return false; } };

    public InstructorResultsPanel(int instructorId) {
        super(new BorderLayout(8, 8));
        this.instructorId = instructorId;
        setOpaque(false);
        Theme.filterCombo(outcome);
        Theme.filterCombo(subject);
        Theme.filterCombo(exam);
        Theme.filterCombo(year);
        Theme.filterCombo(grade);
        JPanel filters = new JPanel(new GridLayout(2, 3, 10, 8));
        filters.setOpaque(false);
        filters.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 0, 4, 0));
        filters.add(filterCell("Result", outcome));
        filters.add(filterCell("Subject", subject));
        filters.add(filterCell("Exam", exam));
        filters.add(filterCell("Academic year", year));
        filters.add(filterCell("Grade", grade));
        var refresh = Theme.button("Refresh results", false);
        JPanel refreshCell = new JPanel(new BorderLayout(0, 3));
        refreshCell.setOpaque(false);
        refreshCell.add(Theme.label(" ", 13, true, Theme.INK), BorderLayout.NORTH);
        JPanel refreshButtonRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        refreshButtonRow.setOpaque(false);
        refreshButtonRow.add(refresh);
        refreshCell.add(refreshButtonRow, BorderLayout.CENTER);
        filters.add(refreshCell);
        add(filters, BorderLayout.NORTH);

        JTable table = new JTable(model);
        table.setRowHeight(30);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
        table.setFillsViewportHeight(true);
        add(new JScrollPane(table), BorderLayout.CENTER);

        outcome.addItem(new TextFilter("ALL", "All results"));
        outcome.addItem(new TextFilter("PASS", "Pass"));
        outcome.addItem(new TextFilter("FAIL", "Fail"));
        outcome.addItem(new TextFilter("ABSENT", "Absent"));
        outcome.addItem(new TextFilter("IN_PROGRESS", "In Progress"));
        outcome.addItem(new TextFilter("NOT_STARTED", "Not Started"));
        year.addItem(new YearFilter(null, "All years"));
        for (int y = 1; y <= 4; y++) year.addItem(new YearFilter(y, "Year " + y));
        grade.addItem(new TextFilter("ALL", "All grades"));
        grade.addItem(new TextFilter("Fail", "Fail"));
        grade.addItem(new TextFilter("Good", "Good"));
        grade.addItem(new TextFilter("Very Good", "Very Good"));
        grade.addItem(new TextFilter("Excellent", "Excellent"));
        outcome.addActionListener(e -> applyFilters());
        subject.addActionListener(e -> updateExamChoices(examChoices));
        exam.addActionListener(e -> applyFilters());
        year.addActionListener(e -> applyFilters());
        grade.addActionListener(e -> applyFilters());
        refresh.addActionListener(e -> reload());
        reload();
    }

    private JPanel filterCell(String label, java.awt.Component control) {
        JPanel cell = new JPanel(new BorderLayout(0, 3));
        cell.setOpaque(false);
        JLabel title = Theme.label(label, 13, true, Theme.INK);
        cell.add(title, BorderLayout.NORTH);
        cell.add(control, BorderLayout.CENTER);
        return cell;
    }

    private void reload() {
        try {
            rows = dao.results(instructorId);
            List<InstructorResultsDao.ExamChoice> choices = dao.exams(instructorId);
            examChoices = choices;
            Object selected = subject.getSelectedItem();
            Integer selectedSubjectId = selected instanceof SubjectFilter f ? f.id() : null;
            subject.removeAllItems();
            subject.addItem(new SubjectFilter(null, "All subjects"));
            Map<Integer, String> subjects = new LinkedHashMap<>();
            for (var choice : choices) subjects.putIfAbsent(choice.subjectId(), choice.subject());
            for (var item : subjects.entrySet()) subject.addItem(new SubjectFilter(item.getKey(), item.getValue()));
            if (selectedSubjectId != null) for (int i = 0; i < subject.getItemCount(); i++)
                if (selectedSubjectId.equals(subject.getItemAt(i).id())) { subject.setSelectedIndex(i); break; }
            updateExamChoices(choices);
            applyFilters();
        } catch (SQLException ex) {
            rows = List.of(); model.setRowCount(0);
            model.addRow(new Object[]{"Could not load results. Check the database connection.", "", "", "", "", "", "", "", ""});
            System.err.println(ex.getMessage());
        }
    }

    private void updateExamChoices(List<InstructorResultsDao.ExamChoice> choices) {
        Object selected = exam.getSelectedItem();
        Integer selectedExamId = selected instanceof ExamFilter f ? f.id() : null;
        SubjectFilter selectedSubject = (SubjectFilter) subject.getSelectedItem();
        exam.removeAllItems();
        exam.addItem(new ExamFilter(null, "All exams"));
        for (var choice : choices) {
            if (selectedSubject == null || selectedSubject.id() == null || selectedSubject.id() == choice.subjectId())
                exam.addItem(new ExamFilter(choice.id(), choice.title()));
        }
        if (selectedExamId != null) for (int i = 0; i < exam.getItemCount(); i++)
            if (selectedExamId.equals(exam.getItemAt(i).id())) { exam.setSelectedIndex(i); break; }
    }

    private void applyFilters() {
        model.setRowCount(0);
        TextFilter selectedOutcome = (TextFilter) outcome.getSelectedItem();
        SubjectFilter selectedSubject = (SubjectFilter) subject.getSelectedItem();
        ExamFilter selectedExam = (ExamFilter) exam.getSelectedItem();
        YearFilter selectedYear = (YearFilter) year.getSelectedItem();
        TextFilter selectedGrade = (TextFilter) grade.getSelectedItem();
        int count = 0;
        for (var r : rows) {
            if (selectedExam != null && selectedExam.id() != null && r.examId() != selectedExam.id()) continue;
            if (selectedSubject != null && selectedSubject.id() != null && examChoices.stream()
                    .filter(choice -> choice.subjectId() == selectedSubject.id())
                    .noneMatch(choice -> choice.id() == r.examId())) continue;
            if (selectedYear != null && selectedYear.year() != null && r.year() != selectedYear.year()) continue;
            if (selectedGrade != null && !"ALL".equals(selectedGrade.key()) && !selectedGrade.key().equals(r.grade())) continue;
            if (selectedOutcome != null && !matchesOutcome(selectedOutcome.key(), r.outcome())) continue;
            model.addRow(new Object[]{r.studentName(), r.studentCode(), r.subject(), r.exam(), r.year(), r.score(), r.attendance(), r.outcome(), r.grade()});
            count++;
        }
        if (count == 0) model.addRow(new Object[]{"No students or results match these filters.", "", "", "", "", "", "", "", ""});
    }

    private static boolean matchesOutcome(String filter, String value) {
        return switch (filter) {
            case "PASS" -> "Pass".equals(value);
            case "FAIL" -> "Fail".equals(value);
            case "ABSENT" -> "Absent".equals(value);
            case "IN_PROGRESS" -> "In Progress".equals(value);
            case "NOT_STARTED" -> "Not Started".equals(value);
            default -> true;
        };
    }
}
