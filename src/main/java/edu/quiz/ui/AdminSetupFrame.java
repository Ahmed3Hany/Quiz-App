package edu.quiz.ui;

import edu.quiz.security.AdminAccountStore;
import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.util.Arrays;

public final class AdminSetupFrame extends JFrame {
    public AdminSetupFrame() {
        super("Set up Administrator");
        Theme.frame(this);
        JPanel card = Theme.card();
        card.setLayout(new GridBagLayout());
        card.setPreferredSize(new Dimension(580, 600));
        GridBagConstraints g = new GridBagConstraints();
        g.gridx=0; g.gridy=0; g.weightx=1; g.fill=GridBagConstraints.HORIZONTAL; g.insets=new Insets(7,8,7,8);
        card.add(Theme.label("Create administrator account",25,true,Theme.NAVY),g);
        g.gridy++; card.add(Theme.label("This account is stored locally outside the Access schema.",13,false,Theme.MUTED),g);
        g.gridy++; card.add(Theme.label("Administrator name",13,true,Theme.INK),g);
        g.gridy++; JTextField name=Theme.field(); card.add(name,g);
        g.gridy++; card.add(Theme.label("Email",13,true,Theme.INK),g);
        g.gridy++; JTextField email=Theme.field(); card.add(email,g);
        g.gridy++; card.add(Theme.label("Password (12 characters minimum)",13,true,Theme.INK),g);
        g.gridy++; JPasswordField password=Theme.password(); card.add(password,g);
        g.gridy++; card.add(Theme.label("Confirm password",13,true,Theme.INK),g);
        g.gridy++; JPasswordField confirm=Theme.password(); card.add(confirm,g);
        g.gridy++; JButton create=Theme.button("Create administrator",true); card.add(create,g);
        g.gridy++; JButton back=Theme.button("Back",false); card.add(back,g);
        back.addActionListener(e->{new WelcomeFrame().setVisible(true);dispose();});
        create.addActionListener(e->{
            char[] a=password.getPassword(), b=confirm.getPassword();
            try {
                if(name.getText().isBlank()||email.getText().isBlank()||!email.getText().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) { Theme.error(this,"Enter a name and valid email address."); return; }
                if(a.length<12){Theme.error(this,"Use a password with at least 12 characters.");return;}
                if(!Arrays.equals(a,b)){Theme.error(this,"The passwords do not match.");return;}
                new AdminAccountStore().create(name.getText(),email.getText(),a);
                JOptionPane.showMessageDialog(this,"Administrator account created. You can now sign in.");
                new AdminLoginFrame().setVisible(true); dispose();
            } catch(IllegalStateException ex){Theme.error(this,"An administrator account is already configured.");}
            catch(IOException ex){Theme.error(this,"Could not save administrator settings.");System.err.println(ex.getMessage());}
            finally{Arrays.fill(a,'\0');Arrays.fill(b,'\0');}
        });
        JScrollPane scroll = new JScrollPane(card);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        add(scroll);
        Theme.fitAndCenter(this, 700, 680);
    }
}
