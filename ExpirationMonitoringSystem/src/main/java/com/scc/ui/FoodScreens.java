package com.scc.ui;

import com.scc.dao.FoodItemDao;
import com.scc.model.FoodItem;

import java.util.ArrayList;
import java.util.List;

/** Read-only food product screens (used by every role). */
public class FoodScreens {

    private static final String[] HEADERS = {"ID", "Name", "Qty", "Expiry Date", "Days Left", "Status"};
    private static final int[] WIDTHS = {4, 24, 6, 12, 14, 12};

    private final ConsoleHelper console;
    private final FoodItemDao dao;

    public FoodScreens(ConsoleHelper console, FoodItemDao dao) {
        this.console = console;
        this.dao = dao;
    }

    public void print(List<FoodItem> items, String title) {
        List<String[]> rows = new ArrayList<>();
        for (FoodItem item : items) {
            rows.add(item.toRow());
        }
        console.printTable(title, HEADERS, WIDTHS, rows);
    }

    public void viewAll() {
        print(dao.getAllItems(), "ALL FOOD ITEMS");
    }

    public void search() {
        String keyword = console.readLine("Enter item name to search (0 to cancel): ");
        if (keyword.isEmpty() || keyword.equals("0")) {
            System.out.println(" -> Cancelled.");
            return;
        }
        print(dao.searchByName(keyword), "SEARCH RESULTS: " + keyword);
    }

    /** View/search menu for Manager and Kitchen Staff. */
    public void browseMenu(int userId) {
        while (true) {
            System.out.println("\n===============================");
            System.out.println("         FOOD PRODUCTS");
            System.out.println("===============================");
            System.out.println("[1] View All Food Items\n[2] Search by Name\n[0] Back");

            String choice = console.readLine("Enter Choice: ");

            switch (choice) {
                case "1" -> {
                    dao.refreshStatuses(userId);
                    viewAll();
                }
                case "2" -> search();
                case "0" -> {
                    return;
                }
                default -> System.out.println("Invalid choice! 0 to 2 only.");
            }
        }
    }
}
