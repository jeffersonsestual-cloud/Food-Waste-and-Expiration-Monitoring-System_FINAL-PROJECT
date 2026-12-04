package com.scc.ui;

import com.scc.dao.FoodItemDao;
import com.scc.model.FoodItem;
import com.scc.model.User;

import java.util.List;

/** Expiration monitoring (Admin/Manager menu) and expiration alerts (Kitchen Staff). */
public class MonitoringScreens {

    private final ConsoleHelper console;
    private final FoodItemDao dao;
    private final FoodScreens foods;

    public MonitoringScreens(ConsoleHelper console, FoodItemDao dao, FoodScreens foods) {
        this.console = console;
        this.dao = dao;
        this.foods = foods;
    }

    public void menu(User user) {
        dao.refreshStatuses(user.user_id());

        while (true) {
            System.out.println("\n===============================");
            System.out.println("     EXPIRATION MONITORING");
            System.out.println("===============================");
            System.out.println("[1] Dashboard (summary + alerts)\n[2] Expired Items\n[3] Near-Expiry Items"
                    + "\n[4] Items Expiring Within N Days\n[5] Run Expiration Check Now\n[0] Back");

            String choice = console.readLine("Enter Choice: ");

            switch (choice) {
                case "1" -> dashboard(user);
                case "2" -> {
                    dao.refreshStatuses(user.user_id());
                    foods.print(dao.getItemsByStatus("EXPIRED"), "EXPIRED ITEMS");
                }
                case "3" -> {
                    dao.refreshStatuses(user.user_id());
                    foods.print(dao.getItemsByStatus("NEAR_EXPIRY"),
                            "NEAR-EXPIRY ITEMS (within " + FoodItemDao.NEAR_EXPIRY_DAYS + " days)");
                }
                case "4" -> expiringWithin(user);
                case "5" -> runCheck(user);
                case "0" -> {
                    return;
                }
                default -> System.out.println("Invalid choice! 0 to 5 only.");
            }
        }
    }

    /** Summary + every item that needs attention. Kitchen Staff opens this directly as "Expiration Alerts". */
    public void dashboard(User user) {
        dao.refreshStatuses(user.user_id());

        console.printTable("INVENTORY SUMMARY", new String[]{"Status", "Items", "Total Qty"},
                new int[]{14, 8, 10}, dao.getStatusSummary());

        List<FoodItem> expired = dao.getItemsByStatus("EXPIRED");
        List<FoodItem> near = dao.getItemsByStatus("NEAR_EXPIRY");

        if (expired.isEmpty() && near.isEmpty()) {
            System.out.println("\n -> All clear! No items are expired or near expiry.");
            return;
        }

        if (!expired.isEmpty()) {
            System.out.println("\n [ALERT] " + expired.size()
                    + " item(s) EXPIRED - do not use, record them as food waste.");
            foods.print(expired, "EXPIRED ITEMS");
        }
        if (!near.isEmpty()) {
            System.out.println("\n [WARNING] " + near.size() + " item(s) expiring within "
                    + FoodItemDao.NEAR_EXPIRY_DAYS + " days - use these first.");
            foods.print(near, "NEAR-EXPIRY ITEMS");
        }
    }

    private void expiringWithin(User user) {
        int days = console.readInt("Show items expiring within how many days? (0 to cancel): ");
        if (days == 0) {
            System.out.println(" -> Cancelled.");
            return;
        }
        if (days < 0) {
            System.out.println(" -> [ERROR] Days cannot be negative.");
            return;
        }
        dao.refreshStatuses(user.user_id());
        foods.print(dao.getExpiringWithin(days), "ITEMS EXPIRING WITHIN " + days + " DAY(S)");
    }

    private void runCheck(User user) {
        int changed = dao.refreshStatuses(user.user_id());
        if (changed == 0) {
            System.out.println(" -> Check complete. All statuses are already up to date.");
        } else {
            System.out.println(" -> Check complete. " + changed + " item(s) updated.");
        }
    }
}
