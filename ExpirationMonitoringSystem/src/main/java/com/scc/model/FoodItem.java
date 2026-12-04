package com.scc.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record FoodItem(int itemId, String name, int quantity, String expiryDate, String status) {

    /** Days from today until expiry (negative = already past the expiry date). */
    public long daysLeft() {
        return ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(expiryDate));
    }

    public String daysLeftText() {
        if ("DISPOSED".equals(status)) return "-";
        long d = daysLeft();
        if (d == 0) return "Today";
        if (d > 0) return d + " day(s)";
        return (-d) + " day(s) ago";
    }

    /** Row for printing: ID, Name, Qty, Expiry Date, Days Left, Status. */
    public String[] toRow() {
        return new String[]{String.valueOf(itemId), name, String.valueOf(quantity),
                expiryDate, daysLeftText(), status};
    }
}
