package controller;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import model.Transaction;
import util.DatabaseConnection;
import util.PointsCalculator;

public class TransactionController {

    public static class CartLine {
        public final int itemId;
        public final String itemName;
        public final BigDecimal unitPrice;
        public final int quantity;

        public CartLine(int itemId, String itemName, BigDecimal unitPrice, int quantity) {
            this.itemId = itemId;
            this.itemName = itemName;
            this.unitPrice = unitPrice;
            this.quantity = quantity;
        }

        public BigDecimal getLineTotal() {
            return unitPrice.multiply(BigDecimal.valueOf(quantity));
        }
    }

    public static class MenuCatalogEntry {
        public final int itemId;
        public final String name;
        public final String category;
        public final BigDecimal price;

        public MenuCatalogEntry(int itemId, String name, String category, BigDecimal price) {
            this.itemId = itemId;
            this.name = name;
            this.category = category;
            this.price = price;
        }

        @Override
        public String toString() {
            return name + " (RM " + price + ")";
        }
    }

    public static class CustomerLookup {
        public final int customerId;
        public final String name;
        public final String phone;
        public final int points;
        public final String tier;

        public CustomerLookup(int customerId, String name, String phone, int points, String tier) {
            this.customerId = customerId;
            this.name = name;
            this.phone = phone;
            this.points = points;
            this.tier = tier;
        }

        @Override
        public String toString() {
            return "#" + customerId + " - " + name + " (" + points + " pts)";
        }
    }

    public List<MenuCatalogEntry> loadAvailableMenuItems() throws SQLException {
        List<MenuCatalogEntry> items = new ArrayList<>();
        String sql = "SELECT item_id, name, category, price FROM menu_items WHERE is_available = 1 ORDER BY name";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                items.add(new MenuCatalogEntry(
                        rs.getInt("item_id"),
                        rs.getString("name"),
                        rs.getString("category"),
                        rs.getBigDecimal("price")
                ));
            }
        }
        return items;
    }

    public CustomerLookup findCustomerByIdOrPhone(String query) throws SQLException {
        String trimmed = (query == null) ? "" : query.trim();
        if (trimmed.isEmpty()) {
            return null;
        }

        String sql = "SELECT customer_id, name, phone, points, membership_tier " +
                     "FROM customers WHERE is_active = 1 AND (CAST(customer_id AS CHAR) = ? OR phone = ?) LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, trimmed);
            ps.setString(2, trimmed);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new CustomerLookup(
                            rs.getInt("customer_id"),
                            rs.getString("name"),
                            rs.getString("phone"),
                            rs.getInt("points"),
                            rs.getString("membership_tier")
                    );
                }
            }
        }
        return null;
    }

    public Transaction checkout(
            Integer customerId,
            int currentCustomerPoints,
            List<CartLine> cartItems,
            int pointsToRedeem,
            String paymentMethod
    ) throws SQLException {
        if (cartItems == null || cartItems.isEmpty()) {
            throw new IllegalArgumentException("Cart cannot be empty.");
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        for (CartLine line : cartItems) {
            subtotal = subtotal.add(line.getLineTotal());
        }

        BigDecimal tax = PointsCalculator.calculateTax(subtotal, PointsCalculator.DEFAULT_TAX_RATE);
        int validRedeem = (customerId == null)
                ? 0
                : PointsCalculator.maxRedeemablePoints(
                        Math.min(currentCustomerPoints, Math.max(0, pointsToRedeem)),
                        subtotal.add(tax)
                );

        BigDecimal discount = PointsCalculator.calculateRedemptionDiscount(validRedeem);
        BigDecimal total = PointsCalculator.calculateTotal(subtotal, tax, discount);
        int pointsEarned = (customerId == null) ? 0 : PointsCalculator.calculatePointsEarned(total);

        String insertTxSql =
                "INSERT INTO transactions " +
                "(customer_id, subtotal, tax_amount, discount_amount, total_amount, points_earned, points_redeemed, payment_method) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        String insertItemSql =
                "INSERT INTO transaction_items (transaction_id, item_id, quantity, unit_price) VALUES (?, ?, ?, ?)";

        String updateCustomerPointsSql =
                "UPDATE customers SET points = GREATEST(0, points - ? + ?) WHERE customer_id = ?";

        Connection conn = null;
        try {
            conn = DatabaseConnection.getConnection();
            conn.setAutoCommit(false);

            int generatedTxId;
            try (PreparedStatement ps = conn.prepareStatement(insertTxSql, Statement.RETURN_GENERATED_KEYS)) {
                if (customerId == null) {
                    ps.setNull(1, Types.INTEGER);
                } else {
                    ps.setInt(1, customerId);
                }
                ps.setBigDecimal(2, subtotal);
                ps.setBigDecimal(3, tax);
                ps.setBigDecimal(4, discount);
                ps.setBigDecimal(5, total);
                ps.setInt(6, pointsEarned);
                ps.setInt(7, validRedeem);
                ps.setString(8, paymentMethod);
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Failed to retrieve generated transaction ID.");
                    }
                    generatedTxId = keys.getInt(1);
                }
            }

            try (PreparedStatement itemPs = conn.prepareStatement(insertItemSql)) {
                for (CartLine line : cartItems) {
                    itemPs.setInt(1, generatedTxId);
                    itemPs.setInt(2, line.itemId);
                    itemPs.setInt(3, line.quantity);
                    itemPs.setBigDecimal(4, line.unitPrice);
                    itemPs.addBatch();
                }
                itemPs.executeBatch();
            }

            if (customerId != null) {
                try (PreparedStatement custPs = conn.prepareStatement(updateCustomerPointsSql)) {
                    custPs.setInt(1, validRedeem);
                    custPs.setInt(2, pointsEarned);
                    custPs.setInt(3, customerId);
                    custPs.executeUpdate();
                }
            }

            conn.commit();

            Transaction tx = new Transaction();
            tx.setTransactionId(generatedTxId);
            tx.setCustomerId(customerId);
            tx.setSubtotal(subtotal);
            tx.setTaxAmount(tax);
            tx.setDiscountAmount(discount);
            tx.setTotalAmount(total);
            tx.setPointsEarned(pointsEarned);
            tx.setPointsRedeemed(validRedeem);
            tx.setPaymentMethod(paymentMethod);
            return tx;
        } catch (SQLException e) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {
                }
            }
            throw e;
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException ignored) {
                }
            }
        }
    }

    public List<Transaction> searchTransactions(String customerIdFilter, String dateYyyyMmDd) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT t.transaction_id, t.customer_id, c.name AS customer_name, " +
                "t.subtotal, t.tax_amount, t.discount_amount, t.total_amount, " +
                "t.points_earned, t.points_redeemed, t.payment_method, t.created_at " +
                "FROM transactions t " +
                "LEFT JOIN customers c ON t.customer_id = c.customer_id " +
                "WHERE 1=1 "
        );

        List<Object> params = new ArrayList<>();
        if (customerIdFilter != null && !customerIdFilter.trim().isEmpty()) {
            sql.append("AND t.customer_id = ? ");
            params.add(Integer.parseInt(customerIdFilter.trim()));
        }
        if (dateYyyyMmDd != null && !dateYyyyMmDd.trim().isEmpty()) {
            sql.append("AND DATE(t.created_at) = ? ");
            params.add(Date.valueOf(dateYyyyMmDd.trim()));
        }
        sql.append("ORDER BY t.created_at DESC");

        List<Transaction> results = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                Object p = params.get(i);
                if (p instanceof Integer) {
                    ps.setInt(i + 1, (Integer) p);
                } else if (p instanceof Date) {
                    ps.setDate(i + 1, (Date) p);
                }
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Transaction tx = new Transaction();
                    tx.setTransactionId(rs.getInt("transaction_id"));
                    int custId = rs.getInt("customer_id");
                    tx.setCustomerId(rs.wasNull() ? null : custId);
                    tx.setCustomerName(rs.getString("customer_name"));
                    tx.setSubtotal(rs.getBigDecimal("subtotal"));
                    tx.setTaxAmount(rs.getBigDecimal("tax_amount"));
                    tx.setDiscountAmount(rs.getBigDecimal("discount_amount"));
                    tx.setTotalAmount(rs.getBigDecimal("total_amount"));
                    tx.setPointsEarned(rs.getInt("points_earned"));
                    tx.setPointsRedeemed(rs.getInt("points_redeemed"));
                    tx.setPaymentMethod(rs.getString("payment_method"));
                    tx.setCreatedAt(rs.getTimestamp("created_at"));
                    results.add(tx);
                }
            }
        }
        return results;
    }
}