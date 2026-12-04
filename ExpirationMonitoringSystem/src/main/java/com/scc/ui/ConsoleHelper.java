package com.scc.ui;

import com.scc.util.TextTable;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;

/** Small input/output helpeders shar by the Admin, Manager and Kitchen Staff screens. */
public class ConsoleHelper {

    private final Scanner sc;

    public ConsoleHelper(Scanner sc) {
        this.sc = sc;
    }

    public String readLine(String prompt) {
        System.out.print(prompt);
        return sc.nextLine().trim();
    }

    public int readInt(String prompt) {
        while (true) {
            String input = readLine(prompt);
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println(" -> [ERROR] Please enter a valid number.");
            }
        }
    }

    /** Returns a YYYY-MM-DD date, or null when the user just presses Enter. */
    public String readOptionalDate(String prompt) {
        while (true) {
            String input = readLine(prompt);
            if (input.isEmpty()) {
                return null;
            }
            try {
                return LocalDate.parse(input).toString();
            } catch (DateTimeParseException e) {
                System.out.println(" -> [ERROR] Invalid date. Use YYYY-MM-DD (example: 2026-12-31).");
            }
        }
    }

    public boolean confirm(String prompt) {
        while (true) {
            String input = readLine(prompt + " (y/n): ").toLowerCase();
            if (input.equals("y") || input.equals("yes")) return true;
            if (input.equals("n") || input.equals("no")) return false;
            System.out.println(" -> [ERROR] Please type y or n.");
        }
    }

    public void printTable(String title, String[] headers, int[] widths, List<String[]> rows) {
        System.out.println("\n================ " + title.trim() + " ================");

        if (rows == null || rows.isEmpty()) {
            System.out.println("\n-> No Records.");
            return;
        }

        System.out.println();
        System.out.print(TextTable.render(headers, widths, rows));
        System.out.println(" Total: " + rows.size() + " record(s)");
    }
}
