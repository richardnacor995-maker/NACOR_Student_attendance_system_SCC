package ui;

import dao.ActivityLogDao;
import dao.UserDao;
import model.User;
import java.util.Scanner;

public class Authentication {
    private final UserDao userDao = new UserDao();
    private final ActivityLogDao logDao = new ActivityLogDao();
    private final Scanner scanner;

    public Authentication(Scanner scanner) {
        this.scanner = scanner;
    }

    public void start() {
        while (true) {
            System.out.println("\n=== STUDENT ATTENDANCE SYSTEM OF SCC ===");
            System.out.println("1. Login");
            System.out.println("2. Register Account");
            System.out.println("3. Exit");
            System.out.print("Select an option: ");

            int choice = InputHelper.readChoice(scanner);

            switch (choice) {
                case 1 -> login();
                case 2 -> handleRegistration();
                case 3 -> {
                    System.out.println("Exiting system. Goodbye!");
                    System.exit(0);
                }
                default -> System.out.println("Invalid option. Please try again.");
            }
        }
    }

    private void login() {
        System.out.print("Enter username: ");
        String username = scanner.nextLine();
        System.out.print("Enter password: ");
        String password = scanner.nextLine();

        User user = userDao.login(username, password);

        if (user == null) {
            System.out.println("Login failed: Invalid username or password.");
            return;
        }

        if ("PENDING".equalsIgnoreCase(user.getStatus())) {
            System.out.println("Login failed: Your account is pending administrator approval.");
            return;
        }
        if (!"APPROVED".equalsIgnoreCase(user.getStatus())) {
            System.out.println("Login failed: Your account is disabled.");
            return;
        }

        // Audit log: successful login
        logDao.logAction(user.getId(), "USER_LOGIN",
                "User [" + user.getUsername() + "] (ID: " + user.getId() + ") logged in.");

        System.out.println("Login successful! Welcome, " + user.getUsername() + " (" + user.getRole() + ")");
        routeUserByRole(user);

        logout(user);
    }

    // Audit log: runs when the user leaves their menu
    private void logout(User user) {
        logDao.logAction(user.getId(), "USER_LOGOUT",
                "User [" + user.getUsername() + "] (ID: " + user.getId() + ") logged out.");
        System.out.println("You have been logged out.");
    }

    private void handleRegistration() {
        System.out.print("Enter new username: ");
        String username = scanner.nextLine();
        System.out.print("Enter password: ");
        String password = scanner.nextLine();

        System.out.println("Select Role:");
        System.out.println("1. ADMIN");
        System.out.println("2. INSTRUCTOR");
        System.out.println("3. STUDENT");
        System.out.print("Choose role option: ");
        int roleChoice = InputHelper.readChoice(scanner);

        String role = switch (roleChoice) {
            case 1 -> "ADMIN";
            case 2 -> "INSTRUCTOR";
            default -> "STUDENT";
        };

        String error = userDao.register(username, password, role);
        if (error == null) {
            if ("APPROVED".equals(userDao.getStatus(username))) {
                System.out.println("Registration successful! You are the first ADMIN, so your account is approved. You can log in now.");
            } else {
                System.out.println("Registration successful! Your account status is PENDING administrator approval.");
            }
        } else {
            System.out.println("Registration failed: " + error);
        }
    }

    private void routeUserByRole(User user) {
        switch (user.getRole().toUpperCase()) {
            case "ADMIN" -> new AdminMenu(scanner, user).displayMainMenu();
            case "INSTRUCTOR" -> new InstructorMenu(scanner, user).displayMenu();
            case "STUDENT" -> new StudentMenu(scanner, user).displayMenu();
            default -> System.out.println("Unrecognized role permissions.");
        }
    }
}
