package edu.quiz.ui;

import edu.quiz.dao.AdminManagementDao;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.util.*;

public final class AdminManagementPanel extends JPanel {
    private final AdminManagementDao dao = new AdminManagementDao();

    public AdminManagementPanel() {
        this(null);
    }

    public AdminManagementPanel(String administratorEmail) {
        super(new BorderLayout());
        setBackground(Theme.BG);
        setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("Segoe UI", Font.BOLD, 13));
        for (var entity : dao.entities()) tabs.addTab(entity.label(), new EntityView(entity));
        tabs.addTab("Admin Accounts", new AdminAccountsPanel(administratorEmail));
        add(tabs);
    }

    private final class EntityView extends JPanel {
        private final AdminManagementDao.Entity entity;
        private final DefaultTableModel model;
        private final JTable table;
        private final JComboBox<FilterChoice> departmentFilter = new JComboBox<>();
        private final JComboBox<FilterChoice> yearFilter = new JComboBox<>();
        private final JComboBox<FilterChoice> instructorFilter = new JComboBox<>();
        private boolean hasSubjectFilters;
        private boolean hasDepartmentFilter;
        private boolean hasInstructorFilter;
        private boolean refreshingFilters;

        EntityView(AdminManagementDao.Entity entity) {
            super(new BorderLayout(10, 10));
            this.entity = entity;
            setBackground(Color.WHITE);
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            Vector<String> headers = new Vector<>();
            headers.add("ID");
            for (var field : entity.fields()) if (!field.secret()) headers.add(field.label());
            model = new DefaultTableModel(headers, 0) {
                @Override public boolean isCellEditable(int row, int column) { return false; }
            };
            table = new JTable(model);
            table.setRowHeight(30);
            table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
            table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
            add(new JScrollPane(table), BorderLayout.CENTER);

            hasSubjectFilters = "TB_Subject".equals(entity.table());
            hasDepartmentFilter = "TB_Instructors".equals(entity.table());
            hasInstructorFilter = "TB_Doctors_Subjects".equals(entity.table());
            if (hasSubjectFilters || hasDepartmentFilter || hasInstructorFilter) {
                Theme.filterCombo(departmentFilter);
                Theme.filterCombo(yearFilter);
                Theme.filterCombo(instructorFilter);
                JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
                filters.setOpaque(false);
                if (hasSubjectFilters) {
                    filters.add(Theme.label("Department", 13, true, Theme.INK));
                    filters.add(departmentFilter);
                    filters.add(Theme.label("Academic year", 13, true, Theme.INK));
                    filters.add(yearFilter);
                } else if (hasDepartmentFilter) {
                    filters.add(Theme.label("Department", 13, true, Theme.INK));
                    filters.add(departmentFilter);
                } else {
                    filters.add(Theme.label("Instructor", 13, true, Theme.INK));
                    filters.add(instructorFilter);
                }
                if (hasSubjectFilters || hasDepartmentFilter) try {
                    departmentFilter.addItem(new FilterChoice(0, "All departments"));
                    var departmentField = entity.fields().stream()
                            .filter(field -> "Departments_department_id".equals(field.column()))
                            .findFirst().orElseThrow();
                    for (var choice : dao.choices(departmentField))
                        departmentFilter.addItem(new FilterChoice(choice.id(), choice.label()));
                } catch (SQLException ex) {
                    Theme.error(this, "Could not load department filters.");
                    System.err.println(ex.getMessage());
                }
                if (hasSubjectFilters) {
                    yearFilter.addItem(new FilterChoice(-1, "All years"));
                    for (int year = 1; year <= 4; year++) yearFilter.addItem(new FilterChoice(year, "Year " + year));
                    yearFilter.addItem(new FilterChoice(0, "Year not assigned"));
                }
                if (hasInstructorFilter) try {
                    instructorFilter.addItem(new FilterChoice(0, "All instructors"));
                    var instructorField = entity.fields().stream()
                            .filter(field -> "Doctors_Doctor_Id".equals(field.column()))
                            .findFirst().orElseThrow();
                    for (var choice : dao.choices(instructorField))
                        instructorFilter.addItem(new FilterChoice(choice.id(), choice.label()));
                } catch (SQLException ex) {
                    Theme.error(this, "Could not load instructor filters.");
                    System.err.println(ex.getMessage());
                }
                add(filters, BorderLayout.NORTH);
                if (hasSubjectFilters || hasDepartmentFilter) departmentFilter.addActionListener(e -> { if (!refreshingFilters) reload(); });
                if (hasSubjectFilters) yearFilter.addActionListener(e -> { if (!refreshingFilters) reload(); });
                if (hasInstructorFilter) instructorFilter.addActionListener(e -> { if (!refreshingFilters) reload(); });
            }

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            actions.setOpaque(false);
            JButton addButton = Theme.button("Add", true);
            JButton editButton = Theme.button("Edit", false);
            JButton deleteButton = Theme.button("Delete", false);
            JButton refreshButton = Theme.button("Refresh", false);
            actions.add(addButton); actions.add(editButton); actions.add(deleteButton); actions.add(refreshButton);
            add(actions, BorderLayout.SOUTH);
            addButton.addActionListener(e -> edit(null));
            editButton.addActionListener(e -> {
                int row = table.getSelectedRow();
                if (row < 0) { Theme.error(this, "Select a record first."); return; }
                edit((Integer) model.getValueAt(row, 0));
            });
            deleteButton.addActionListener(e -> removeSelected());
            refreshButton.addActionListener(e -> { refreshFilterChoices(); reload(); });
            reload();
        }

        private void reload() {
            model.setRowCount(0);
            try {
                Map<String, Map<Integer, String>> lookupLabels = new HashMap<>();
                for (var field : entity.fields()) if (field.isLookup()) {
                    Map<Integer, String> labels = new HashMap<>();
                    for (var option : dao.choices(field)) labels.put(option.id(), option.label());
                    lookupLabels.put(field.column(), labels);
                }
                for (var row : dao.list(entity)) {
                    if (!matchesFilters(row.values())) continue;
                    Vector<Object> data = new Vector<>();
                    data.add(row.id());
                    for (var field : entity.fields()) if (!field.secret()) {
                        String value = row.values().getOrDefault(field.column(), "");
                        if ("Academic_Year".equals(field.column()) && value.isBlank()) value = "Not assigned";
                        if (field.isLookup() && !value.isBlank()) {
                            try { value = lookupLabels.get(field.column()).getOrDefault(Integer.parseInt(value), value); }
                            catch (NumberFormatException ignored) { }
                        }
                        data.add(value);
                    }
                    model.addRow(data);
                }
                if ((hasSubjectFilters || hasDepartmentFilter || hasInstructorFilter) && model.getRowCount() == 0) {
                    Object[] emptyRow = new Object[model.getColumnCount()];
                    emptyRow[1] = hasSubjectFilters ? "No subjects match these filters"
                            : hasDepartmentFilter ? "No instructors match this department"
                            : "No instructor-subject assignments match this filter";
                    model.addRow(emptyRow);
                }
            } catch (SQLException ex) {
                Theme.error(this, "Could not load " + entity.label().toLowerCase() + ". Check the database connection.");
                System.err.println(ex.getMessage());
            }
        }

        private void edit(Integer id) {
            Map<String, String> initial = new HashMap<>();
            if (id != null) {
                try {
                    var row = dao.list(entity).stream().filter(item -> item.id() == id).findFirst().orElseThrow();
                    initial.putAll(row.values());
                } catch (Exception ex) {
                    Theme.error(this, "Could not read the selected record.");
                    return;
                }
            }

            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints g = new GridBagConstraints();
            g.insets = new Insets(5, 7, 5, 7);
            g.fill = GridBagConstraints.HORIZONTAL;
            g.weightx = 1;
            Map<String, JComponent> inputs = new LinkedHashMap<>();
            for (var field : entity.fields()) {
                g.gridx = 0; g.gridy++;
                String label = field.label();
                if (field.secret() && id != null) label += " (leave blank to keep current)";
                form.add(new JLabel(label), g);
                g.gridx = 1;
                JComponent input;
                if (field.isLookup()) {
                    JComboBox<AdminManagementDao.Choice> combo = new JComboBox<>();
                    try {
                        for (var choice : dao.choices(field)) combo.addItem(choice);
                    } catch (SQLException ex) {
                        Theme.error(this, "Could not load choices for " + field.label() + ".");
                        System.err.println(ex.getMessage());
                        return;
                    }
                    if (combo.getItemCount() == 0) {
                        String emptyText = "TB_Subject".equals(field.lookupTable())
                                ? "Set the subject year first" : "Add a related record first";
                        combo.addItem(new AdminManagementDao.Choice(-1, emptyText));
                        combo.setEnabled(false);
                    } else {
                        String current = initial.get(field.column());
                        if (current != null) for (int i = 0; i < combo.getItemCount(); i++) {
                            if (Integer.toString(combo.getItemAt(i).id()).equals(current)) { combo.setSelectedIndex(i); break; }
                        }
                    }
                    input = combo;
                } else if ("Academic_Year".equals(field.column())) {
                    JComboBox<YearChoice> year = new JComboBox<>();
                    year.addItem(new YearChoice(0, "Select year"));
                    for (int value = 1; value <= 4; value++) year.addItem(new YearChoice(value, "Year " + value));
                    String currentYear = initial.get(field.column());
                    if (currentYear != null) for (int i = 0; i < year.getItemCount(); i++) {
                        if (Integer.toString(year.getItemAt(i).year()).equals(currentYear)) { year.setSelectedIndex(i); break; }
                    }
                    input = year;
                } else if (field.secret()) {
                    input = new JPasswordField();
                } else {
                    input = Theme.field();
                    ((JTextField) input).setText(initial.getOrDefault(field.column(), ""));
                }
                inputs.put(field.column(), input);
                form.add(input, g);
            }

            Theme.styleTree(form);
            int choice = JOptionPane.showConfirmDialog(this, form, id == null ? "Add " + entity.label() : "Edit " + entity.label(),
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) return;
            Map<String, String> values = new LinkedHashMap<>();
            for (var field : entity.fields()) {
                JComponent input = inputs.get(field.column());
                String value;
                if (field.isLookup()) {
                    Object selected = ((JComboBox<?>) input).getSelectedItem();
                    if (!(selected instanceof AdminManagementDao.Choice selectedChoice) || selectedChoice.id() < 0) {
                        Theme.error(this, "TB_Subject".equals(field.lookupTable())
                                ? "Set the subject's academic year first, then assign it to the instructor."
                                : "Add the related record first, then choose it from the list.");
                        return;
                    }
                    value = Integer.toString(selectedChoice.id());
                } else if ("Academic_Year".equals(field.column())) {
                    YearChoice selected = (YearChoice) ((JComboBox<?>) input).getSelectedItem();
                    value = selected == null || selected.year() == 0 ? "" : Integer.toString(selected.year());
                } else if (input instanceof JPasswordField password) {
                    value = new String(password.getPassword()).trim();
                } else {
                    value = ((JTextField) input).getText().trim();
                }
                if (field.numeric() && !value.isEmpty()) {
                    try { Integer.parseInt(value); }
                    catch (NumberFormatException ex) { Theme.error(this, field.label() + " must be a whole number."); return; }
                }
                values.put(field.column(), value);
            }
            try {
                dao.save(entity, id, values);
                reload();
            } catch (IllegalArgumentException ex) {
                Theme.error(this, ex.getMessage());
            } catch (SQLException ex) {
                Theme.error(this, "Could not save this record. Check required relationships and duplicate values.");
                System.err.println(ex.getMessage());
            }
        }

        private void removeSelected() {
            int row = table.getSelectedRow();
            if (row < 0) { Theme.error(this, "Select a record first."); return; }
            int confirm = JOptionPane.showConfirmDialog(this, "Delete selected record?", "Confirm deletion",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (confirm != JOptionPane.YES_OPTION) return;
            try {
                dao.delete(entity, (Integer) model.getValueAt(row, 0));
                reload();
            } catch (SQLException ex) {
                Theme.error(this, "This record cannot be deleted while related records depend on it.");
                System.err.println(ex.getMessage());
            }
        }

        private boolean matchesFilters(Map<String, String> values) {
            if (hasSubjectFilters || hasDepartmentFilter) {
                FilterChoice department = (FilterChoice) departmentFilter.getSelectedItem();
                if (department != null && department.id() != 0
                        && !Integer.toString(department.id()).equals(values.get("Departments_department_id"))) return false;
            }
            if (hasSubjectFilters) {
                FilterChoice year = (FilterChoice) yearFilter.getSelectedItem();
                if (year != null && year.id() != -1) {
                    String actualYear = values.getOrDefault("Academic_Year", "");
                    if (year.id() == 0 ? !actualYear.isBlank() : !Integer.toString(year.id()).equals(actualYear)) return false;
                }
            }
            if (hasInstructorFilter) {
                FilterChoice instructor = (FilterChoice) instructorFilter.getSelectedItem();
                if (instructor != null && instructor.id() != 0
                        && !Integer.toString(instructor.id()).equals(values.get("Doctors_Doctor_Id"))) return false;
            }
            return true;
        }

        private void refreshFilterChoices() {
            refreshingFilters = true;
            try {
                if (hasSubjectFilters || hasDepartmentFilter) {
                    FilterChoice selected = (FilterChoice) departmentFilter.getSelectedItem();
                    int keepId = selected == null ? 0 : selected.id();
                    departmentFilter.removeAllItems();
                    departmentFilter.addItem(new FilterChoice(0, "All departments"));
                    try {
                        var field = entity.fields().stream().filter(f -> "Departments_department_id".equals(f.column())).findFirst().orElseThrow();
                        for (var choice : dao.choices(field)) departmentFilter.addItem(new FilterChoice(choice.id(), choice.label()));
                    } catch (SQLException ex) { System.err.println(ex.getMessage()); }
                    selectFilter(departmentFilter, keepId);
                }
                if (hasInstructorFilter) {
                    FilterChoice selected = (FilterChoice) instructorFilter.getSelectedItem();
                    int keepId = selected == null ? 0 : selected.id();
                    instructorFilter.removeAllItems();
                    instructorFilter.addItem(new FilterChoice(0, "All instructors"));
                    try {
                        var field = entity.fields().stream().filter(f -> "Doctors_Doctor_Id".equals(f.column())).findFirst().orElseThrow();
                        for (var choice : dao.choices(field)) instructorFilter.addItem(new FilterChoice(choice.id(), choice.label()));
                    } catch (SQLException ex) { System.err.println(ex.getMessage()); }
                    selectFilter(instructorFilter, keepId);
                }
            } finally { refreshingFilters = false; }
        }

        private void selectFilter(JComboBox<FilterChoice> combo, int id) {
            for (int i = 0; i < combo.getItemCount(); i++) {
                if (combo.getItemAt(i).id() == id) { combo.setSelectedIndex(i); return; }
            }
            combo.setSelectedIndex(0);
        }
    }

    private record FilterChoice(int id, String label) {
        @Override public String toString() { return label; }
    }

    private record YearChoice(int year, String label) {
        @Override public String toString() { return label; }
    }
}
