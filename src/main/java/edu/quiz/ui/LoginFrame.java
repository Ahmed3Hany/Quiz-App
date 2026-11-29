package edu.quiz.ui;

import edu.quiz.dao.AuthDao;
import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

public final class LoginFrame extends JFrame {
    public LoginFrame(boolean staff) {
        super(staff ? "Staff Login" : "Student Login");
        Theme.frame(this);
        JPanel root = new JPanel(new GridBagLayout());
        root.setOpaque(false);
        JPanel c = Theme.card();
        c.setLayout(new GridBagLayout());
        c.setPreferredSize(new Dimension(400, 450));
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL;
        JLabel t = Theme.label(staff ? "Instructor sign in" : "Student sign in", 27, true, Theme.NAVY);
        t.setHorizontalAlignment(SwingConstants.CENTER);
        g.gridy = 0; g.insets = new Insets(0, 0, 7, 0); c.add(t, g);
        JLabel s = Theme.label(staff ? "Use your instructor credentials" : "Use your student code", 14, false,
                Theme.MUTED);
        s.setHorizontalAlignment(SwingConstants.CENTER);
        g.gridy = 1; g.insets = new Insets(0, 0, 22, 0); c.add(s, g);
        JLabel userLabel = Theme.label(staff ? "Email address" : "Student code", 13, true, Theme.INK);
        userLabel.setHorizontalAlignment(SwingConstants.LEFT);
        g.gridy = 2; g.insets = new Insets(0, 0, 4, 0); c.add(userLabel, g);
        JTextField user = Theme.field();
        g.gridy = 3; g.insets = new Insets(0, 0, 14, 0); c.add(user, g);
        JLabel passwordLabel = Theme.label("Password", 13, true, Theme.INK);
        passwordLabel.setHorizontalAlignment(SwingConstants.LEFT);
        g.gridy = 4; g.insets = new Insets(0, 0, 4, 0); c.add(passwordLabel, g);
        JPasswordField pass = Theme.password();
        g.gridy = 5; g.insets = new Insets(0, 0, 22, 0); c.add(pass, g);
        JButton login = Theme.button("Sign in", true);
        g.gridy = 6; g.weightx = 0; g.fill = GridBagConstraints.NONE; g.anchor = GridBagConstraints.CENTER;
        g.insets = new Insets(0, 0, 12, 0); c.add(login, g);
        if (!staff) {
            JButton signup = Theme.button("Create student account", false);
            g.gridy = 7; g.insets = new Insets(0, 0, 8, 0); c.add(signup, g);
            signup.addActionListener(e -> {
                new RegistrationFrame().setVisible(true);
                dispose();
            });
        }
        JButton back = Theme.button("Back", false);
        g.gridy = staff ? 7 : 8; g.insets = new Insets(0, 0, 0, 0); c.add(back, g);
        back.addActionListener(e -> {
            new WelcomeFrame().setVisible(true);
            dispose();
        });
        login.addActionListener(e -> {
            char[] pw = pass.getPassword();
            try {
                var result = staff ? new AuthDao().instructor(user.getText().trim(), pw)
                        : new AuthDao().student(user.getText().trim(), pw);
                java.util.Arrays.fill(pw, '\0');
                if (result.isEmpty()) {
                    Theme.error(this, "Invalid username or password.");
                    return;
                }
                var u = result.get();
                if (u.role().equals("Student") && (u.academicYear() < 1 || u.academicYear() > 4))
                    new StudentYearFrame(u).setVisible(true);
                else
                    new DashboardFrame(u).setVisible(true);
                dispose();
            } catch (SQLException ex) {
                Theme.error(this, "Unable to sign in. Check the database setup and try again.");
                System.err.println(ex.getMessage());
            }
        });
        JScrollPane scroll = new JScrollPane(c);
        scroll.setBorder(null);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        root.add(scroll);
        add(root);
        Theme.fitAndCenter(this, 540, 510);
    }
}
