package edu.quiz.ui;

import edu.quiz.dao.AuthDao;
import edu.quiz.dao.StudentProfileDao;
import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

/** First-login year selection for students created before the year field existed. */
public final class StudentYearFrame extends JFrame {
    private record YearChoice(int value,String label){@Override public String toString(){return label;}}
    public StudentYearFrame(AuthDao.User student){
        super("Select Academic Year");
        Theme.frame(this);
        JPanel root=new JPanel(new GridBagLayout());root.setOpaque(false);
        JPanel card=Theme.card();card.setLayout(new BoxLayout(card,BoxLayout.Y_AXIS));card.setPreferredSize(new Dimension(500,360));
        JLabel title=Theme.label("Choose your academic year",24,true,Theme.NAVY);title.setAlignmentX(.5f);card.add(title);
        card.add(Box.createVerticalStrut(12));JLabel greeting=Theme.label("Welcome, "+student.name(),15,false,Theme.MUTED);greeting.setAlignmentX(.5f);card.add(greeting);
        card.add(Box.createVerticalStrut(24));card.add(Theme.label("Academic year",13,true,Theme.INK));
        JComboBox<YearChoice> year=new JComboBox<>();year.addItem(new YearChoice(0,"Select year"));for(int i=1;i<=4;i++)year.addItem(new YearChoice(i,"Year "+i));year.setSelectedIndex(0);card.add(year);
        card.add(Box.createVerticalStrut(22));JButton save=Theme.button("Continue",true);save.setAlignmentX(.5f);card.add(save);
        save.addActionListener(e->{YearChoice selected=(YearChoice)year.getSelectedItem();if(selected==null||selected.value()<1||selected.value()>4){Theme.error(this,"Choose your academic year to continue.");return;}try{new StudentProfileDao().setAcademicYear(student.id(),selected.value());AuthDao.User updated=new AuthDao.User(student.id(),student.name(),"Student",student.departmentId(),selected.value());new DashboardFrame(updated).setVisible(true);dispose();}catch(SQLException ex){Theme.error(this,"Could not save your academic year. Try again.");System.err.println(ex.getMessage());}});
        root.add(card);add(root);Theme.fitAndCenter(this,600,500);
    }
}
