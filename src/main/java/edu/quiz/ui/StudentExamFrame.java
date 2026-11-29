package edu.quiz.ui;

import edu.quiz.dao.StudentAttemptDao;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Timed student exam form. Answers are saved as the student works. */
public final class StudentExamFrame extends JFrame {
    private final int studentId;
    private final StudentAttemptDao.Session session;
    private final StudentAttemptDao dao = new StudentAttemptDao();
    private final Runnable onClose;
    private final JLabel countdown = Theme.label("", 15, true, Theme.NAVY);
    private final JLabel feedback = Theme.label("Your answers save automatically.", 12, false, Theme.MUTED);
    private final List<QuestionControls> inputs = new ArrayList<>();
    private final Timer clock;
    private boolean closing;

    public StudentExamFrame(int studentId, StudentAttemptDao.Session session, Runnable onClose) {
        super("Quiz Application | " + session.examTitle());
        this.studentId = studentId;
        this.session = session;
        this.onClose = onClose;
        Theme.frame(this);
        setLayout(new BorderLayout(12, 12));

        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.setBackground(Theme.WHITE);
        header.setBorder(BorderFactory.createEmptyBorder(16, 20, 12, 20));
        JLabel title = Theme.label(session.examTitle(), 22, true, Theme.NAVY);
        JLabel help = Theme.label("Answer each question. Your responses are saved automatically.", 13, false, Theme.MUTED);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(title);
        titles.add(Box.createVerticalStrut(5));
        titles.add(help);
        header.add(titles, BorderLayout.CENTER);
        header.add(countdown, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel questionList = new JPanel();
        questionList.setBackground(Theme.BG);
        questionList.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        questionList.setLayout(new BoxLayout(questionList, BoxLayout.Y_AXIS));
        int number = 1;
        for (StudentAttemptDao.Question question : session.questions()) {
            QuestionControls controls = new QuestionControls(question, number++, session.answers().get(question.id()));
            inputs.add(controls);
            questionList.add(controls.card);
            questionList.add(Box.createVerticalStrut(10));
        }
        JScrollPane scroll = new JScrollPane(questionList);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(8, 4));
        footer.setBorder(BorderFactory.createEmptyBorder(10, 20, 14, 20));
        footer.setBackground(Theme.WHITE);
        footer.add(feedback, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton submit = Theme.button("Submit exam", true);
        submit.addActionListener(e -> submit(false));
        actions.add(submit);
        footer.add(actions, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                int answer = JOptionPane.showConfirmDialog(StudentExamFrame.this,
                        "Your saved answers will remain in this attempt. Close and resume before time runs out?",
                        "Close exam", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
                if (answer == JOptionPane.YES_OPTION) finishWindow();
            }
        });
        clock = new Timer(1000, e -> updateCountdown());
        updateCountdown();
        clock.start();
        Theme.fitAndCenter(this, 940, 720);
    }

    private void updateCountdown() {
        long seconds = Math.max(0, Duration.between(LocalDateTime.now(), session.deadline()).getSeconds());
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long remainder = seconds % 60;
        countdown.setText(String.format("Time left  %02d:%02d:%02d", hours, minutes, remainder));
        if (seconds == 0) {
            countdown.setForeground(new Color(177, 46, 46));
            clock.stop();
            submit(true);
        }
    }

    private void persist(QuestionControls controls) {
        if (closing) return;
        try {
            StudentAttemptDao.Answer answer = controls.answer();
            dao.saveAnswer(studentId, session.attemptId(), controls.question.id(), answer.text(), answer.optionId());
            feedback.setText("All answers saved.");
            feedback.setForeground(Theme.MUTED);
        } catch (IllegalArgumentException ex) {
            if (ex.getMessage() != null && ex.getMessage().contains("time has ended")) {
                feedback.setText("Time ended. Submitting your attempt…");
                finishAtDeadline();
            } else {
                feedback.setText(ex.getMessage());
                feedback.setForeground(new Color(177, 46, 46));
            }
        } catch (Exception ex) {
            feedback.setText("Could not save this answer. It will be retried when you submit.");
            feedback.setForeground(new Color(177, 46, 46));
            System.err.println(ex.getMessage());
        }
    }

    private void submit(boolean automatic) {
        if (closing) return;
        if (!automatic) {
            int answer = JOptionPane.showConfirmDialog(this, "Submit your exam now? You cannot change answers after submission.",
                    "Submit exam", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (answer != JOptionPane.YES_OPTION) return;
            try {
                for (QuestionControls control : inputs) persistForSubmission(control);
            } catch (IllegalArgumentException ex) {
                if (ex.getMessage() != null && ex.getMessage().contains("time has ended")) {
                    finishAtDeadline();
                    return;
                }
                Theme.error(this, ex.getMessage());
                return;
            } catch (Exception ex) {
                Theme.error(this, "Some answers could not be saved. Check the connection and submit again.");
                System.err.println(ex.getMessage());
                return;
            }
        }
        try {
            StudentAttemptDao.SubmitResult result = dao.submit(studentId, session.attemptId());
            JOptionPane.showMessageDialog(this, result.automatic()
                    ? "Time ended. Your exam was submitted automatically."
                    : "Your exam was submitted successfully.", "Exam submitted", JOptionPane.INFORMATION_MESSAGE);
            finishWindow();
        } catch (IllegalArgumentException ex) {
            if (ex.getMessage() != null && ex.getMessage().contains("already been submitted")) {
                JOptionPane.showMessageDialog(this, "Your attempt has already been submitted.",
                        "Exam submitted", JOptionPane.INFORMATION_MESSAGE);
                finishWindow();
            } else {
                Theme.error(this, ex.getMessage());
            }
        } catch (Exception ex) {
            Theme.error(this, "The exam could not be submitted. Check the database connection.");
            System.err.println(ex.getMessage());
        }
    }

    private void persistForSubmission(QuestionControls controls) throws Exception {
        StudentAttemptDao.Answer answer = controls.answer();
        dao.saveAnswer(studentId, session.attemptId(), controls.question.id(), answer.text(), answer.optionId());
    }

    private void finishAtDeadline() {
        if (closing) return;
        clock.stop();
        for (QuestionControls controls : inputs) controls.setEnabled(false);
        submit(true);
    }

    private void finishWindow() {
        if (closing) return;
        closing = true;
        clock.stop();
        for (QuestionControls controls : inputs) controls.stopDebounce();
        dispose();
        if (onClose != null) onClose.run();
    }

    private final class QuestionControls {
        final StudentAttemptDao.Question question;
        final JPanel card = new JPanel(new BorderLayout(8, 8));
        final ButtonGroup group = new ButtonGroup();
        final Map<Integer, JRadioButton> radios = new LinkedHashMap<>();
        final JTextArea textArea;
        final Timer debounce;

        QuestionControls(StudentAttemptDao.Question question, int number, StudentAttemptDao.Answer existing) {
            this.question = question;
            card.setBackground(Color.WHITE);
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(226, 232, 240)),
                    BorderFactory.createEmptyBorder(14, 16, 14, 16)));
            card.setAlignmentX(LEFT_ALIGNMENT);
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

            JPanel heading = new JPanel(new BorderLayout(8, 4));
            heading.setOpaque(false);
            JTextArea prompt = new JTextArea(number + ". " + question.text());
            prompt.setEditable(false);
            prompt.setLineWrap(true);
            prompt.setWrapStyleWord(true);
            prompt.setOpaque(false);
            prompt.setFont(new Font("Segoe UI", Font.BOLD, 15));
            heading.add(prompt, BorderLayout.CENTER);
            String markText = question.marks() == null ? "" : question.marks().stripTrailingZeros().toPlainString() + " marks";
            JLabel marks = Theme.label(markText, 12, true, Theme.MUTED);
            marks.setHorizontalAlignment(SwingConstants.RIGHT);
            heading.add(marks, BorderLayout.EAST);
            card.add(heading, BorderLayout.NORTH);

            JPanel answerPanel = new JPanel();
            answerPanel.setOpaque(false);
            answerPanel.setLayout(new BoxLayout(answerPanel, BoxLayout.Y_AXIS));
            if (question.options().isEmpty()) {
                textArea = new JTextArea(existing == null || existing.text() == null ? "" : existing.text(), 4, 48);
                textArea.setLineWrap(true);
                textArea.setWrapStyleWord(true);
                textArea.setFont(new Font("Segoe UI", Font.PLAIN, 14));
                textArea.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(210, 220, 231)),
                        BorderFactory.createEmptyBorder(8, 10, 8, 10)));
                answerPanel.add(new JScrollPane(textArea));
                debounce = new Timer(500, e -> persist(this));
                debounce.setRepeats(false);
                textArea.getDocument().addDocumentListener(new DocumentListener() {
                    @Override public void insertUpdate(DocumentEvent e) { debounce.restart(); }
                    @Override public void removeUpdate(DocumentEvent e) { debounce.restart(); }
                    @Override public void changedUpdate(DocumentEvent e) { debounce.restart(); }
                });
            } else {
                textArea = null;
                debounce = null;
                for (StudentAttemptDao.Option option : question.options()) {
                    JRadioButton radio = new JRadioButton(option.text());
                    radio.setOpaque(false);
                    radio.setFont(new Font("Segoe UI", Font.PLAIN, 14));
                    if (existing != null && existing.optionId() != null && existing.optionId() == option.id())
                        radio.setSelected(true);
                    group.add(radio);
                    answerPanel.add(radio);
                    answerPanel.add(Box.createVerticalStrut(4));
                    radios.put(option.id(), radio);
                    radio.addActionListener(e -> persist(this));
                }
            }
            card.add(answerPanel, BorderLayout.CENTER);
        }

        StudentAttemptDao.Answer answer() {
            if (textArea != null) return new StudentAttemptDao.Answer(textArea.getText(), null);
            for (Map.Entry<Integer, JRadioButton> entry : radios.entrySet())
                if (entry.getValue().isSelected()) return new StudentAttemptDao.Answer(null, entry.getKey());
            return new StudentAttemptDao.Answer(null, null);
        }

        void setEnabled(boolean enabled) {
            if (textArea != null) textArea.setEnabled(enabled);
            for (JRadioButton radio : radios.values()) radio.setEnabled(enabled);
        }

        void stopDebounce() { if (debounce != null) debounce.stop(); }
    }
}
