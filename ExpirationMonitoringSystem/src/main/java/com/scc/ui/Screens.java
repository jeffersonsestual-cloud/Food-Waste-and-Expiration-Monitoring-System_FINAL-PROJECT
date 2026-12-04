package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.FoodItemDao;
import com.scc.dao.FoodWasteDao;
import com.scc.service.ReportService;

import java.util.Scanner;

/** Builds the shared screens once, so Admin, Manager and Kitchen Staff menus can reuse them. */
public class Screens {

    public final FoodScreens food;
    public final MonitoringScreens monitoring;
    public final WasteScreens waste;
    public final ReportScreens reports;

    public Screens(Scanner sc, boolean admin) {
        ConsoleHelper console = new ConsoleHelper(sc);
        FoodItemDao foodDao = new FoodItemDao();
        FoodWasteDao wasteDao = new FoodWasteDao();
        ActivityLogDao logDao = new ActivityLogDao();
        ReportService reportService = new ReportService(foodDao, wasteDao, logDao);

        this.food = new FoodScreens(console, foodDao);
        this.monitoring = new MonitoringScreens(console, foodDao, food);
        this.waste = new WasteScreens(console, wasteDao, foodDao, food, reportService);
        this.reports = new ReportScreens(console, reportService, foodDao, logDao, admin);
    }
}
