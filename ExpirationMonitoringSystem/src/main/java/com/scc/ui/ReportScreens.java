package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.FoodItemDao;
import com.scc.model.User;
import com.scc.service.ReportService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Generate Reports menu (Admin and Manager). Every report can be saved as a .txt file. */
public class ReportScreens {

    private final ConsoleHelper console;
    private final ReportService reports;
    private final FoodItemDao foodDao;
    private final ActivityLogDao logDao;
    private final boolean admin;

    public ReportScreens(ConsoleHelper console, ReportService reports, FoodItemDao foodDao,
                         ActivityLogDao logDao, boolean admin) {
        this.console = console;
        this.reports = reports;
        this.foodDao = foodDao;
        this.logDao = logDao;
        this.admin = admin;
    }

    public void menu(User user) {
        while (true) {
            System.out.println("\n===============================");
            System.out.println("       GENERATE REPORTS");
            System.out.println("===============================");
            System.out.println("[1] Inventory Status Report\n[2] Expiration Report\n[3] Food Waste Report"
                    + (admin ? "\n[4] Login/Logout History Report" : "") + "\n[0] Back");

            String choice = console.readLine("Enter Choice: ");

            switch (choice) {
                case "1" -> {
                    foodDao.refreshStatuses(user.user_id());
                    show(user, "inventory_report", reports.inventoryReport());
                }
                case "2" -> {
                    foodDao.refreshStatuses(user.user_id());
                    show(user, "expiration_report", reports.expirationReport());
                }
                case "3" -> wasteReport(user);
                case "4" -> {
                    if (admin) {
                        show(user, "login_history_report", reports.loginReport());
                    } else {
                        System.out.println("Invalid choice! 0 to 3 only.");
                    }
                }
                case "0" -> {
                    return;
                }
                default -> System.out.println("Invalid choice! 0 to " + (admin ? "4" : "3") + " only.");
            }
        }
    }

    private void wasteReport(User user) {
        String from = console.readOptionalDate("From date (YYYY-MM-DD, Enter = no limit): ");
        String to = console.readOptionalDate("To date   (YYYY-MM-DD, Enter = no limit): ");
        if (from != null && to != null && from.compareTo(to) > 0) {
            System.out.println(" -> [ERROR] 'From' date cannot be after 'To' date.");
            return;
        }
        show(user, "food_waste_report", reports.wasteReport(from, to, true));
    }

    private void show(User user, String fileBase, String text) {
        System.out.println();
        System.out.println(text);

        logDao.logAction(user.user_id(), "REPORT_GENERATED", "Generated " + fileBase.replace('_', ' '));

        if (console.confirm("Save this report to a text file?")) {
            save(fileBase, text);
        }
    }

    private void save(String fileBase, String text) {
        try {
            Path dir = Paths.get("reports");
            Files.createDirectories(dir);
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path file = dir.resolve(fileBase + "_" + stamp + ".txt");
            Files.writeString(file, text);
            System.out.println(" -> Report saved: " + file.toAbsolutePath());
        } catch (IOException e) {
            System.out.println(" -> [ERROR] Could not save report: " + e.getMessage());
        }
    }
}
