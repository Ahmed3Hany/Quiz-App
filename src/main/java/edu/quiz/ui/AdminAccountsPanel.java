package edu.quiz.ui;

import edu.quiz.security.AdminAccountStore;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.util.Arrays;
import javax.swing.JButton;
import javax.swing.JPasswordField;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JOptionPane;
import javax.swing.table.DefaultTableModel;

/** Local administrator accounts; available only inside the authenticated Admin workspace. */
final class AdminAccountsPanel extends JPanel {
    private final AdminAccountStore store = new AdminAccountStore();
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"Administrator name", "Email"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };

    AdminAccountsPanel() {
        super(new BorderLayout(8, 8));
        setBackground(java.awt.Color.WHITE);
        setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JTable table = new JTable(model);
        table.setFillsViewportHeight(true);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        JButton add = Theme.button("Add administrator", true);
        JButton refresh = Theme.button("Refresh", false);
        actions.add(add);
        actions.add(refresh);
        add(actions, BorderLayout.SOUTH);
        add.addActionListener(e -> addAccount());
        refresh.addActionListener(e -> reload());
        reload();
    }

    private void reload() {
        model.setRowCount(0);
        try {
            for (AdminAccountStore.Account account : store.accounts())
                model.addRow(new Object[]{account.name(), account.email()});
            if (model.getRowCount() == 0)
                model.addRow(new Object[]{"No administrator account is configured", "Contact the system administrator"});
        } catch (IOException ex) {
            model.addRow(new Object[]{"Administrator accounts could not be loaded", "Check the local configuration"});
            System.err.println(ex.getMessage());
        }
    }

    private void addAccount() {
        JTextField name = Theme.field();
        JTextField email = Theme.field();
        JPasswordField password = Theme.password();
        JPasswordField confirm = Theme.password();
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.gridy = 0; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(6, 8, 6, 8);
        addField(form, g, "Administrator name", name);
        addField(form, g, "Email", email);
        addField(form, g, "Password (12 characters minimum)", password);
        addField(form, g, "Confirm password", confirm);
        Theme.styleDialogForm(form, 520);

        if (JOptionPane.showConfirmDialog(this, new JScrollPane(form), "Add administrator",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        char[] first = password.getPassword();
        char[] second = confirm.getPassword();
        try {
            String accountName = name.getText().trim();
            String accountEmail = email.getText().trim();
            if (accountName.isBlank() || !accountEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                Theme.error(this, "Enter an administrator name and a valid email address.");
                return;
            }
            if (first.length < 12) {
                Theme.error(this, "Use a password with at least 12 characters.");
                return;
            }
            if (!Arrays.equals(first, second)) {
                Theme.error(this, "The passwords do not match.");
                return;
            }
            store.addAdmin(accountName, accountEmail, first);
            JOptionPane.showMessageDialog(this, "Administrator account added.",
                    "Admin Accounts", JOptionPane.INFORMATION_MESSAGE);
            reload();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            Theme.error(this, ex.getMessage());
        } catch (IOException ex) {
            Theme.error(this, "Could not save the administrator account. Check local file permissions.");
            System.err.println(ex.getMessage());
        } finally {
            Arrays.fill(first, '\0');
            Arrays.fill(second, '\0');
        }
    }

    private static void addField(JPanel form, GridBagConstraints g, String label, java.awt.Component input) {
        form.add(Theme.label(label, 13, true, Theme.INK), g);
        g.gridy++;
        form.add(input, g);
        g.gridy++;
    }
}
