package controller;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import model.Customer;
import util.DatabaseConnection;

public class CustomerController {
    // Tier thresholds, based on lifetime points earned (RM1 = 10 points)
    public static final int SILVER_POINTS = 2000;
    public static final int GOLD_POINTS = 5000;

    /** Registers a new member (0 points, BRONZE tier). */
    public void addCustomer(String name, String phone) throws SQLException {
        String cleanName = validateName(name);
        String cleanPhone = validatePhone(phone);
        checkPhoneFree(cleanPhone, 0);

        executeUpdate("INSERT INTO customers (name, phone, points, membership_tier, is_active) "
                + "VALUES (?, ?, 0, 'BRONZE', 1)", cleanName, cleanPhone);
    }

    /** Updates profile details. Points and tier are never edited by hand. */
    public void updateCustomer(int customerId, String name, String phone) throws SQLException {
        String cleanName = validateName(name);
        String cleanPhone = validatePhone(phone);
        checkPhoneFree(cleanPhone, customerId);

        executeUpdate("UPDATE customers SET name = ?, phone = ? WHERE customer_id = ?",
                cleanName, cleanPhone, customerId);
    }

    /** Soft delete (active = false) or restore (active = true). */
    public void setActive(int customerId, boolean active) throws SQLException {
        executeUpdate("UPDATE customers SET is_active = ? WHERE customer_id = ?",
                active ? 1 : 0, customerId);
    }

    /** Lists members. A blank keyword returns everyone; otherwise matches ID, phone or name. */
    public List<Customer> searchCustomers(String keyword, boolean includeInactive) throws SQLException {
        String key = (keyword == null) ? "" : keyword.trim();
        String sql = "SELECT customer_id, name, phone, points, membership_tier, is_active "
                + "FROM customers WHERE (? = 1 OR is_active = 1) "
                + "AND (? = '' OR CAST(customer_id AS CHAR) = ? OR phone LIKE ? OR name LIKE ?) "
                + "ORDER BY customer_id";

        List<Customer> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, includeInactive ? 1 : 0);
            ps.setString(2, key);
            ps.setString(3, key);
            ps.setString(4, "%" + key + "%");
            ps.setString(5, "%" + key + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Customer c = new Customer();
                    c.setCustomerId(rs.getInt("customer_id"));
                    c.setName(rs.getString("name"));
                    c.setPhone(rs.getString("phone"));
                    c.setPoints(rs.getInt("points"));
                    c.setMembershipTier(rs.getString("membership_tier"));
                    c.setActive(rs.getInt("is_active") == 1);
                    list.add(c);
                }
            }
        }
        return list;
    }

    /**
     * Upgrades tiers using total points ever earned, so redeeming points
     * does not lower a member's tier. Tiers are never downgraded.
     */
    public void upgradeTiers() throws SQLException {
        String earned = "GREATEST(c.points, (SELECT COALESCE(SUM(t.points_earned), 0) "
                + "FROM transactions t WHERE t.customer_id = c.customer_id))";
        String sql = "UPDATE customers c SET c.membership_tier = CASE "
                + "WHEN " + earned + " >= ? THEN 'GOLD' "
                + "WHEN c.membership_tier <> 'GOLD' AND " + earned + " >= ? THEN 'SILVER' "
                + "ELSE c.membership_tier END "
                + "WHERE c.is_active = 1";
        executeUpdate(sql, GOLD_POINTS, SILVER_POINTS);
    }

    private String validateName(String name) {
        String value = (name == null) ? "" : name.trim();
        if (value.isEmpty() || value.length() > 100) {
            throw new IllegalArgumentException("Name is required (maximum 100 characters).");
        }
        return value;
    }

    private String validatePhone(String phone) {
        String value = (phone == null) ? "" : phone.replaceAll("[\\s-]", "");
        if (!value.matches("\\d{9,12}")) {
            throw new IllegalArgumentException("Phone must be 9 to 12 digits, e.g. 0123456789.");
        }
        return value;
    }

    private void checkPhoneFree(String phone, int ownId) throws SQLException {
        String sql = "SELECT customer_id, is_active FROM customers WHERE phone = ? AND customer_id <> ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, phone);
            ps.setInt(2, ownId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String hint = rs.getInt("is_active") == 1 ? "" : " (inactive, you can restore it)";
                    throw new IllegalArgumentException("Phone already used by member #"
                            + rs.getInt("customer_id") + hint + ".");
                }
            }
        }
    }

    private void executeUpdate(String sql, Object... params) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
        }
    }
}