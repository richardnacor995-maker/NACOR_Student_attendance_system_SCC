package ui;

import dao.ActivityLogDao;
import dao.UserDao;
import model.ActivityLog;
import model.User;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class AdminMenu {

    private final ActivityLogDao logDao = new ActivityLogDao();
    private final UserDao userDao = new UserDao();
    private final Scanner scanner;
    private final User admin;

    public AdminMenu(Scanner scanner, User admin) {
        this.scanner = scanner;
        this.admin = admin;
    }

    // ---------- Main admin menu ----------
    public void displayMainMenu() {
        while (true) {
            System.out.println("\n=== ADMIN MENU (" + admin.getUsername() + ") ===");
            System.out.println("1. Approve Pending Accounts");
            System.out.println("2. Edit User Role/Status");
            System.out.println("3. View System Audit Logs");
            System.out.println("4. Logout");
            System.out.print("Select an option: ");

            switch (InputHelper.readChoice(scanner)) {
                case 1 -> approvePendingAccounts();
                case 2 -> editUser();
                case 3 -> displayAuditLogMenu();
                case 4 -> { return; }
                default -> System.out.println("Invalid selection. Try again.");
            }
        }
    }

    // ---------- Deliverable 5: account approval ----------
    private void approvePendingAccounts() {
        List<User> pending = userDao.getUsersByStatus("PENDING");
        if (pending.isEmpty()) {
            System.out.println("No accounts are waiting for approval.");
            return;
        }
        printUsers(pending);
        int id = InputHelper.readInt(scanner, "Enter User ID to approve (0 to cancel): ");
        if (id == 0) return;

        String error = userDao.approveUser(admin.getId(), id);
        System.out.println(error == null ? "User ID " + id + " approved." : "Error: " + error);
    }

    // ---------- Deliverable 7: role/status update ----------
    private void editUser() {
        printUsers(userDao.getAllUsers());
        int id = InputHelper.readInt(scanner, "Enter User ID to edit (0 to cancel): ");
        if (id == 0) return;
        if (id == admin.getId()) {
            System.out.println("Error: You cannot edit your own account.");
            return;
        }
        if (userDao.findById(id) == null) {
            System.out.println("Error: User ID " + id + " does not exist.");
            return;
        }

        System.out.println("New role: 1. ADMIN  2. INSTRUCTOR  3. STUDENT");
        String role = switch (InputHelper.readInt(scanner, "Choose role: ")) {
            case 1 -> "ADMIN";
            case 2 -> "INSTRUCTOR";
            case 3 -> "STUDENT";
            default -> null;
        };
        if (role == null) {
            System.out.println("Error: Invalid role choice.");
            return;
        }

        System.out.println("New status: 1. PENDING  2. APPROVED  3. DISABLED");
        String status = switch (InputHelper.readInt(scanner, "Choose status: ")) {
            case 1 -> "PENDING";
            case 2 -> "APPROVED";
            case 3 -> "DISABLED";
            default -> null;
        };
        if (status == null) {
            System.out.println("Error: Invalid status choice.");
            return;
        }

        String error = userDao.updateUserRoleAndStatus(admin.getId(), id, role, status);
        System.out.println(error == null ? "User ID " + id + " updated." : "Error: " + error);
    }

    private void printUsers(List<User> users) {
        System.out.println("-".repeat(52));
        System.out.printf("%-5s | %-20s | %-10s | %-8s%n", "ID", "Username", "Role", "Status");
        System.out.println("-".repeat(52));
        for (User u : users) {
            System.out.printf("%-5d | %-20s | %-10s | %-8s%n", u.getId(), u.getUsername(), u.getRole(), u.getStatus());
        }
        System.out.println("-".repeat(52));
    }

    // ---------- Deliverable 8: audit logs ----------
    public void displayAuditLogMenu() {
        while (true) {
            System.out.println("\n=== SYSTEM AUDIT LOGS ===");
            System.out.println("1. View All System Logs");
            System.out.println("2. Filter Logs by User ID");
            System.out.println("3. Clear Historical Logs");
            System.out.println("4. Back to Admin Menu");
            System.out.print("Select an option: ");

            switch (InputHelper.readChoice(scanner)) {
                case 1 -> printLogs(logDao.getAllLogs());
                case 2 -> {
                    // Re-prompts on letters instead of silently showing no results
                    int userId = InputHelper.readInt(scanner, "Enter User ID to filter (0 to cancel): ");
                    if (userId != 0) printLogs(logDao.getLogsByUserId(userId));
                }
                case 3 -> {
                    System.out.print("Are you sure you want to clear all historical logs? (y/n): ");
                    if (scanner.nextLine().trim().equalsIgnoreCase("y")) {
                        logDao.clearAllLogs();
                        // Leave one entry so the clearing itself is traceable
                        logDao.logAction(admin.getId(), "LOGS_CLEARED",
                                "Admin [" + admin.getId() + "] cleared all historical logs.");
                        System.out.println("Audit logs cleared successfully.");
                    }
                }
                case 4 -> { return; }
                default -> System.out.println("Invalid selection. Try again.");
            }
        }
    }

    private static final String ROW_FORMAT = "%-5s | %-8s | %-18s | %-35s | %-20s%n";
    private static final int DESC_WIDTH = 35;

    private void printLogs(List<ActivityLog> logs) {
        if (logs.isEmpty()) {
            System.out.println("No activity logs found.");
            return;
        }

        String line = "-".repeat(5 + 3 + 8 + 3 + 18 + 3 + 35 + 3 + 20);
        System.out.println(line);
        System.out.printf(ROW_FORMAT, "ID", "User ID", "Action Type", "Description", "Timestamp");
        System.out.println(line);

        for (ActivityLog log : logs) {
            // Long descriptions wrap onto extra lines so the columns stay aligned
            List<String> parts = wrap(log.description(), DESC_WIDTH);
            System.out.printf(ROW_FORMAT, String.valueOf(log.id()), String.valueOf(log.userId()),
                    log.actionType(), parts.get(0), shortTime(log.timestamp()));
            for (int i = 1; i < parts.size(); i++) {
                System.out.printf(ROW_FORMAT, "", "", "", parts.get(i), "");
            }
        }
        System.out.println(line);
    }

    private String shortTime(String ts) {
        if (ts == null) return "";
        return ts.length() > 19 ? ts.substring(0, 19) : ts;
    }

    private List<String> wrap(String text, int width) {
        List<String> lines = new ArrayList<>();
        String rest = text == null ? "" : text.trim();
        while (rest.length() > width) {
            int cut = rest.lastIndexOf(' ', width);
            if (cut <= 0) cut = width;
            lines.add(rest.substring(0, cut).trim());
            rest = rest.substring(cut).trim();
        }
        lines.add(rest);
        return lines;
    }
}
