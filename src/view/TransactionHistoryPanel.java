package view;

import controller.TransactionController;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.sql.SQLException;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import model.Transaction;

public class TransactionHistoryPanel extends JPanel {
    private final TransactionController controller = new TransactionController();

    private JTextField customerIdField;
    private JTextField dateField;
    private DefaultTableModel tableModel;

    public TransactionHistoryPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        add(buildFilterBar(), BorderLayout.NORTH);
        add(buildTable(), BorderLayout.CENTER);

        search();
    }

    private JPanel buildFilterBar() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        customerIdField = new JTextField(10);
        dateField = new JTextField(12); // YYYY-MM-DD

        JButton searchBtn = new JButton("Search");
        JButton resetBtn = new JButton("Show All");

        searchBtn.addActionListener(e -> search());
        resetBtn.addActionListener(e -> {
            customerIdField.setText("");
            dateField.setText("");
            search();
        });

        panel.add(new JLabel("Customer ID:"));
        panel.add(customerIdField);
        panel.add(new JLabel("Date (YYYY-MM-DD):"));
        panel.add(dateField);
        panel.add(searchBtn);
        panel.add(resetBtn);
        return panel;
    }

    private JScrollPane buildTable() {
        String[] cols = {
                "Tx ID", "Customer ID", "Customer Name", "Subtotal",
                "Tax", "Discount", "Total", "Pts Earned", "Pts Redeemed",
                "Payment", "Date/Time"
        };
        tableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        return new JScrollPane(new JTable(tableModel));
    }

    private void search() {
        tableModel.setRowCount(0);
        try {
            List<Transaction> list = controller.searchTransactions(
                    customerIdField.getText(),
                    dateField.getText()
            );
            for (Transaction tx : list) {
                tableModel.addRow(new Object[]{
                        tx.getTransactionId(),
                        tx.getCustomerId(),
                        tx.getCustomerName() == null ? "Walk-in" : tx.getCustomerName(),
                        tx.getSubtotal(),
                        tx.getTaxAmount(),
                        tx.getDiscountAmount(),
                        tx.getTotalAmount(),
                        tx.getPointsEarned(),
                        tx.getPointsRedeemed(),
                        tx.getPaymentMethod(),
                        tx.getCreatedAt()
                });
            }
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, "Invalid Customer ID or Date format (use YYYY-MM-DD).");
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Failed to load transactions: " + ex.getMessage());
        }
    }
}