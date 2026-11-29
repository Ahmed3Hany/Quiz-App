package edu.quiz.ui;

import edu.quiz.dao.RegistrationDao;
import edu.quiz.util.Db;
import javax.swing.*;
import java.awt.*;
import java.sql.*;

public final class RegistrationFrame extends JFrame {
    public RegistrationFrame() {
        super("Student Registration");
        Theme.frame(this);
        JPanel card = Theme.card();
        card.setLayout(new GridBagLayout());
        card.setPreferredSize(new Dimension(590, 800));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 7, 5, 7);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;
        g.gridx = 0;
        g.gridy = 0;
        card.add(Theme.label("Create student account", 25, true, Theme.NAVY), g);
        String[] labels = { "Full name", "Student code", "Email", "Phone", "Address", "Password" };
        JTextField[] fields = new JTextField[6];
        for (int i = 0; i < labels.length; i++) {
            g.gridy++;
            card.add(Theme.label(labels[i], 13, true, Theme.INK), g);
            g.gridy++;
            fields[i] = i == 5 ? Theme.password() : Theme.field();
            card.add(fields[i], g);
        }
        g.gridy++;
        card.add(Theme.label("Department", 13, true, Theme.INK), g);
        g.gridy++;
        JComboBox<Choice> dept = new JComboBox<>();
        card.add(dept, g);
        try (Connection c = Db.connect();
                Statement st = c.createStatement();
                ResultSet r = st.executeQuery("SELECT d.department_id, d.name & ' / ' & f.name FROM TB_Department AS d LEFT JOIN TB_Faculty AS f ON d.faculty_faculty_id=f.faculty_id ORDER BY d.name")) {
            java.util.List<Choice> choices = new java.util.ArrayList<>();
            java.util.Map<String, Long> counts = new java.util.HashMap<>();
            while (r.next()) {
                Choice choice = new Choice(r.getInt(1), r.getString(2));
                choices.add(choice);
                counts.merge(choice.name(), 1L, Long::sum);
            }
            for (Choice choice : choices) {
                String label = counts.get(choice.name()) > 1 ? choice.name() + " (ID " + choice.id() + ")" : choice.name();
                dept.addItem(new Choice(choice.id(), label));
            }
        } catch (SQLException ex) {
            Theme.error(this, "Departments could not be loaded. Check database setup.");
        }
        g.gridy++;
        card.add(Theme.label("Academic year", 13, true, Theme.INK), g);
        g.gridy++;
        JComboBox<YearChoice> academicYear = new JComboBox<>();
        academicYear.addItem(new YearChoice(0, "Select year"));
        for (int year = 1; year <= 4; year++) academicYear.addItem(new YearChoice(year, "Year " + year));
        academicYear.setSelectedIndex(0);
        card.add(academicYear, g);
        JButton save = Theme.button("Create account", true);
        g.gridy++;
        card.add(save, g);
        JButton back = Theme.button("Back to login", false);
        g.gridy++;
        card.add(back, g);
        back.addActionListener(e -> {
            new LoginFrame(false).setVisible(true);
            dispose();
        });
        save.addActionListener(e -> {
            for (int i = 0; i < 5; i++)
                if (fields[i].getText().isBlank()) {
                    Theme.error(this, "Please complete all required fields.");
                    return;
                }
            if (dept.getSelectedItem() == null) {
                Theme.error(this, "No department is available. Ask an administrator to configure departments.");
                return;
            }
            YearChoice selectedYear = (YearChoice) academicYear.getSelectedItem();
            if (selectedYear == null || selectedYear.year() < 1 || selectedYear.year() > 4) {
                Theme.error(this, "Choose your academic year.");
                return;
            }
            char[] pw = ((JPasswordField) fields[5]).getPassword();
            if (pw.length < 10) {
                Theme.error(this, "Password must be at least 10 characters.");
                java.util.Arrays.fill(pw, '\0');
                return;
            }
            try {
                Choice d = (Choice) dept.getSelectedItem();
                new RegistrationDao().register(fields[0].getText().trim(), fields[1].getText().trim(),
                        fields[2].getText().trim(), fields[3].getText().trim(), fields[4].getText().trim(), d.id,
                        selectedYear.year(), pw);
                java.util.Arrays.fill(pw, '\0');
                JOptionPane.showMessageDialog(this, "Registration complete. Please sign in.");
                new LoginFrame(false).setVisible(true);
                dispose();
            } catch (IllegalArgumentException ex) {
                java.util.Arrays.fill(pw, '\0');
                Theme.error(this, ex.getMessage());
            } catch (SQLException ex) {
                java.util.Arrays.fill(pw, '\0');
                Theme.error(this, "Registration failed. Check for duplicate student code or email.");
                System.err.println(ex.getMessage());
            }
        });
        JScrollPane scroll = new JScrollPane(card);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        add(scroll);
        Theme.fitAndCenter(this, 720, 820);
    }

    private record Choice(int id, String name) {
        public String toString() {
            return name;
        }
    }
    private record YearChoice(int year, String label) {
        public String toString() { return label; }
    }
}
