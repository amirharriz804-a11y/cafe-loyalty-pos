package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseConnection {
    private static final String SERVER_URL = "jdbc:mysql://localhost:3306/";
    private static final String DB_NAME = "cafe_points_db";
    private static final String USER = "root";
    private static final String PASSWORD = ""; // Default XAMPP root password is blank

    private static boolean initialized = false;

    private static final String[] TABLES = {
            "CREATE TABLE IF NOT EXISTS customers ( "
            + "customer_id INT AUTO_INCREMENT PRIMARY KEY, "
            + "name VARCHAR(100) NOT NULL, "
            + "phone VARCHAR(15) NOT NULL UNIQUE, "
            + "points INT NOT NULL DEFAULT 0, "
            + "membership_tier VARCHAR(10) NOT NULL DEFAULT 'BRONZE', "
            + "is_active TINYINT(1) NOT NULL DEFAULT 1 "
            + ") ",
            "CREATE TABLE IF NOT EXISTS menu_items ( "
            + "item_id INT AUTO_INCREMENT PRIMARY KEY, "
            + "name VARCHAR(100) NOT NULL, "
            + "category VARCHAR(50) NOT NULL, "
            + "price DECIMAL(10,2) NOT NULL, "
            + "is_available TINYINT(1) NOT NULL DEFAULT 1 "
            + ") ",
            "CREATE TABLE IF NOT EXISTS transactions ( "
            + "transaction_id INT AUTO_INCREMENT PRIMARY KEY, "
            + "customer_id INT NULL, "
            + "subtotal DECIMAL(10,2) NOT NULL, "
            + "tax_amount DECIMAL(10,2) NOT NULL, "
            + "discount_amount DECIMAL(10,2) NOT NULL DEFAULT 0, "
            + "total_amount DECIMAL(10,2) NOT NULL, "
            + "points_earned INT NOT NULL DEFAULT 0, "
            + "points_redeemed INT NOT NULL DEFAULT 0, "
            + "payment_method VARCHAR(20) NOT NULL DEFAULT 'CASH', "
            + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
            + "FOREIGN KEY (customer_id) REFERENCES customers(customer_id) "
            + ") ",
            "CREATE TABLE IF NOT EXISTS transaction_items ( "
            + "id INT AUTO_INCREMENT PRIMARY KEY, "
            + "transaction_id INT NOT NULL, "
            + "item_id INT NOT NULL, "
            + "quantity INT NOT NULL, "
            + "unit_price DECIMAL(10,2) NOT NULL, "
            + "FOREIGN KEY (transaction_id) REFERENCES transactions(transaction_id), "
            + "FOREIGN KEY (item_id) REFERENCES menu_items(item_id) "
            + ") "
    };

    public static Connection getConnection() throws SQLException {
        initializeDatabase();
        return DriverManager.getConnection(SERVER_URL + DB_NAME, USER, PASSWORD);
    }

    /** Creates the database and any missing tables, once per program run. */
    private static synchronized void initializeDatabase() throws SQLException {
        if (initialized) {
            return;
        }
        try (Connection conn = DriverManager.getConnection(SERVER_URL, USER, PASSWORD);
             Statement st = conn.createStatement()) {
            st.executeUpdate("CREATE DATABASE IF NOT EXISTS " + DB_NAME);
            st.executeUpdate("USE " + DB_NAME);
            for (String table : TABLES) {
                st.executeUpdate(table);
            }
        }
        initialized = true;
    }

    public static void main(String[] args) {
        try (Connection conn = getConnection()) {
            System.out.println("Connected to " + DB_NAME + " successfully!");
        } catch (SQLException e) {
            System.err.println("Database connection failed: " + e.getMessage());
        }
    }
}