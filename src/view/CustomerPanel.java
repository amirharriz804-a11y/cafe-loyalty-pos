package view;

import controller.CustomerController;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.SQLException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import model.Customer;

public class CustomerPanel extends JPanel {
    private final CustomerController controller = new CustomerController();

    private final JTextField searchField = new JTextField(16);
    private final JCheckBox inactiveCheck = new JCheckBox("Show inactive");
    private final JTextField nameField = new JTextField(20);
    private final JTextField phoneField = new JTextField(20);

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"Member ID", "Name", "Phone", "Points", "Tier", "Status"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);

    public CustomerPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        add(buildSearchBar(), BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> fillForm());
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(buildForm(), BorderLayout.SOUTH);

        refresh();
    }

    private JPanel buildSearchBar() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton searchBtn = new JButton("Search");
        JButton showAllBtn = new JButton("Show All");

        searchBtn.addActionListener(e -> refresh());
        searchField.addActionListener(e -> refresh());
        inactiveCheck.addActionListener(e -> refresh());
        showAllBtn.addActionListener(e -> {
            searchField.setText("");
            refresh();
        });

        panel.add(new JLabel("ID / Phone / Name:"));
        panel.add(searchField);
        panel.add(searchBtn);
        panel.add(showAllBtn);
        panel.add(inactiveCheck);
        return panel;
    }

    private JPanel buildForm() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Member Details"));

        JPanel fields = new JPanel(new GridLayout(2, 2, 6, 6));
        fields.add(new JLabel("Name:"));
        fields.add(nameField);
        fields.add(new JLabel("Phone:"));
        fields.add(phoneField);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton addBtn = new JButton("Register");
        JButton updateBtn = new JButton("Update");
        JButton deleteBtn = new JButton("Deactivate");
        JButton restoreBtn = new JButton("Restore");
        JButton clearBtn = new JButton("Clear");

        addBtn.addActionListener(e -> register());
        updateBtn.addActionListener(e -> update());
        deleteBtn.addActionListener(e -> changeStatus(false));
        restoreBtn.addActionListener(e -> changeStatus(true));
        clearBtn.addActionListener(e -> clearForm());

        buttons.add(addBtn);
        buttons.add(updateBtn);
        buttons.add(deleteBtn);
        buttons.add(restoreBtn);
        buttons.add(clearBtn);

        panel.add(fields, BorderLayout.CENTER);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    /** Public so the main dashboard can reload this tab after a checkout. */
    public void refresh() {
        try {
            controller.upgradeTiers();
            tableModel.setRowCount(0);
            for (Customer c : controller.searchCustomers(searchField.getText(), inactiveCheck.isSelected())) {
                tableModel.addRow(new Object[]{
                        c.getCustomerId(), c.getName(), c.getPhone(), c.getPoints(),
                        c.getMembershipTier(), c.isActive() ? "Active" : "Inactive"
                });
            }
        } catch (SQLException e) {
            showMessage("Failed to load members: " + e.getMessage());
        }
    }

    private void register() {
        try {
            controller.addCustomer(nameField.getText(), phoneField.getText());
            showMessage("Member registered.");
            clearForm();
            refresh();
        } catch (IllegalArgumentException e) {
            showMessage(e.getMessage());
        } catch (SQLException e) {
            showMessage("Registration failed: " + e.getMessage());
        }
    }

    private void update() {
        Integer id = selectedId();
        if (id == null) {
            return;
        }
        try {
            controller.updateCustomer(id, nameField.getText(), phoneField.getText());
            showMessage("Profile updated.");
            clearForm();
            refresh();
        } catch (IllegalArgumentException e) {
            showMessage(e.getMessage());
        } catch (SQLException e) {
            showMessage("Update failed: " + e.getMessage());
        }
    }

    private void changeStatus(boolean active) {
        Integer id = selectedId();
        if (id == null) {
            return;
        }
        String action = active ? "Restore" : "Deactivate";
        int answer = JOptionPane.showConfirmDialog(this, action + " member #" + id + "?",
                "Confirm", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            controller.setActive(id, active);
            clearForm();
            refresh();
        } catch (SQLException e) {
            showMessage(action + " failed: " + e.getMessage());
        }
    }

    private Integer selectedId() {
        int row = table.getSelectedRow();
        if (row < 0) {
            showMessage("Please select a member in the table first.");
            return null;
        }
        return (Integer) tableModel.getValueAt(row, 0);
    }

    private void fillForm() {
        int row = table.getSelectedRow();
        if (row >= 0) {
            nameField.setText((String) tableModel.getValueAt(row, 1));
            phoneField.setText((String) tableModel.getValueAt(row, 2));
        }
    }

    private void clearForm() {
        table.clearSelection();
        nameField.setText("");
        phoneField.setText("");
    }

    private void showMessage(String message) {
        JOptionPane.showMessageDialog(this, message);
    }

    // For testing this module on its own
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Customer Management");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.add(new CustomerPanel());
            frame.setSize(750, 500);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
