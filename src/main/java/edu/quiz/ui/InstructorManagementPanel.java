package edu.quiz.ui;

import edu.quiz.dao.InstructorManagementDao;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Exam, question and option tools for the signed-in instructor. */
public final class InstructorManagementPanel extends JPanel {
    private final int instructorId;
    private final InstructorManagementDao dao = new InstructorManagementDao();

    private record YearFilter(Integer year, String label) {
        @Override public String toString() { return label; }
    }

    public InstructorManagementPanel(int instructorId) {
        super(new BorderLayout());
        this.instructorId = instructorId;
        setBackground(Theme.BG);
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("Segoe UI", Font.BOLD, 13));
        tabs.addTab("Exams", new ExamsView());
        tabs.addTab("Questions", new QuestionsView());
        tabs.addTab("Answer Options", new OptionsView());
        tabs.addTab("Student Results", new InstructorResultsPanel(instructorId));
        add(tabs);
    }

    private abstract class TableView extends JPanel {
        final DefaultTableModel model;
        final JTable table;

        TableView(String... columns) {
            super(new BorderLayout(8, 8));
            setBackground(Color.WHITE);
            setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
            model = new DefaultTableModel(columns, 0) {
                @Override public boolean isCellEditable(int row, int column) { return false; }
            };
            table = new JTable(model);
            table.setRowHeight(28);
            table.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
            add(new JScrollPane(table), BorderLayout.CENTER);
        }

        JButton addButton(JPanel actions, String text, boolean primary, Runnable action) {
            JButton button = Theme.button(text, primary);
            actions.add(button);
            button.addActionListener(e -> action.run());
            return button;
        }

        void message(String message) { Theme.error(this, message); }

        void confirmDelete(String prompt, Runnable action) {
            if (JOptionPane.showConfirmDialog(this, prompt, "Confirm deletion", JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION) action.run();
        }
    }

    private final class ExamsView extends TableView {
        private List<InstructorManagementDao.ExamRow> rows = List.of();
        private final JComboBox<YearFilter> yearFilter = new JComboBox<>();

        ExamsView() {
            super("ID", "Title", "Subject", "Duration (min)", "Start", "End", "Total marks", "Status", "Shuffle");
            Theme.filterCombo(yearFilter);
            JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
            filters.setOpaque(false);
            filters.add(Theme.label("Academic year", 13, true, Theme.INK));
            yearFilter.addItem(new YearFilter(null, "All years"));
            for (int year = 1; year <= 4; year++) yearFilter.addItem(new YearFilter(year, "Year " + year));
            yearFilter.addItem(new YearFilter(0, "Year not assigned"));
            filters.add(yearFilter);
            add(filters, BorderLayout.NORTH);

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            actions.setOpaque(false);
            add(actions, BorderLayout.SOUTH);
            addButton(actions, "Create exam", true, () -> edit(null));
            addButton(actions, "Edit", false, () -> { Integer id = selectedId(); if (id != null) edit(id); });
            addButton(actions, "Delete", false, this::deleteSelected);
            addButton(actions, "Refresh", false, this::reload);
            yearFilter.addActionListener(e -> reload());
            reload();
        }

        private Integer selectedId() {
            int row = table.getSelectedRow();
            if (row < 0) { message("Select an exam first."); return null; }
            Object value = model.getValueAt(row, 0);
            if (!(value instanceof Integer)) { message("No exams match this academic-year filter."); return null; }
            return (Integer) value;
        }

        private void reload() {
            model.setRowCount(0);
            try {
                rows = dao.exams(instructorId);
                YearFilter selected = (YearFilter) yearFilter.getSelectedItem();
                for (var exam : rows) {
                    if (selected != null && selected.year() != null && exam.academicYear() != selected.year()) continue;
                    model.addRow(new Object[]{exam.id(), exam.title(), exam.subjectName(), exam.duration(),
                            format(exam.start()), format(exam.end()), exam.totalMarks(), exam.status(), exam.shuffle() ? "Yes" : "No"});
                }
                if (model.getRowCount() == 0)
                    model.addRow(new Object[]{"", "No exams for this year", "Create an exam after a subject is assigned to you", "", "", "", "", "", ""});
            } catch (SQLException ex) {
                message("Could not load your exams.");
                System.err.println(ex.getMessage());
            }
        }

        private void edit(Integer id) {
            List<InstructorManagementDao.Choice> subjects;
            try { subjects = dao.subjects(instructorId); }
            catch (SQLException ex) { message("Could not load your assigned subjects."); return; }
            if (subjects.isEmpty()) {
                message("No subject with an academic year is assigned to this instructor. Ask an administrator to set a subject year and assign it in Instructor Subjects.");
                return;
            }
            InstructorManagementDao.ExamRow current = id == null ? null : rows.stream().filter(e -> e.id() == id).findFirst().orElse(null);
            if (id != null && current == null) return;

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints g = constraints();
            JTextField title = field(current == null ? "" : current.title());
            JComboBox<InstructorManagementDao.Choice> subject = combo(subjects, current == null ? null : current.subjectId());
            int initialDuration = current == null ? 60 : current.duration();
            JSpinner duration = new JSpinner(new SpinnerNumberModel(initialDuration, 1, 1440, 5));
            duration.setEditor(new JSpinner.NumberEditor(duration, "0"));
            LocalDateTime initialStart = current == null ? LocalDateTime.now().plusHours(1).withSecond(0).withNano(0) : current.start();
            DateTimePicker start = new DateTimePicker(initialStart);
            JLabel endPreview = Theme.label(format(start.getDateTime().plusMinutes(initialDuration)), 14, false, Theme.INK);
            Runnable updateEnd = () -> endPreview.setText(format(start.getDateTime().plusMinutes(((Number) duration.getValue()).longValue())));
            start.addChangeListener(e -> updateEnd.run());
            duration.addChangeListener(e -> updateEnd.run());
            JTextField marks = field(current == null ? "100" : Double.toString(current.totalMarks()));
            JTextField status = field(current == null ? "Draft" : current.status());
            JCheckBox shuffle = new JCheckBox("Shuffle questions", current != null && current.shuffle());
            shuffle.setOpaque(false);

            addField(form, g, "Title", title);
            addField(form, g, "Subject", subject);
            addField(form, g, "Start date and time", start);
            addField(form, g, "Duration (minutes)", duration);
            addField(form, g, "End time (calculated)", endPreview);
            addField(form, g, "Total marks", marks);
            addField(form, g, "Status", status);
            addField(form, g, "Question shuffle", shuffle);

            Theme.styleDialogForm(form, 650);
            if (JOptionPane.showConfirmDialog(this, new JScrollPane(form), id == null ? "Create exam" : "Edit exam",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            try {
                int minutes = ((Number) duration.getValue()).intValue();
                double total = Double.parseDouble(marks.getText().trim());
                var selected = (InstructorManagementDao.Choice) subject.getSelectedItem();
                if (selected == null) throw new IllegalArgumentException("Choose a subject.");
                LocalDateTime startAt = start.getDateTime();
                dao.saveExam(instructorId, id, title.getText(), selected.id(), minutes, startAt,
                        startAt.plusMinutes(minutes), total, status.getText(), shuffle.isSelected());
                reload();
            } catch (NumberFormatException ex) {
                message("Enter a valid total mark value.");
            } catch (IllegalArgumentException ex) {
                message(ex.getMessage());
            } catch (SQLException ex) {
                message("Could not save the exam. Check its subject and linked records.");
                System.err.println(ex.getMessage());
            }
        }

        private void deleteSelected() {
            Integer id = selectedId(); if (id == null) return;
            confirmDelete("Delete this exam? Linked questions or attempts can prevent deletion.", () -> {
                try { dao.deleteExam(instructorId, id); reload(); }
                catch (Exception ex) { message("This exam cannot be deleted while questions or attempts are linked to it."); System.err.println(ex.getMessage()); }
            });
        }
    }

    private final class QuestionsView extends TableView {
        private List<InstructorManagementDao.QuestionRow> rows = List.of();
        private final JComboBox<InstructorManagementDao.Choice> examFilter = new JComboBox<>();
        private boolean updatingFilter;

        QuestionsView() {
            super("ID", "Subject", "Exam", "Order", "Question", "Type", "Marks");
            Theme.filterCombo(examFilter);
            JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
            filters.setOpaque(false);
            filters.add(Theme.label("Subject / exam", 13, true, Theme.INK));
            filters.add(examFilter);
            add(filters, BorderLayout.NORTH);
            loadExamFilters(null);
            examFilter.addActionListener(e -> { if (!updatingFilter) reload(); });

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            actions.setOpaque(false);
            add(actions, BorderLayout.SOUTH);
            addButton(actions, "Add question", true, () -> edit(null));
            addButton(actions, "Edit", false, () -> { Integer id = selectedId(); if (id != null) edit(id); });
            addButton(actions, "Delete", false, this::deleteSelected);
            addButton(actions, "Refresh", false, this::refresh);
            reload();
        }

        private Integer selectedExamFilter() {
            var selected = (InstructorManagementDao.Choice) examFilter.getSelectedItem();
            return selected == null || selected.id() == 0 ? null : selected.id();
        }

        private void loadExamFilters(Integer keepId) {
            updatingFilter = true;
            examFilter.removeAllItems();
            examFilter.addItem(new InstructorManagementDao.Choice(0, "All subjects and exams"));
            try {
                for (var choice : dao.examChoices(instructorId)) examFilter.addItem(choice);
            } catch (SQLException ex) {
                message("Could not load the subject and exam filters.");
                System.err.println(ex.getMessage());
            }
            selectChoice(examFilter, keepId);
            updatingFilter = false;
        }

        private void refresh() { Integer keep = selectedExamFilter(); loadExamFilters(keep); reload(); }
        private Integer selectedId() {
            int row = table.getSelectedRow();
            if (row < 0) { message("Select a question first."); return null; }
            Object value = model.getValueAt(row, 0);
            if (!(value instanceof Integer)) { message("There are no questions for this subject and exam filter."); return null; }
            return (Integer) value;
        }
        private void reload() {
            model.setRowCount(0);
            try {
                rows = dao.questions(instructorId, selectedExamFilter());
                for (var question : rows) model.addRow(new Object[]{question.id(), question.subjectName(), question.examTitle(),
                        question.order(), question.text(), question.type(), question.marks()});
                if (rows.isEmpty()) model.addRow(new Object[]{"", "No questions", "Add a question to an exam", "", "", "", ""});
            } catch (SQLException ex) { message("Could not load your questions."); System.err.println(ex.getMessage()); }
        }

        private void edit(Integer id) {
            List<InstructorManagementDao.Choice> exams;
            try { exams = dao.examChoices(instructorId); }
            catch (SQLException ex) { message("Could not load your exams."); return; }
            if (exams.isEmpty()) { message("Create an exam before adding questions."); return; }
            InstructorManagementDao.QuestionRow current = id == null ? null : rows.stream().filter(q -> q.id() == id).findFirst().orElse(null);
            if (id != null && current == null) return;

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints g = constraints();
            Integer selectedExamId = current == null ? selectedExamFilter() : Integer.valueOf(current.examId());
            JComboBox<InstructorManagementDao.Choice> exam = combo(exams, selectedExamId);
            JSpinner order = new JSpinner(new SpinnerNumberModel(current == null ? 1 : current.order(), 1, 99999, 1));
            JSpinner marks = new JSpinner(new SpinnerNumberModel(current == null ? 1.0 : current.marks(), 0.01, 9999.99, 0.25));
            marks.setEditor(new JSpinner.NumberEditor(marks, "0.00"));
            JTextField type = field(current == null ? "Multiple Choice" : current.type());
            JTextArea text = new JTextArea(current == null ? "" : current.text(), 4, 32);
            text.setLineWrap(true); text.setWrapStyleWord(true); text.setFont(new Font("Segoe UI", 0, 14));
            addField(form, g, "Exam", exam);
            addField(form, g, "Question order", order);
            addField(form, g, "Question type", type);
            addField(form, g, "Marks", marks);
            addField(form, g, "Question text (max 255)", new JScrollPane(text));
            Theme.styleDialogForm(form, 630);
            if (JOptionPane.showConfirmDialog(this, new JScrollPane(form), id == null ? "Add question" : "Edit question",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            try {
                var selected = (InstructorManagementDao.Choice) exam.getSelectedItem();
                if (selected == null) throw new IllegalArgumentException("Choose an exam.");
                BigDecimal markValue = BigDecimal.valueOf(((Number) marks.getValue()).doubleValue());
                dao.saveQuestion(instructorId, id, selected.id(), text.getText(), type.getText(), markValue,
                        ((Number) order.getValue()).intValue());
                reload();
            } catch (IllegalArgumentException ex) { message(ex.getMessage()); }
            catch (SQLException ex) { message("Could not save the question. Check linked records."); System.err.println(ex.getMessage()); }
        }

        private void deleteSelected() {
            Integer id = selectedId(); if (id == null) return;
            confirmDelete("Delete this question? Student answers or options can prevent deletion.", () -> {
                try { dao.deleteQuestion(instructorId, id); reload(); }
                catch (Exception ex) { message("This question cannot be deleted while answers or options are linked to it."); System.err.println(ex.getMessage()); }
            });
        }
    }

    private final class OptionsView extends TableView {
        private List<InstructorManagementDao.OptionRow> rows = List.of();
        private final JComboBox<InstructorManagementDao.Choice> examFilter = new JComboBox<>();
        private final JComboBox<InstructorManagementDao.Choice> questionFilter = new JComboBox<>();
        private boolean updatingFilters;

        OptionsView() {
            super("ID", "Question", "Option text", "Correct");
            Theme.filterCombo(examFilter);
            Theme.filterCombo(questionFilter);
            JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
            filters.setOpaque(false);
            filters.add(Theme.label("Subject / exam", 13, true, Theme.INK));
            filters.add(examFilter);
            filters.add(Theme.label("Question", 13, true, Theme.INK));
            filters.add(questionFilter);
            add(filters, BorderLayout.NORTH);
            loadExamFilters(null);
            loadQuestionFilters(null);
            examFilter.addActionListener(e -> {
                if (updatingFilters) return;
                loadQuestionFilters(null);
                reload();
            });
            questionFilter.addActionListener(e -> { if (!updatingFilters) reload(); });

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            actions.setOpaque(false);
            add(actions, BorderLayout.SOUTH);
            addButton(actions, "Add option", true, () -> edit(null));
            addButton(actions, "Edit", false, () -> { Integer id = selectedId(); if (id != null) edit(id); });
            addButton(actions, "Delete", false, this::deleteSelected);
            addButton(actions, "Refresh", false, this::refresh);
            reload();
        }

        private Integer selectedExamFilter() {
            var selected = (InstructorManagementDao.Choice) examFilter.getSelectedItem();
            return selected == null || selected.id() == 0 ? null : selected.id();
        }
        private Integer selectedQuestionFilter() {
            var selected = (InstructorManagementDao.Choice) questionFilter.getSelectedItem();
            return selected == null || selected.id() == 0 ? null : selected.id();
        }
        private void loadExamFilters(Integer keepId) {
            updatingFilters = true;
            examFilter.removeAllItems();
            examFilter.addItem(new InstructorManagementDao.Choice(0, "All subjects and exams"));
            try { for (var choice : dao.examChoices(instructorId)) examFilter.addItem(choice); }
            catch (SQLException ex) { message("Could not load the subject and exam filters."); System.err.println(ex.getMessage()); }
            selectChoice(examFilter, keepId);
            updatingFilters = false;
        }
        private void loadQuestionFilters(Integer keepId) {
            updatingFilters = true;
            questionFilter.removeAllItems();
            questionFilter.addItem(new InstructorManagementDao.Choice(0, "All questions"));
            try { for (var choice : dao.questionChoices(instructorId, selectedExamFilter())) questionFilter.addItem(choice); }
            catch (SQLException ex) { message("Could not load the question filter."); System.err.println(ex.getMessage()); }
            selectChoice(questionFilter, keepId);
            updatingFilters = false;
        }
        private void refresh() {
            Integer exam = selectedExamFilter(), question = selectedQuestionFilter();
            loadExamFilters(exam); loadQuestionFilters(question); reload();
        }
        private Integer selectedId() {
            int row = table.getSelectedRow();
            if (row < 0) { message("Select an answer option first."); return null; }
            Object value = model.getValueAt(row, 0);
            if (!(value instanceof Integer)) { message("No answer options match the selected exam and question."); return null; }
            return (Integer) value;
        }
        private void reload() {
            model.setRowCount(0);
            try {
                rows = dao.options(instructorId, selectedExamFilter(), selectedQuestionFilter());
                for (var option : rows) model.addRow(new Object[]{option.id(), option.questionLabel(), option.text(), option.correct() ? "Yes" : "No"});
                if (rows.isEmpty()) model.addRow(new Object[]{"", "No answer options", "Add or select a question", ""});
            } catch (SQLException ex) { message("Could not load your answer options."); System.err.println(ex.getMessage()); }
        }

        private void edit(Integer id) {
            InstructorManagementDao.OptionRow current = id == null ? null : rows.stream().filter(o -> o.id() == id).findFirst().orElse(null);
            if (id != null && current == null) return;
            List<InstructorManagementDao.Choice> questions;
            try { questions = dao.questionChoices(instructorId, current == null ? selectedExamFilter() : null); }
            catch (SQLException ex) { message("Could not load your questions."); return; }
            if (questions.isEmpty()) { message("Add a question to an exam before adding its answer options."); return; }

            Integer initialQuestion = current == null ? selectedQuestionFilter() : Integer.valueOf(current.questionId());
            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints g = constraints();
            JComboBox<InstructorManagementDao.Choice> question = combo(questions, initialQuestion);
            JTextArea text = new JTextArea(current == null ? "" : current.text(), 5, 32);
            text.setLineWrap(true); text.setWrapStyleWord(true); text.setFont(new Font("Segoe UI", 0, 14));
            JCheckBox correct = new JCheckBox("Correct answer", current != null && current.correct());
            correct.setOpaque(false);
            addField(form, g, "Question", question);
            addField(form, g, "Option text (max 500)", new JScrollPane(text));
            addField(form, g, "Correct", correct);
            Theme.styleDialogForm(form, 630);
            if (JOptionPane.showConfirmDialog(this, new JScrollPane(form), id == null ? "Add answer option" : "Edit answer option",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            try {
                var selected = (InstructorManagementDao.Choice) question.getSelectedItem();
                if (selected == null) throw new IllegalArgumentException("Choose a question.");
                dao.saveOption(instructorId, id, selected.id(), text.getText(), correct.isSelected());
                reload();
            } catch (IllegalArgumentException ex) { message(ex.getMessage()); }
            catch (SQLException ex) { message("Could not save this answer option."); System.err.println(ex.getMessage()); }
        }

        private void deleteSelected() {
            Integer id = selectedId(); if (id == null) return;
            confirmDelete("Delete this option? Student answers linked to it can prevent deletion.", () -> {
                try { dao.deleteOption(instructorId, id); reload(); }
                catch (Exception ex) { message("This option cannot be deleted while student answers refer to it."); System.err.println(ex.getMessage()); }
            });
        }
    }

    private static void selectChoice(JComboBox<InstructorManagementDao.Choice> combo, Integer id) {
        if (id == null) { combo.setSelectedIndex(0); return; }
        for (int i = 0; i < combo.getItemCount(); i++) if (combo.getItemAt(i).id() == id) { combo.setSelectedIndex(i); return; }
        combo.setSelectedIndex(0);
    }
    private static JTextField field(String value) { JTextField field = Theme.field(); field.setText(value); return field; }
    private static JComboBox<InstructorManagementDao.Choice> combo(List<InstructorManagementDao.Choice> values, Integer selectedId) {
        JComboBox<InstructorManagementDao.Choice> combo = new JComboBox<>(values.toArray(InstructorManagementDao.Choice[]::new));
        if (selectedId != null) for (int i = 0; i < combo.getItemCount(); i++) if (combo.getItemAt(i).id() == selectedId) { combo.setSelectedIndex(i); break; }
        return combo;
    }
    private static GridBagConstraints constraints() {
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 7, 5, 7); g.fill = GridBagConstraints.HORIZONTAL; g.weightx = 1; g.gridx = 0; g.gridy = 0;
        return g;
    }
    private static void addField(JPanel form, GridBagConstraints g, String label, JComponent component) {
        g.gridx = 0; form.add(new JLabel(label), g); g.gridx = 1; form.add(component, g); g.gridy++;
    }
    private static String format(LocalDateTime value) {
        return value == null ? "" : value.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }
}
