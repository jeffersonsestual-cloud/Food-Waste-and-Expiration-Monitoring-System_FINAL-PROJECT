package com.scc.dao;

import com.scc.model.FoodItem;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class FoodItemDao {

    /** An item expiring within this many days (including today) is NEAR_EXPIRY. */
    public static final int NEAR_EXPIRY_DAYS = 3;

    private static final String COLS = "item_id, name, quantity, expiry_date, status";

    private final ActivityLogDao activityLogDao = new ActivityLogDao();

    /** Status an item should have, judging only by its expiry date. */
    public static String statusFor(String expiryDate) {
        LocalDate expiry = LocalDate.parse(expiryDate);
        LocalDate today = LocalDate.now();
        if (expiry.isBefore(today)) return "EXPIRED";
        if (!expiry.isAfter(today.plusDays(NEAR_EXPIRY_DAYS))) return "NEAR_EXPIRY";
        return "FRESH";
    }

    // #3 Core Business Process: stock intake
    public boolean addItem(int userId, String name, int quantity, String expiryDate) {
        String sql = "INSERT INTO food_items(name, quantity, expiry_date, status, added_by) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, name);
            ps.setInt(2, quantity);
            ps.setString(3, expiryDate);
            ps.setString(4, statusFor(expiryDate));
            ps.setInt(5, userId);

            boolean ok = ps.executeUpdate() > 0;
            if (ok) {
                activityLogDao.logAction(userId, "ITEM_ADDED",
                        "Added " + quantity + " " + name + " (Expiry: " + expiryDate + ")");
            }
            return ok;
        } catch (SQLException e) {
            System.err.println("Error adding item: " + e.getMessage());
            return false;
        }
    }

    // #4 Lifecycle / State Change: status update
    public boolean updateStatus(int userId, int itemId, String newStatus) {
        String selectSql = "SELECT name, status FROM food_items WHERE item_id = ?";
        String updateSql = "UPDATE food_items SET status = ? WHERE item_id = ?";

        try (Connection conn = DatabaseConnection.getConnection()) {

            String name;
            String oldStatus;
            try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                ps.setInt(1, itemId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        System.out.println(" -> Item ID not found.");
                        return false;
                    }
                    name = rs.getString("name");
                    oldStatus = rs.getString("status");
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                ps.setString(1, newStatus.toUpperCase());
                ps.setInt(2, itemId);
                boolean ok = ps.executeUpdate() > 0;
                if (ok) {
                    // action type kept short so it fits the 18-character audit column
                    activityLogDao.logAction(userId, "ITEM_UPDATED",
                            "Updated Item #" + itemId + " " + name
                                    + " status from " + oldStatus + " to " + newStatus.toUpperCase());
                }
                return ok;
            }
        } catch (SQLException e) {
            System.err.println("Error updating status: " + e.getMessage());
            return false;
        }
    }

    /**
     * Expiration check: moves FRESH/NEAR_EXPIRY items to the right status for today's date.
     * DISPOSED items are never touched. Returns how many items changed.
     */
    public int refreshStatuses(int userId) {
        String today = LocalDate.now().toString();
        String limit = LocalDate.now().plusDays(NEAR_EXPIRY_DAYS).toString();

        String expireSql = "UPDATE food_items SET status = 'EXPIRED' "
                + "WHERE expiry_date < ? AND status IN ('FRESH', 'NEAR_EXPIRY')";
        String nearSql = "UPDATE food_items SET status = 'NEAR_EXPIRY' "
                + "WHERE expiry_date >= ? AND expiry_date <= ? AND status = 'FRESH'";

        int changed = 0;
        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(expireSql)) {
                ps.setString(1, today);
                changed += ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(nearSql)) {
                ps.setString(1, today);
                ps.setString(2, limit);
                changed += ps.executeUpdate();
            }
        } catch (SQLException e) {
            System.err.println("Error refreshing statuses: " + e.getMessage());
            return 0;
        }

        if (changed > 0) {
            activityLogDao.logAction(userId, "STATUS_REFRESH",
                    changed + " item(s) auto-updated by the expiration check.");
        }
        return changed;
    }

    public FoodItem findById(int itemId) {
        List<FoodItem> list = query("SELECT " + COLS + " FROM food_items WHERE item_id = ?", itemId);
        return list.isEmpty() ? null : list.get(0);
    }

    public List<FoodItem> getAllItems() {
        return query("SELECT " + COLS + " FROM food_items ORDER BY expiry_date");
    }

    /** Items that still have stock and can be used / wasted. */
    public List<FoodItem> getAvailableItems() {
        return query("SELECT " + COLS + " FROM food_items "
                + "WHERE quantity > 0 AND status <> 'DISPOSED' ORDER BY expiry_date");
    }

    public List<FoodItem> getItemsByStatus(String status) {
        return query("SELECT " + COLS + " FROM food_items WHERE status = ? ORDER BY expiry_date", status);
    }

    public List<FoodItem> searchByName(String keyword) {
        return query("SELECT " + COLS + " FROM food_items WHERE LOWER(name) LIKE ? ORDER BY expiry_date",
                "%" + keyword.toLowerCase() + "%");
    }

    /** Not-disposed items whose expiry date is between today and today + days. */
    public List<FoodItem> getExpiringWithin(int days) {
        return query("SELECT " + COLS + " FROM food_items "
                        + "WHERE status <> 'DISPOSED' AND expiry_date >= ? AND expiry_date <= ? "
                        + "ORDER BY expiry_date",
                LocalDate.now().toString(), LocalDate.now().plusDays(days).toString());
    }

    public int countByStatus(String status) {
        String sql = "SELECT COUNT(*) FROM food_items WHERE status = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            System.err.println("Error counting items: " + e.getMessage());
            return 0;
        }
    }

    // Rows: {status, number of items, total quantity}
    public List<String[]> getStatusSummary() {
        String sql = "SELECT status, COUNT(*), COALESCE(SUM(quantity), 0) FROM food_items "
                + "GROUP BY status ORDER BY CASE status WHEN 'FRESH' THEN 1 WHEN 'NEAR_EXPIRY' THEN 2 "
                + "WHEN 'EXPIRED' THEN 3 ELSE 4 END";
        List<String[]> rows = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rows.add(new String[]{rs.getString(1), rs.getString(2), rs.getString(3)});
            }
        } catch (SQLException e) {
            System.err.println("Error loading summary: " + e.getMessage());
        }
        return rows;
    }

    // Same data as getAllItems(), but as plain text rows for printing in a table.
    // Each row: {item_id, name, quantity, expiry_date, status}
    public List<String[]> getItemRows() {
        List<String[]> rows = new ArrayList<>();
        String sql = "SELECT " + COLS + " FROM food_items ORDER BY expiry_date";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rows.add(new String[]{
                        String.valueOf(rs.getInt("item_id")),
                        rs.getString("name"),
                        String.valueOf(rs.getInt("quantity")),
                        rs.getString("expiry_date"),
                        rs.getString("status")});
            }
        } catch (SQLException e) {
            System.err.println("Error loading items: " + e.getMessage());
        }
        return rows;
    }

    private List<FoodItem> query(String sql, Object... params) {
        List<FoodItem> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new FoodItem(
                            rs.getInt("item_id"),
                            rs.getString("name"),
                            rs.getInt("quantity"),
                            rs.getString("expiry_date"),
                            rs.getString("status")));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error loading items: " + e.getMessage());
        }
        return list;
    }
}
