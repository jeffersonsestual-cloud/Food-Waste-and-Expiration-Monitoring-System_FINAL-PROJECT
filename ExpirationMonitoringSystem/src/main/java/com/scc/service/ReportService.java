package com.scc.service;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.FoodItemDao;
import com.scc.dao.FoodWasteDao;
import com.scc.model.FoodItem;
import com.scc.util.TextTable;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Builds the text of every report, so the same text can be shown on screen and saved to a file. */
public class ReportService {

    private static final String[] ITEM_HEADERS = {"ID", "Name", "Qty", "Expiry Date", "Days Left", "Status"};
    private static final int[] ITEM_WIDTHS = {4, 24, 6, 12, 14, 12};

    public static final String[] WASTE_HEADERS = {"ID", "Item", "Qty", "Reason", "Date", "Recorded By"};
    public static final int[] WASTE_WIDTHS = {4, 22, 5, 14, 10, 18};

    private final FoodItemDao foodDao;
    private final FoodWasteDao wasteDao;
    private final ActivityLogDao logDao;

    public ReportService(FoodItemDao foodDao, FoodWasteDao wasteDao, ActivityLogDao logDao) {
        this.foodDao = foodDao;
        this.wasteDao = wasteDao;
        this.logDao = logDao;
    }

    // ---------- 1. INVENTORY STATUS ----------

    public String inventoryReport() {
        StringBuilder sb = new StringBuilder(header("INVENTORY STATUS REPORT"));

        List<String[]> summary = foodDao.getStatusSummary();
        int items = 0;
        int units = 0;
        for (String[] r : summary) {
            items += Integer.parseInt(r[1]);
            units += Integer.parseInt(r[2]);
        }

        sb.append("Total food items : ").append(items).append("\n");
        sb.append("Total units      : ").append(units).append("\n\n");

        sb.append("SUMMARY BY STATUS\n");
        if (summary.isEmpty()) {
            sb.append("No food items recorded yet.\n");
            return sb.toString();
        }
        sb.append(TextTable.render(new String[]{"Status", "Items", "Total Qty"}, new int[]{14, 8, 10}, summary));

        sb.append("\nALL FOOD ITEMS (earliest expiry first)\n");
        sb.append(TextTable.render(ITEM_HEADERS, ITEM_WIDTHS, toRows(foodDao.getAllItems())));
        return sb.toString();
    }

    // ---------- 2. EXPIRATION ----------

    public String expirationReport() {
        StringBuilder sb = new StringBuilder(header("EXPIRATION REPORT"));

        List<FoodItem> expired = foodDao.getItemsByStatus("EXPIRED");
        List<FoodItem> near = foodDao.getItemsByStatus("NEAR_EXPIRY");

        sb.append("Expired items     : ").append(expired.size())
                .append("  (").append(units(expired)).append(" units)\n");
        sb.append("Near-expiry items : ").append(near.size())
                .append("  (").append(units(near)).append(" units, expiring within ")
                .append(FoodItemDao.NEAR_EXPIRY_DAYS).append(" days)\n\n");

        sb.append("EXPIRED ITEMS - remove from use and record as food waste\n");
        if (expired.isEmpty()) {
            sb.append("None.\n");
        } else {
            sb.append(TextTable.render(ITEM_HEADERS, ITEM_WIDTHS, toRows(expired)));
        }

        sb.append("\nNEAR-EXPIRY ITEMS - use first\n");
        if (near.isEmpty()) {
            sb.append("None.\n");
        } else {
            sb.append(TextTable.render(ITEM_HEADERS, ITEM_WIDTHS, toRows(near)));
        }
        return sb.toString();
    }

    // ---------- 3. FOOD WASTE ----------

    public String wasteReport(String from, String to, boolean includeRecords) {
        StringBuilder sb = new StringBuilder(header("FOOD WASTE REPORT"));
        sb.append("Period: ").append(from == null ? "Beginning" : from)
                .append("  to  ").append(to == null ? "Today" : to).append("\n\n");

        int[] totals = wasteDao.getTotals(from, to);
        sb.append("Total waste records : ").append(totals[0]).append("\n");
        sb.append("Total units wasted  : ").append(totals[1]).append("\n\n");

        if (totals[0] == 0) {
            sb.append("No food waste recorded for this period.\n");
            return sb.toString();
        }

        List<String[]> byReason = new ArrayList<>();
        for (String[] r : wasteDao.summaryByReason(from, to)) {
            double pct = Integer.parseInt(r[2]) * 100.0 / totals[1];
            byReason.add(new String[]{r[0], r[1], r[2], String.format(Locale.US, "%.1f%%", pct)});
        }
        sb.append("WASTE BY REASON\n");
        sb.append(TextTable.render(new String[]{"Reason", "Records", "Units", "Share"},
                new int[]{16, 8, 8, 8}, byReason));

        sb.append("\nTOP WASTED ITEMS\n");
        sb.append(TextTable.render(new String[]{"Item", "Units", "Records"},
                new int[]{24, 8, 8}, wasteDao.topItems(from, to, 5)));

        if (includeRecords) {
            sb.append("\nALL WASTE RECORDS\n");
            sb.append(TextTable.render(WASTE_HEADERS, WASTE_WIDTHS, wasteDao.getRows(null, from, to)));
        }
        return sb.toString();
    }

    // ---------- 4. LOGIN / LOGOUT HISTORY (admin) ----------

    public String loginReport() {
        StringBuilder sb = new StringBuilder(header("LOGIN / LOGOUT HISTORY REPORT"));
        List<String[]> rows = logDao.getLoginHistory();
        if (rows.isEmpty()) {
            sb.append("No login activity recorded yet.\n");
            return sb.toString();
        }
        sb.append("Total entries: ").append(rows.size()).append("\n\n");
        sb.append(TextTable.render(new String[]{"Timestamp", "Username", "Role", "Action"},
                new int[]{19, 26, 14, 8}, rows));
        return sb.toString();
    }

    // ---------- helpers ----------

    private String header(String title) {
        String line = "=".repeat(70);
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        return line + "\n  " + title + "\n  Expiration Monitoring System\n  Generated: " + now
                + "\n" + line + "\n\n";
    }

    private int units(List<FoodItem> items) {
        int total = 0;
        for (FoodItem i : items) total += i.quantity();
        return total;
    }

    private List<String[]> toRows(List<FoodItem> items) {
        List<String[]> rows = new ArrayList<>();
        for (FoodItem i : items) rows.add(i.toRow());
        return rows;
    }
}
