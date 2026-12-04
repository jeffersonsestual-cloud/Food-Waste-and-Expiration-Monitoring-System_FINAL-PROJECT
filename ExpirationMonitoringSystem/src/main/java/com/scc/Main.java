package com.scc;

import com.scc.dao.DatabaseInitializer;
import com.scc.dao.UserDao;
import com.scc.ui.Authentication;

import java.util.NoSuchElementException;
import java.util.Scanner;


public class Main {

    public static void main(String[] args) {

        DatabaseInitializer.initializer();

        Scanner sc = new Scanner(System.in);
        UserDao userDao = new UserDao();

        Authentication auth = new Authentication(userDao, sc);
        try {
            auth.start();
        } catch (NoSuchElementException e) {
            // input stream closed (Ctrl+D / Ctrl+Z)
            System.out.println("\n -> Input closed. Exiting.");
        }
        sc.close();
        System.out.println(" -> Goodbye!");
    }

}
