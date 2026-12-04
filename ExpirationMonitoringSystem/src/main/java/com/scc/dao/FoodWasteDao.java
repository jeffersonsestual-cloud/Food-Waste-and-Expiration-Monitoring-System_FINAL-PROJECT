package com.scc.dao;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class FoodWasteDao {

    public static final String[] REASONS = {"EXPIRED", "SPOILED", "DAMAGED", "OVERPRODUCTION", "OTHER"};

    private final ActivityLogDao activityLogDao = new ActivityLogDao();

    /**
     * Records waste AND takes it out of stock in one transaction.
     * When the stock reaches 0 the item becomes DISPOSED.
     */
    public boolean recordWaste(int userId, int itemId, int quantity, String reason) {
        String selectSql = "SELECT name, quantity, status FROM food_items WHERE item_id = ?";
        String insertSql = "INSERT INTO food_waste(item_id, item_name, quantity, reason, waste_date, recorded_by, recorded_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, datetime('now', 'localtime'))";
        String updateSql = "UPDATE food_items SET quantity = ?, status = ? WHERE item_id = ?";

        String name;
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int stock;
                String status;
                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setInt(1, itemId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            System.out.println(" -> Item ID not found.");
                            conn.rollback();
                            return false;
                        }
                        name = rs.getString("name");
                        stock = rs.getInt("quantity");
                        status = rs.getString("status");
                    }
                }

                if (quantity <= 0 || quantity > stock) {
                    System.out.println(" -> Invalid quantity. Only " + stock + " in stock.");
                    conn.rollback();
                    return false;
                }

                try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                    ps.setInt(1, itemId);
                    ps.setString(2, name);
                    ps.setInt(3, quantity);
                    ps.setString(4, reason);
                    ps.setString(5, LocalDate.now().toString());
                    ps.setInt(6, userId);
                    ps.executeUpdate();
                }

                int remaining = stock - quantity;
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setInt(1, remaining);
                    ps.setString(2, remaining == 0 ? "DISPOSED" : status);
                    ps.setInt(3, itemId);
                    ps.executeUpdate();
                }

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("Error recording waste: " + e.getMessage());
            return false;
        }

        // log AFTER the transaction is closed (SQLite allows only one writer at a time)
        activityLogDao.logAction(userId, "WASTE_RECORDED",
                "Recorded waste: " + quantity + " " + name + " (Item #" + itemId + ", " + reason + ")");
        return true;
    }

    /** Deletes a waste record and puts the quantity back into stock. */
    public boolean deleteRecord(int adminId, int wasteId) {
        String selectSql = "SELECT item_id, item_name, quantity FROM food_waste WHERE waste_id = ?";
        String restoreSql = "UPDATE food_items SET quantity = quantity + ?, "
                + "status = CASE WHEN status = 'DISPOSED' THEN 'FRESH' ELSE status END WHERE item_id = ?";
        String deleteSql = "DELETE FROM food_waste WHERE waste_id = ?";

        String name;
        int quantity;
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int itemId;
                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setInt(1, wasteId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            System.out.println(" -> Waste record not found.");
                            conn.rollback();
                            return false;
                        }
                        itemId = rs.getInt("item_id");
                        name = rs.getString("item_name");
                        quantity = rs.getInt("quantity");
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(restoreSql)) {
                    ps.setInt(1, quantity);
                    ps.setInt(2, itemId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(deleteSql)) {
                    ps.setInt(1, wasteId);
                    ps.executeUpdate();
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("Error deleting waste record: " + e.getMessage());
            return false;
        }

        activityLogDao.logAction(adminId, "WASTE_DELETED",
                "Deleted waste record #" + wasteId + " (" + quantity + " " + name + "), stock restored");
        return true;
    }

    // Rows: {waste_id, item_name, quantity, reason, waste_date, recorded_by name}
    // userId / from / to may be null (= no filter). Dates are YYYY-MM-DD.
    public List<String[]> getRows(Integer userId, String from, String to) {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT w.waste_id, w.item_name, w.quantity, w.reason, w.waste_date, "
                + "COALESCE(u.name, '(deleted user)') "
                + "FROM food_waste w LEFT JOIN users u ON u.user_id = w.recorded_by"
                + where(userId, from, to, params)
                + " ORDER BY w.waste_date DESC, w.waste_id DESC";
        return queryRows(sql, 6, params);
    }

    // Rows: {reason, number of records, total quantity}
    public List<String[]> summaryByReason(String from, String to) {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT w.reason, COUNT(*), SUM(w.quantity) FROM food_waste w"
                + where(null, from, to, params)
                + " GROUP BY w.reason ORDER BY SUM(w.quantity) DESC";
        return queryRows(sql, 3, params);
    }

    // Rows: {item_name, total quantity, number of records}
    public List<String[]> topItems(String from, String to, int limit) {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT w.item_name, SUM(w.quantity), COUNT(*) FROM food_waste w"
                + where(null, from, to, params)
                + " GROUP BY w.item_name ORDER BY SUM(w.quantity) DESC, w.item_name LIMIT ?";
        params.add(limit);
        return queryRows(sql, 3, params);
    }

    /** {number of records, total quantity wasted} */
    public int[] getTotals(String from, String to) {
        List<Object> params = new ArrayList<>();
        String sql = "SELECT COUNT(*), COALESCE(SUM(w.quantity), 0) FROM food_waste w"
                + where(null, from, to, params);
        List<String[]> rows = queryRows(sql, 2, params);
        if (rows.isEmpty()) return new int[]{0, 0};
        return new int[]{Integer.parseInt(rows.get(0)[0]), Integer.parseInt(rows.get(0)[1])};
    }

    private String where(Integer userId, String from, String to, List<Object> params) {
        StringBuilder sb = new StringBuilder(" WHERE 1=1");
        if (userId != null) {
            sb.append(" AND w.recorded_by = ?");
            params.add(userId);
        }
        if (from != null) {
            sb.append(" AND w.waste_date >= ?");
            params.add(from);
        }
        if (to != null) {
            sb.append(" AND w.waste_date <= ?");
            params.add(to);
        }
        return sb.toString();
    }

    private List<String[]> queryRows(String sql, int cols, List<Object> params) {
        List<String[]> rows = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String[] row = new String[cols];
                    for (int c = 0; c < cols; c++) {
                        row[c] = rs.getString(c + 1);
                    }
                    rows.add(row);
                }
            }
        } catch (SQLException e) {
            System.err.println("Error loading waste records: " + e.getMessage());
        }
        return rows;
    }
}
