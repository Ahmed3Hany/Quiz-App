package edu.quiz.ui;

import edu.quiz.dao.AuthDao;
import edu.quiz.security.AdminAccountStore;
import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.util.Arrays;

public final class AdminLoginFrame extends JFrame {
    public AdminLoginFrame() {
        super("Administrator Login");
        Theme.frame(this);
        JPanel root=new JPanel(new GridBagLayout()); root.setOpaque(false);
        JPanel card=Theme.card(); card.setLayout(new GridBagLayout()); card.setPreferredSize(new Dimension(470,440));
        GridBagConstraints g=new GridBagConstraints(); g.gridx=0; g.weightx=1; g.fill=GridBagConstraints.HORIZONTAL;
        JLabel title=Theme.label("Administrator sign in",26,true,Theme.NAVY); title.setHorizontalAlignment(SwingConstants.CENTER);
        g.gridy=0; g.insets=new Insets(0,0,7,0); card.add(title,g);
        JLabel sub=Theme.label("Use the locally configured admin account",13,false,Theme.MUTED); sub.setHorizontalAlignment(SwingConstants.CENTER);
        g.gridy=1; g.insets=new Insets(0,0,22,0); card.add(sub,g);
        JLabel emailLabel=Theme.label("Email",13,true,Theme.INK); emailLabel.setHorizontalAlignment(SwingConstants.LEFT);
        g.gridy=2; g.insets=new Insets(0,0,4,0); card.add(emailLabel,g);
        JTextField email=Theme.field(); g.gridy=3; g.insets=new Insets(0,0,12,0); card.add(email,g);
        JLabel passwordLabel=Theme.label("Password",13,true,Theme.INK); passwordLabel.setHorizontalAlignment(SwingConstants.LEFT);
        g.gridy=4; g.insets=new Insets(0,0,4,0); card.add(passwordLabel,g);
        JPasswordField password=Theme.password(); g.gridy=5; g.insets=new Insets(0,0,16,0); card.add(password,g);
        JButton login=Theme.button("Sign in as Admin",true); g.gridy=6; g.weightx=0; g.fill=GridBagConstraints.NONE; g.anchor=GridBagConstraints.CENTER; g.insets=new Insets(0,0,8,0); card.add(login,g);
        JButton back=Theme.button("Back",false); g.gridy=7; g.insets=new Insets(0,0,0,0); card.add(back,g);
        back.addActionListener(e->{new WelcomeFrame().setVisible(true);dispose();});
        login.addActionListener(e->{char[] pw=password.getPassword();try{AdminAccountStore store=new AdminAccountStore();if(!store.isConfigured()){Theme.error(this,"No administrator account is provisioned for this installation. Contact the system administrator.");return;}AdminAccountStore.Account account=store.authenticate(email.getText(),pw);if(account==null){Theme.error(this,"Invalid administrator email or password.");return;}AuthDao.User admin=new AuthDao.User(0,account.name(),"Admin",-1);new DashboardFrame(admin,account.email()).setVisible(true);dispose();}catch(IOException ex){Theme.error(this,"Administrator settings could not be read.");System.err.println(ex.getMessage());}finally{Arrays.fill(pw,'\0');}});
        JScrollPane scroll = new JScrollPane(card);
        scroll.setBorder(null);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        root.add(scroll); add(root);
        Theme.fitAndCenter(this, 620, 550);
    }
}
