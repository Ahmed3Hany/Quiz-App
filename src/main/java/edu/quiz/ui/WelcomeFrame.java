package edu.quiz.ui;

import javax.swing.*;
import java.awt.*;
import edu.quiz.security.AdminAccountStore;

public final class WelcomeFrame extends JFrame {
  public WelcomeFrame() {
    super("Quiz Application | Welcome");
    Theme.frame(this);
    setLayout(new BorderLayout());
    JPanel top = new JPanel(new BorderLayout());
    top.setBackground(Theme.NAVY);
    top.setBorder(BorderFactory.createEmptyBorder(14, 30, 14, 30));
    top.add(Theme.label("QUIZ  /  UNIVERSITY EXAMINATION SYSTEM", 13, true, new Color(205, 220, 241)),
        BorderLayout.WEST);
    add(top, BorderLayout.NORTH);
    JPanel center = new JPanel(new GridBagLayout());
    center.setOpaque(false);
    JPanel card = Theme.card();
    card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
    card.setPreferredSize(new Dimension(520, 420));
    JLabel eyebrow = Theme.label("ASSESSMENT PORTAL", 12, true, Theme.BLUE);
    eyebrow.setAlignmentX(.5f);
    JLabel title = Theme.label("Welcome", 34, true, Theme.NAVY);
    title.setAlignmentX(.5f);
    JLabel sub = Theme.label("Sign in to continue to your workspace.", 15, false, Theme.MUTED);
    sub.setAlignmentX(.5f);
    card.add(eyebrow);
    card.add(Box.createVerticalStrut(12));
    card.add(title);
    card.add(Box.createVerticalStrut(8));
    card.add(sub);
    card.add(Box.createVerticalStrut(14));
    JButton student = Theme.button("Student Login", true);
    JButton staff = Theme.button("Instructor Login", false);
    JButton admin = Theme.button("Administrator Login", false);
    JButton setupAdmin = Theme.button("Set up Admin Account", false);
    for (JButton b : new JButton[]{student,staff,admin,setupAdmin}) {
      b.setAlignmentX(.5f); b.setMaximumSize(new Dimension(370,42)); card.add(b); card.add(Box.createVerticalStrut(6));
    }
    try { if (new AdminAccountStore().isConfigured()) setupAdmin.setVisible(false); }
    catch (Exception ignored) { setupAdmin.setVisible(false); }
    student.addActionListener(e -> {
      new LoginFrame(false).setVisible(true);
      dispose();
    });
    staff.addActionListener(e -> {
      new LoginFrame(true).setVisible(true);
      dispose();
    });
    admin.addActionListener(e -> { new AdminLoginFrame().setVisible(true); dispose(); });
    setupAdmin.addActionListener(e -> { new AdminSetupFrame().setVisible(true); dispose(); });
    center.add(card);
    JScrollPane centerScroll = new JScrollPane(center, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
        JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    centerScroll.setBorder(null);
    centerScroll.getViewport().setOpaque(false);
    centerScroll.getVerticalScrollBar().setUnitIncrement(18);
    add(centerScroll, BorderLayout.CENTER);
    JLabel foot = Theme.label("Secure access  •  Academic assessment", 12, false, Theme.MUTED);
    foot.setHorizontalAlignment(SwingConstants.CENTER);
    foot.setBorder(BorderFactory.createEmptyBorder(4, 10, 12, 10));
    add(foot, BorderLayout.SOUTH);
    Theme.fitAndCenter(this, 640, 540);
  }
}
