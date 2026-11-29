package edu.quiz.ui;

import edu.quiz.dao.StudentAttemptDao;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JFrame;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;

/** Read-only results and answer review for a submitted student attempt. */
public final class StudentExamReviewFrame extends JFrame {
    public StudentExamReviewFrame(StudentAttemptDao.Review review) {
        super("Quiz Application | Exam Review");
        Theme.frame(this);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        JPanel header = new JPanel(new BorderLayout(12, 6));
        header.setBackground(Theme.WHITE);
        header.setBorder(BorderFactory.createEmptyBorder(18, 22, 14, 22));
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.add(Theme.label(review.examTitle(), 23, true, Theme.NAVY));
        titles.add(Box.createVerticalStrut(5));
        boolean hasUngradedText = review.questions().stream().anyMatch(item -> "Not auto-graded".equals(item.result()));
        String scoreLabel = "Submitted exam · Score: " + format(review.score()) + " / " + format(review.totalMarks());
        if (hasUngradedText) scoreLabel += " · Text answers are not auto-graded";
        titles.add(Theme.label(scoreLabel, 14, true, Theme.INK));
        titles.add(Box.createVerticalStrut(4));
        titles.add(Theme.label("Review is read-only.", 12, false, Theme.MUTED));
        header.add(titles, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);

        JPanel questions = new JPanel();
        questions.setBackground(Theme.BG);
        questions.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        questions.setLayout(new BoxLayout(questions, BoxLayout.Y_AXIS));
        int number = 1;
        for (StudentAttemptDao.ReviewItem item : review.questions()) {
            questions.add(questionCard(number++, item));
            questions.add(Box.createVerticalStrut(10));
        }
        if (review.questions().isEmpty()) {
            JLabel empty = Theme.label("No questions are available for review.", 14, false, Theme.MUTED);
            empty.setAlignmentX(LEFT_ALIGNMENT);
            questions.add(empty);
        }
        JScrollPane scroll = new JScrollPane(questions);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        add(scroll, BorderLayout.CENTER);
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        footer.setBackground(Theme.WHITE);
        footer.setBorder(BorderFactory.createEmptyBorder(10, 18, 12, 20));
        JButton close = Theme.button("Close review", true);
        close.addActionListener(e -> dispose());
        footer.add(close);
        add(footer, BorderLayout.SOUTH);
        Theme.fitAndCenter(this, 920, 720);
    }

    private JPanel questionCard(int number, StudentAttemptDao.ReviewItem item) {
        JPanel card = Theme.card();
        card.setLayout(new GridBagLayout());
        card.setAlignmentX(LEFT_ALIGNMENT);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(226, 232, 240), 1, true),
                BorderFactory.createEmptyBorder(18, 20, 16, 20)));

        JPanel heading = new JPanel(new BorderLayout(8, 4));
        heading.setOpaque(false);
        heading.setAlignmentX(LEFT_ALIGNMENT);
        heading.add(Theme.label("Question " + number, 13, true, Theme.MUTED), BorderLayout.WEST);
        JLabel result = Theme.label(item.result(), 13, true, resultColor(item.result()));
        result.setHorizontalAlignment(SwingConstants.RIGHT);
        heading.add(result, BorderLayout.EAST);
        int row = 0;
        addCardRow(card, heading, row++, 0, 0, 6);
        addCardRow(card, readOnlyText(item.question(), 3), row++, 0, 0, 10);
        JLabel yourAnswer = Theme.label("Your answer", 12, true, Theme.INK);
        addCardRow(card, yourAnswer, row++, 0, 0, 3);
        addCardRow(card, readOnlyText(item.studentAnswer(), 2), row++, 0, 0, 9);
        if (!item.correctAnswer().isBlank()) {
            JLabel correctAnswer = Theme.label("Correct answer", 12, true, Theme.INK);
            addCardRow(card, correctAnswer, row++, 0, 0, 3);
            addCardRow(card, readOnlyText(item.correctAnswer(), 2), row++, 0, 0, 9);
        }
        String earned = item.marksAwarded() == null ? "Not graded" : format(item.marksAwarded());
        String maximum = item.maximumMarks() == null ? "—" : format(item.maximumMarks());
        JPanel marks = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        marks.setOpaque(false);
        marks.add(Theme.label("Marks: " + earned + " / " + maximum, 12, true, Theme.INK));
        addCardRow(card, marks, row++, 0, 0, 0);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height));
        return card;
    }

    private static void addCardRow(JPanel card, java.awt.Component component, int row,
            int top, int left, int bottom) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = row;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.anchor = GridBagConstraints.LINE_START;
        constraints.insets = new Insets(top, left, bottom, 0);
        card.add(component, constraints);
    }

    private static JScrollPane readOnlyText(String text, int rows) {
        JTextArea area = new JTextArea(text == null || text.isBlank() ? "—" : text, rows, 52);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        area.setBackground(new Color(248, 250, 253));
        area.setBorder(BorderFactory.createEmptyBorder(7, 9, 7, 9));
        area.setFocusable(false);
        JScrollPane scroll = new JScrollPane(area);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(226, 232, 240)));
        scroll.setAlignmentX(LEFT_ALIGNMENT);
        scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, area.getPreferredSize().height + 2));
        return scroll;
    }

    private static Color resultColor(String result) {
        return switch (result) {
            case "Correct" -> new Color(32, 126, 83);
            case "Incorrect" -> new Color(177, 46, 46);
            case "Partially correct" -> new Color(165, 112, 20);
            default -> Theme.MUTED;
        };
    }

    private static String format(java.math.BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
