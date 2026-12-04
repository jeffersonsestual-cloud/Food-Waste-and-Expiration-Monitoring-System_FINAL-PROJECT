package com.scc.ui;

import com.scc.dao.FoodItemDao;
import com.scc.dao.FoodWasteDao;
import com.scc.model.FoodItem;
import com.scc.model.User;
import com.scc.service.ReportService;

import java.util.List;

/** Food waste screens: recording (Admin/Kitchen Staff), viewing (everyone), deleting (Admin). */
public class WasteScreens {

    private final ConsoleHelper console;
    private final FoodWasteDao wasteDao;
    private final FoodItemDao foodDao;
    private final FoodScreens foods;
    private final ReportService reports;

    public WasteScreens(ConsoleHelper console, FoodWasteDao wasteDao, FoodItemDao foodDao,
                        FoodScreens foods, ReportService reports) {
        this.console = console;
        this.wasteDao = wasteDao;
        this.foodDao = foodDao;
        this.foods = foods;
        this.reports = reports;
    }

    // ================= MENUS =================

    public void adminMenu(User admin) {
        while (true) {
            System.out.println("\n===============================");
            System.out.println("    MANAGE FOOD WASTE RECORDS");
            System.out.println("===============================");
            System.out.println("[1] Record Food Waste\n[2] View All Waste Records\n[3] Filter Records by Date"
                    + "\n[4] Waste Summary\n[5] Delete Waste Record (restores stock)\n[0] Back");

            String choice = console.readLine("Enter Choice: ");

            switch (choice) {
                case "1" -> recordWaste(admin);
                case "2" -> viewAll();
                case "3" -> viewByDate();
                case "4" -> summary();
                case "5" -> deleteRecord(admin);
                case "0" -> {
                    return;
                }
                default -> System.out.println("Invalid choice! 0 to 5 only.");
            }
        }
    }

    public void managerMenu(User manager) {
        while (true) {
            System.out.println("\n===============================");
            System.out.println("      FOOD WASTE RECORDS");
            System.out.println("===============================");
            System.out.println("[1] View All Waste Records\n[2] Filter Records by Date\n[3] Waste Summary\n[0] Back");

            String choice = console.readLine("Enter Choice: ");

            switch (choice) {
                case "1" -> viewAll();
                case "2" -> viewByDate();
                case "3" -> summary();
                case "0" -> {
                    return;
                }
                default -> System.out.println("Invalid choice! 0 to 3 only.");
            }
        }
    }

    public void staffMenu(User staff) {
        while (true) {
            System.out.println("\n===============================");
            System.out.println("          FOOD WASTE");
            System.out.println("===============================");
            System.out.println("[1] Record Food Waste\n[2] View My Waste Records\n[0] Back");

            String choice = console.readLine("Enter Choice: ");

            switch (choice) {
                case "1" -> recordWaste(staff);
                case "2" -> printRows(wasteDao.getRows(staff.user_id(), null, null), "MY WASTE RECORDS");
                case "0" -> {
                    return;
                }
                default -> System.out.println("Invalid choice! 0 to 2 only.");
            }
        }
    }

    // ================= ACTIONS =================

    public void recordWaste(User user) {
        System.out.println("\n=== RECORD FOOD WASTE (0 to cancel) ===");

        foodDao.refreshStatuses(user.user_id());
        List<FoodItem> items = foodDao.getAvailableItems();

        if (items.isEmpty()) {
            System.out.println(" -> No food stock available to record as waste.");
            return;
        }

        foods.print(items, "SELECT ITEM THAT WAS WASTED");

        int itemId = console.readInt("Enter Item ID (0 to cancel): ");
        if (itemId == 0) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        FoodItem target = null;
        for (FoodItem item : items) {
            if (item.itemId() == itemId) {
                target = item;
                break;
            }
        }
        if (target == null) {
            System.out.println(" -> [ERROR] Item ID not found (or no stock left).");
            return;
        }

        int quantity;
        while (true) {
            quantity = console.readInt("Quantity wasted (1-" + target.quantity() + ", 0 to cancel): ");
            if (quantity == 0) {
                System.out.println(" -> Operation Cancelled.");
                return;
            }
            if (quantity < 0 || quantity > target.quantity()) {
                System.out.println(" -> [ERROR] Enter a quantity from 1 to " + target.quantity() + ".");
            } else {
                break;
            }
        }

        String reason = readReason();
        if (reason == null) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if (!console.confirm("Record " + quantity + " " + target.name() + " as waste (" + reason + ")?")) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if (wasteDao.recordWaste(user.user_id(), target.itemId(), quantity, reason)) {
            int left = target.quantity() - quantity;
            System.out.println(" -> Success! " + quantity + " " + target.name() + " recorded as waste. "
                    + (left == 0 ? "Item is now DISPOSED (no stock left)." : left + " left in stock."));
        } else {
            System.out.println(" -> [ERROR] Failed to record waste.");
        }
    }

    public void viewAll() {
        printRows(wasteDao.getRows(null, null, null), "ALL FOOD WASTE RECORDS");
    }

    private void viewByDate() {
        String[] range = readRange();
        if (range == null) return;
        printRows(wasteDao.getRows(null, range[0], range[1]), "WASTE RECORDS BY DATE");
    }

    private void summary() {
        String[] range = readRange();
        if (range == null) return;
        System.out.println();
        System.out.println(reports.wasteReport(range[0], range[1], false));
    }

    private void deleteRecord(User admin) {
        List<String[]> rows = wasteDao.getRows(null, null, null);
        printRows(rows, "SELECT RECORD TO DELETE");

        if (rows.isEmpty()) return;

        int wasteId = console.readInt("Enter Waste ID to delete (0 to cancel): ");
        if (wasteId == 0) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        String[] target = null;
        for (String[] row : rows) {
            if (row[0].equals(String.valueOf(wasteId))) {
                target = row;
                break;
            }
        }
        if (target == null) {
            System.out.println(" -> [ERROR] Waste ID not found.");
            return;
        }

        if (!console.confirm("Delete record #" + wasteId + " (" + target[2] + " " + target[1]
                + ")? The quantity goes back into stock.")) {
            System.out.println(" -> Operation Cancelled.");
            return;
        }

        if (wasteDao.deleteRecord(admin.user_id(), wasteId)) {
            foodDao.refreshStatuses(admin.user_id());
            System.out.println(" -> Success! Record deleted and stock restored.");
        } else {
            System.out.println(" -> [ERROR] Failed to delete record.");
        }
    }

    // ================= HELPERS =================

    private void printRows(List<String[]> rows, String title) {
        console.printTable(title, ReportService.WASTE_HEADERS, ReportService.WASTE_WIDTHS, rows);
    }

    private String readReason() {
        while (true) {
            System.out.println("\n-- Select Reason --");
            for (int i = 0; i < FoodWasteDao.REASONS.length; i++) {
                System.out.println("[" + (i + 1) + "] " + FoodWasteDao.REASONS[i]);
            }
            System.out.println("[0] Cancel");

            String choice = console.readLine("Enter Choice: ");
            if (choice.equals("0")) {
                return null;
            }
            try {
                int n = Integer.parseInt(choice);
                if (n >= 1 && n <= FoodWasteDao.REASONS.length) {
                    return FoodWasteDao.REASONS[n - 1];
                }
            } catch (NumberFormatException ignored) {
                // falls through to the error below
            }
            System.out.println(" -> [ERROR] Invalid choice! 0 to " + FoodWasteDao.REASONS.length + " only.");
        }
    }

    /** Asks for an optional from/to date. Returns {from, to} (each may be null) or null if invalid. */
    private String[] readRange() {
        String from = console.readOptionalDate("From date (YYYY-MM-DD, Enter = no limit): ");
        String to = console.readOptionalDate("To date   (YYYY-MM-DD, Enter = no limit): ");
        if (from != null && to != null && from.compareTo(to) > 0) {
            System.out.println(" -> [ERROR] 'From' date cannot be after 'To' date.");
            return null;
        }
        return new String[]{from, to};
    }
}
