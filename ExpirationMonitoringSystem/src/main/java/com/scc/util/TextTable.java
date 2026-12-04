package com.scc.util;

import java.util.List;

/** Builds simple bordered text tables (used on screen and in saved reports). */
public final class TextTable {

    private TextTable() {
    }

    public static String render(String[] headers, int[] widths, List<String[]> rows) {
        StringBuilder border = new StringBuilder("+");
        for (int w : widths) {
            border.append("-".repeat(w + 2)).append("+");
        }

        StringBuilder sb = new StringBuilder();
        sb.append(border).append("\n");
        sb.append(line(headers, widths)).append("\n");
        sb.append(border).append("\n");
        for (String[] row : rows) {
            sb.append(line(row, widths)).append("\n");
        }
        sb.append(border).append("\n");
        return sb.toString();
    }

    private static String line(String[] cells, int[] widths) {
        StringBuilder sb = new StringBuilder("|");
        for (int i = 0; i < widths.length; i++) {
            String cell = i < cells.length ? cells[i] : "";
            sb.append(" ").append(String.format("%-" + widths[i] + "s", cut(cell, widths[i]))).append(" |");
        }
        return sb.toString();
    }

    public static String cut(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
