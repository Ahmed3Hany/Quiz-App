package edu.quiz.ui;

import edu.quiz.dao.AuthDao;
import javax.swing.*;
import java.awt.*;

public final class DashboardFrame extends JFrame {
    public DashboardFrame(AuthDao.User user) {
        this(user, null);
    }

    public DashboardFrame(AuthDao.User user, String administratorEmail) {
        super("Quiz Application | " + user.role());
        Theme.frame(this);
        setLayout(new BorderLayout());
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.NAVY);
        bar.setBorder(BorderFactory.createEmptyBorder(20, 28, 20, 28));
        bar.add(Theme.label("QUIZ  /  " + user.role().toUpperCase(), 13, true, Color.WHITE), BorderLayout.WEST);
        JButton out = Theme.button("Sign out", false);
        bar.add(out, BorderLayout.EAST);
        out.addActionListener(e -> {
            new WelcomeFrame().setVisible(true);
            dispose();
        });
        add(bar, BorderLayout.NORTH);
        JPanel body = new JPanel(new BorderLayout(18, 18));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(30, 34, 30, 34));
        JPanel title = new JPanel();
        title.setOpaque(false);
        title.setLayout(new BoxLayout(title, BoxLayout.Y_AXIS));
        title.add(Theme.label("Hello, " + user.name(), 27, true, Theme.NAVY));
        title.add(Box.createVerticalStrut(7));
        title.add(Theme.label("Signed in as " + user.role(), 14, false, Theme.MUTED));
        body.add(title, BorderLayout.NORTH);
        JPanel content = Theme.card();
        content.setLayout(new BorderLayout(10, 10));
        if (user.role().equals("Student")) {
            content.add(Theme.label("Exams for your department and academic year", 19, true, Theme.NAVY), BorderLayout.NORTH);
            content.add(new StudentExamsPanel(user.id()), BorderLayout.CENTER);
        } else if (user.role().equals("Admin")) {
            content.add(Theme.label("Administration", 19, true, Theme.NAVY), BorderLayout.NORTH);
            JLabel note = Theme.label("Manage the entities defined by the database schema.", 14, false, Theme.MUTED);
            content.add(note, BorderLayout.SOUTH);
            content.add(new AdminManagementPanel(administratorEmail), BorderLayout.CENTER);
        } else {
            content.add(Theme.label("Instructor workspace", 19, true, Theme.NAVY), BorderLayout.NORTH);
            content.add(new InstructorManagementPanel(user.id()), BorderLayout.CENTER);
        }
        body.add(content);
        add(body, BorderLayout.CENTER);
        if (user.role().equals("Instructor")) Theme.fitAndCenter(this, 1080, 740);
        else Theme.fitAndCenter(this, 1000, 680);
    }
}
