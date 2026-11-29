package edu.quiz.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Container;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JComponent;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

public final class Theme {
    public static final String FONT_FAMILY = "Segoe UI";
    public static final int CONTROL_HEIGHT = 42;
    public static final int FILTER_WIDTH = 190;
    public static final Font BODY_FONT = new Font(FONT_FAMILY, Font.PLAIN, 14);
    public static final Font CONTROL_FONT = new Font(FONT_FAMILY, Font.PLAIN, 14);
    public static final Font BUTTON_FONT = new Font(FONT_FAMILY, Font.BOLD, 14);
    public static final Font TABLE_FONT = new Font(FONT_FAMILY, Font.PLAIN, 13);
    public static final Font TABLE_HEADER_FONT = new Font(FONT_FAMILY, Font.BOLD, 13);
    public static final Color NAVY = new Color(19, 38, 68), BLUE = new Color(39, 104, 190),
            BUTTON_TEXT = new Color(24, 43, 70), PRIMARY_BUTTON_BG = new Color(222, 235, 252),
            BG = new Color(244, 247, 251), INK = new Color(33, 48, 68), MUTED = new Color(104, 119, 139),
            WHITE = Color.WHITE;

    private Theme() {
    }

    public static void install() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        UIManager.put("Label.font", BODY_FONT);
        UIManager.put("Button.font", BUTTON_FONT);
        UIManager.put("TextField.font", CONTROL_FONT);
        UIManager.put("PasswordField.font", CONTROL_FONT);
        UIManager.put("FormattedTextField.font", CONTROL_FONT);
        UIManager.put("ComboBox.font", CONTROL_FONT);
        UIManager.put("Spinner.font", CONTROL_FONT);
        UIManager.put("TextArea.font", CONTROL_FONT);
        UIManager.put("CheckBox.font", BODY_FONT);
        UIManager.put("RadioButton.font", BODY_FONT);
        UIManager.put("Table.font", TABLE_FONT);
        UIManager.put("TableHeader.font", TABLE_HEADER_FONT);
        UIManager.put("TabbedPane.font", TABLE_HEADER_FONT);
        UIManager.put("List.font", BODY_FONT);
        UIManager.put("OptionPane.messageFont", new Font("Segoe UI", 0, 14));
        UIManager.put("Button.disabledText", new Color(105, 116, 131));
    }

    public static JLabel label(String text, int size, boolean bold, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(new Font(FONT_FAMILY, bold ? Font.BOLD : Font.PLAIN, size));
        l.setForeground(color);
        return l;
    }

    public static JButton button(String text, boolean primary) {
        JButton b = new JButton(text);
        b.setFont(BUTTON_FONT);
        b.setForeground(BUTTON_TEXT);
        b.setBackground(primary ? PRIMARY_BUTTON_BG : WHITE);
        b.setFocusPainted(false);
        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setRolloverEnabled(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(new CompoundBorder(new LineBorder(primary ? new Color(167, 195, 231) : new Color(215, 224, 235), 1, true),
                new EmptyBorder(10, 18, 10, 18)));
        b.setPreferredSize(new Dimension(b.getPreferredSize().width, CONTROL_HEIGHT));
        Color normal = primary ? PRIMARY_BUTTON_BG : WHITE;
        Color hover = primary ? new Color(205, 224, 249) : new Color(242, 246, 251);
        b.addChangeListener(e -> b.setBackground(b.getModel().isRollover() ? hover : normal));
        return b;
    }

    public static JPanel card() {
        JPanel p = new JPanel();
        p.setBackground(WHITE);
        p.setBorder(
                new CompoundBorder(new LineBorder(new Color(226, 232, 240), 1, true), new EmptyBorder(28, 32, 28, 32)));
        return p;
    }

    public static JTextField field() {
        JTextField f = new JTextField(22);
        f.setFont(CONTROL_FONT);
        f.setBorder(controlBorder());
        f.setPreferredSize(new Dimension(f.getPreferredSize().width, CONTROL_HEIGHT));
        return f;
    }

    /** Consistent compact width for dashboard filter dropdowns. */
    public static <T> JComboBox<T> filterCombo(JComboBox<T> combo) {
        combo.putClientProperty("quiz.filterCombo", Boolean.TRUE);
        combo.setFont(CONTROL_FONT);
        combo.setBorder(controlBorder());
        combo.setPreferredSize(new Dimension(FILTER_WIDTH, CONTROL_HEIGHT));
        combo.setMinimumSize(new Dimension(150, CONTROL_HEIGHT));
        combo.setMaximumSize(new Dimension(FILTER_WIDTH, CONTROL_HEIGHT));
        return combo;
    }

    public static JPasswordField password() {
        JPasswordField f = new JPasswordField(22);
        f.setFont(CONTROL_FONT);
        f.setBorder(controlBorder());
        f.setPreferredSize(new Dimension(f.getPreferredSize().width, CONTROL_HEIGHT));
        return f;
    }

    public static void frame(JFrame f) {
        f.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        f.getContentPane().setBackground(BG);
    }

    /** Apply the requested size within the usable display area and center after sizing. */
    public static void fitAndCenter(JFrame f, int requestedWidth, int requestedHeight) {
        styleTree(f.getContentPane());
        java.awt.Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int width = Math.min(requestedWidth, Math.max(420, usable.width - 16));
        int height = Math.min(requestedHeight, Math.max(340, usable.height - 16));
        f.setMinimumSize(new Dimension(Math.min(440, width), Math.min(340, height)));
        f.setSize(width, height);
        f.setLocationRelativeTo(null);
    }

    /** Apply shared typography and component sizing to a completed screen or dialog form. */
    public static void styleTree(java.awt.Component component) {
        if (component instanceof JTable table) {
            table.setFont(TABLE_FONT);
            table.setRowHeight(34);
            table.setShowVerticalLines(false);
            table.setGridColor(new Color(232, 237, 243));
            table.setSelectionBackground(new Color(224, 237, 253));
            table.setSelectionForeground(INK);
            table.getTableHeader().setFont(TABLE_HEADER_FONT);
            table.getTableHeader().setPreferredSize(new Dimension(1, 36));
            DefaultTableCellRenderer paddedCell = new DefaultTableCellRenderer() {
                @Override
                public java.awt.Component getTableCellRendererComponent(JTable owner, Object value,
                        boolean selected, boolean focused, int row, int column) {
                    java.awt.Component cell = super.getTableCellRendererComponent(
                            owner, value, selected, focused, row, column);
                    setBorder(new EmptyBorder(0, 6, 0, 4));
                    return cell;
                }
            };
            paddedCell.setHorizontalAlignment(SwingConstants.LEFT);
            table.setDefaultRenderer(Object.class, paddedCell);
            for (int column = 0; column < table.getColumnModel().getColumnCount(); column++)
                table.getColumnModel().getColumn(column).setCellRenderer(paddedCell);
        } else if (component instanceof JComboBox<?> combo) {
            combo.setFont(CONTROL_FONT);
            combo.setBorder(controlBorder());
            if (Boolean.TRUE.equals(combo.getClientProperty("quiz.filterCombo"))) {
                combo.setPreferredSize(new Dimension(FILTER_WIDTH, CONTROL_HEIGHT));
                combo.setMaximumSize(new Dimension(FILTER_WIDTH, CONTROL_HEIGHT));
            } else {
                Dimension preferred = combo.getPreferredSize();
                int width = Math.max(220, Math.min(300, preferred.width));
                combo.setPreferredSize(new Dimension(width, CONTROL_HEIGHT));
            }
        } else if (component instanceof JSpinner spinner) {
            spinner.setFont(CONTROL_FONT);
            spinner.setBorder(new LineBorder(new Color(210, 220, 231), 1, true));
            setHeight(spinner, CONTROL_HEIGHT);
            if (spinner.getEditor() instanceof JSpinner.DefaultEditor editor) {
                editor.getTextField().setFont(CONTROL_FONT);
                editor.getTextField().setBorder(new EmptyBorder(4, 8, 4, 8));
            }
        } else if (component instanceof JTextField textField) {
            textField.setFont(CONTROL_FONT);
            textField.setBorder(controlBorder());
            setHeight(textField, CONTROL_HEIGHT);
        } else if (component instanceof JButton button) {
            button.setFont(BUTTON_FONT);
            setHeight(button, CONTROL_HEIGHT);
        }
        if (component instanceof Container container && !(component instanceof JSpinner)) {
            for (java.awt.Component child : container.getComponents()) styleTree(child);
        }
    }

    private static void setHeight(JComponent component, int height) {
        Dimension preferred = component.getPreferredSize();
        if (preferred != null) component.setPreferredSize(new Dimension(preferred.width, height));
    }

    /** Slightly enlarge instructor create/edit dialogs and add form padding. */
    public static void styleDialogForm(JPanel form, int minimumWidth) {
        styleTree(form);
        form.setBorder(new EmptyBorder(12, 14, 12, 14));
        Dimension preferred = form.getPreferredSize();
        form.setPreferredSize(new Dimension(Math.max(minimumWidth, preferred.width + 28), preferred.height + 24));
    }

    private static CompoundBorder controlBorder() {
        return new CompoundBorder(new LineBorder(new Color(210, 220, 231), 1, true),
                new EmptyBorder(8, 12, 8, 12));
    }

    public static void error(Component p, String message) {
        JOptionPane.showMessageDialog(p, message, "Quiz Application", JOptionPane.ERROR_MESSAGE);
    }
}
