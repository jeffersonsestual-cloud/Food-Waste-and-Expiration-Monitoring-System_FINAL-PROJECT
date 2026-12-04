package com.scc.ui;

import com.scc.dao.UserDao;
import com.scc.model.User;

import java.util.Scanner;

public class ManagerMenu {

    private final Scanner sc;
    private final UserDao userdao;
    private final Screens screens;

    public ManagerMenu(UserDao userdao, Scanner sc) {
        this.sc = sc;
        this.userdao = userdao;
        this.screens = new Screens(sc, false);
    }

    // ================= MAIN MANAGER MENU =================

    public void display(User manager) {
        boolean running = true;

        while (running) {
            System.out.println("\n===== MANAGER MENU =====");
            System.out.println("1. View Food Products");
            System.out.println("2. View Food Waste Records");
            System.out.println("3. Expiration Monitoring");
            System.out.println("4. Generate Reports");
            System.out.println("5. Logout");
            System.out.print("Enter choice: ");

            String choice = sc.nextLine().trim();

            switch (choice) {
                case "1" -> screens.food.browseMenu(manager.user_id());
                case "2" -> screens.waste.managerMenu(manager);
                case "3" -> screens.monitoring.menu(manager);
                case "4" -> screens.reports.menu(manager);
                case "5" -> {
                    System.out.println(" -> You have been logged out. Goodbye, " + manager.name() + "!");
                    running = false;
                }
                default -> System.out.println(" -> [ERROR] Invalid choice! 1 to 5 only.");
            }
        }
    }
}
