package view;

import controller.TransactionController;
import controller.TransactionController.CartLine;
import controller.TransactionController.CustomerLookup;
import controller.TransactionController.MenuCatalogEntry;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.DefaultTableModel;
import model.Transaction;
import util.PointsCalculator;

public class PosCheckoutPanel extends JPanel {
    private final TransactionController controller = new TransactionController();

    private JComboBox<MenuCatalogEntry> menuCombo;
    private JSpinner qtySpinner;
    private DefaultTableModel cartModel;
    private JTable cartTable;

    private JTextField customerSearchField;
    private JLabel customerStatusLabel;
    private CustomerLookup activeCustomer;

    private JSpinner redeemSpinner;
    private JComboBox<String> paymentCombo;

    private JLabel subtotalLabel = new JLabel("RM 0.00");
    private JLabel taxLabel = new JLabel("RM 0.00");
    private JLabel discountLabel = new JLabel("RM 0.00");
    private JLabel totalLabel = new JLabel("RM 0.00");
    private JLabel pointsEarnedLabel = new JLabel("0 pts");

    private final List<CartLine> cartLines = new ArrayList<>();

    public PosCheckoutPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        add(buildTopBar(), BorderLayout.NORTH);
        add(buildCartTable(), BorderLayout.CENTER);
        add(buildSummaryPanel(), BorderLayout.SOUTH);

        loadMenuItems();
    }

    private JPanel buildTopBar() {
        JPanel container = new JPanel(new GridLayout(2, 1, 6, 6));

        JPanel itemRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        menuCombo = new JComboBox<>();
        qtySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 99, 1));
        JButton addBtn = new JButton("Add Item");
        JButton removeBtn = new JButton("Remove Selected");
        JButton refreshMenuBtn = new JButton("Refresh Menu");

        addBtn.addActionListener(e -> addItemToCart());
        removeBtn.addActionListener(e -> removeSelectedCartRow());
        refreshMenuBtn.addActionListener(e -> loadMenuItems());

        itemRow.add(new JLabel("Menu Item:"));
        itemRow.add(menuCombo);
        itemRow.add(new JLabel("Qty:"));
        itemRow.add(qtySpinner);
        itemRow.add(addBtn);
        itemRow.add(removeBtn);
        itemRow.add(refreshMenuBtn);

        JPanel custRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        customerSearchField = new JTextField(16);
        JButton findCustBtn = new JButton("Find Member");
        JButton clearCustBtn = new JButton("Walk-in");
        customerStatusLabel = new JLabel("Guest (Walk-in)");

        findCustBtn.addActionListener(e -> lookupCustomer());
        clearCustBtn.addActionListener(e -> clearCustomer());

        custRow.add(new JLabel("Member ID / Phone:"));
        custRow.add(customerSearchField);
        custRow.add(findCustBtn);
        custRow.add(clearCustBtn);
        custRow.add(customerStatusLabel);

        container.add(itemRow);
        container.add(custRow);
        return container;
    }

    private JScrollPane buildCartTable() {
        String[] cols = {"Item ID", "Item Name", "Unit Price (RM)", "Qty", "Line Total (RM)"};
        cartModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        cartTable = new JTable(cartModel);
        return new JScrollPane(cartTable);
    }

    private JPanel buildSummaryPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createTitledBorder("Checkout & Points"));

        JPanel totalsGrid = new JPanel(new GridLayout(2, 5, 10, 4));
        totalsGrid.add(new JLabel("Subtotal:"));
        totalsGrid.add(new JLabel("Tax (6%):"));
        totalsGrid.add(new JLabel("Points Discount:"));
        totalsGrid.add(new JLabel("Total Payable:"));
        totalsGrid.add(new JLabel("Points Earned:"));

        totalsGrid.add(subtotalLabel);
        totalsGrid.add(taxLabel);
        totalsGrid.add(discountLabel);
        totalsGrid.add(totalLabel);
        totalsGrid.add(pointsEarnedLabel);

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        redeemSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 50000, 50));
        redeemSpinner.addChangeListener(e -> recalculateSummary());

        paymentCombo = new JComboBox<>(new String[]{"CASH", "QR_PAY", "CARD"});
        JButton checkoutBtn = new JButton("Complete Checkout");
        checkoutBtn.addActionListener(e -> processCheckout());

        actionRow.add(new JLabel("Redeem Points:"));
        actionRow.add(redeemSpinner);
        actionRow.add(new JLabel("Payment:"));
        actionRow.add(paymentCombo);
        actionRow.add(checkoutBtn);

        panel.add(totalsGrid, BorderLayout.CENTER);
        panel.add(actionRow, BorderLayout.SOUTH);
        return panel;
    }

    private void loadMenuItems() {
        menuCombo.removeAllItems();
        try {
            for (MenuCatalogEntry item : controller.loadAvailableMenuItems()) {
                menuCombo.addItem(item);
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Failed to load menu: " + e.getMessage());
        }
    }

    private void lookupCustomer() {
        try {
            CustomerLookup found = controller.findCustomerByIdOrPhone(customerSearchField.getText());
            if (found == null) {
                JOptionPane.showMessageDialog(this, "Active member not found.");
                return;
            }
            activeCustomer = found;
            customerStatusLabel.setText(found.name + " | " + found.points + " pts (" + found.tier + ")");
            recalculateSummary();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Customer lookup error: " + e.getMessage());
        }
    }

    private void clearCustomer() {
        activeCustomer = null;
        customerSearchField.setText("");
        redeemSpinner.setValue(0);
        customerStatusLabel.setText("Guest (Walk-in)");
        recalculateSummary();
    }

    private void addItemToCart() {
        MenuCatalogEntry selected = (MenuCatalogEntry) menuCombo.getSelectedItem();
        if (selected == null) {
            return;
        }
        int qty = (Integer) qtySpinner.getValue();
        CartLine line = new CartLine(selected.itemId, selected.name, selected.price, qty);
        cartLines.add(line);

        cartModel.addRow(new Object[]{
                line.itemId,
                line.itemName,
                line.unitPrice.setScale(2, RoundingMode.HALF_UP),
                line.quantity,
                line.getLineTotal().setScale(2, RoundingMode.HALF_UP)
        });
        recalculateSummary();
    }

    private void removeSelectedCartRow() {
        int row = cartTable.getSelectedRow();
        if (row >= 0 && row < cartLines.size()) {
            cartLines.remove(row);
            cartModel.removeRow(row);
            recalculateSummary();
        }
    }

    private void recalculateSummary() {
        BigDecimal subtotal = BigDecimal.ZERO;
        for (CartLine line : cartLines) {
            subtotal = subtotal.add(line.getLineTotal());
        }

        BigDecimal tax = PointsCalculator.calculateTax(subtotal, PointsCalculator.DEFAULT_TAX_RATE);
        int requestedRedeem = (Integer) redeemSpinner.getValue();
        int availablePts = (activeCustomer == null) ? 0 : activeCustomer.points;
        int validRedeem = (activeCustomer == null)
                ? 0
                : PointsCalculator.maxRedeemablePoints(Math.min(availablePts, Math.max(0, requestedRedeem)), subtotal.add(tax));

        BigDecimal discount = PointsCalculator.calculateRedemptionDiscount(validRedeem);
        BigDecimal total = PointsCalculator.calculateTotal(subtotal, tax, discount);
        int earned = (activeCustomer == null) ? 0 : PointsCalculator.calculatePointsEarned(total);

        subtotalLabel.setText("RM " + subtotal.setScale(2, RoundingMode.HALF_UP));
        taxLabel.setText("RM " + tax.setScale(2, RoundingMode.HALF_UP));
        discountLabel.setText("-RM " + discount.setScale(2, RoundingMode.HALF_UP));
        totalLabel.setText("RM " + total.setScale(2, RoundingMode.HALF_UP));
        pointsEarnedLabel.setText(earned + " pts");
    }

    private void processCheckout() {
        if (cartLines.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please add at least one item to the cart.");
            return;
        }

        Integer custId = (activeCustomer == null) ? null : activeCustomer.customerId;
        int availPts = (activeCustomer == null) ? 0 : activeCustomer.points;
        int redeemPts = (Integer) redeemSpinner.getValue();
        String paymentMethod = (String) paymentCombo.getSelectedItem();

        try {
            Transaction tx = controller.checkout(custId, availPts, cartLines, redeemPts, paymentMethod);
            JOptionPane.showMessageDialog(
                    this,
                    "Receipt #" + tx.getTransactionId() + "\n" +
                    "Total: RM " + tx.getTotalAmount() + "\n" +
                    "Points Redeemed: " + tx.getPointsRedeemed() + "\n" +
                    "Points Earned: " + tx.getPointsEarned()
            );

            cartLines.clear();
            cartModel.setRowCount(0);
            redeemSpinner.setValue(0);
            clearCustomer();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Checkout failed: " + e.getMessage());
        }
    }
}