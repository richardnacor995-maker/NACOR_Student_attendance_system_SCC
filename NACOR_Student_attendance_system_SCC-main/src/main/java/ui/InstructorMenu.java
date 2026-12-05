package ui;

import dao.AttendanceDao;
import dao.UserDao;
import model.AttendanceRecord;
import model.User;
import java.util.List;
import java.util.Scanner;

public class InstructorMenu {

    private final AttendanceDao attendanceDao = new AttendanceDao();
    private final UserDao userDao = new UserDao();
    private final Scanner scanner;
    private final User instructor;

    public InstructorMenu(Scanner scanner, User instructor) {
        this.scanner = scanner;
        this.instructor = instructor;
    }

    public void displayMenu() {
        while (true) {
            System.out.println("\n=== INSTRUCTOR MENU (" + instructor.getUsername() + ") ===");
            System.out.println("1. Record Attendance");
            System.out.println("2. Update Attendance Status");
            System.out.println("3. View Attendance Records");
            System.out.println("4. Logout");
            System.out.print("Select an option: ");

            switch (InputHelper.readChoice(scanner)) {
                case 1 -> recordAttendance();
                case 2 -> updateAttendance();
                case 3 -> printRecords(attendanceDao.getAllRecords());
                case 4 -> { return; }
                default -> System.out.println("Invalid selection. Try again.");
            }
        }
    }

    private void recordAttendance() {
        List<User> students = userDao.getUsersByRoleAndStatus("STUDENT", "APPROVED");
        if (students.isEmpty()) {
            System.out.println("No approved students yet.");
            return;
        }
        System.out.println("Approved students:");
        for (User s : students) System.out.println("  " + s.getId() + " - " + s.getUsername());

        int studentId = InputHelper.readInt(scanner, "Enter Student ID (0 to cancel): ");
        if (studentId == 0) return;
        String status = chooseStatus();
        if (status == null) return;

        String error = attendanceDao.recordAttendance(instructor.getId(), studentId, status);
        System.out.println(error == null ? "Attendance recorded." : "Error: " + error);
    }

    private void updateAttendance() {
        List<AttendanceRecord> records = attendanceDao.getAllRecords();
        if (records.isEmpty()) {
            System.out.println("No attendance records yet.");
            return;
        }
        printRecords(records);
        int recordId = InputHelper.readInt(scanner, "Enter Record ID to update (0 to cancel): ");
        if (recordId == 0) return;
        String status = chooseStatus();
        if (status == null) return;

        String error = attendanceDao.updateAttendanceStatus(instructor.getId(), recordId, status);
        System.out.println(error == null ? "Attendance status updated." : "Error: " + error);
    }

    private String chooseStatus() {
        System.out.println("Status: 1. PRESENT  2. LATE  3. ABSENT  4. EXCUSED");
        String status = switch (InputHelper.readInt(scanner, "Choose status: ")) {
            case 1 -> "PRESENT";
            case 2 -> "LATE";
            case 3 -> "ABSENT";
            case 4 -> "EXCUSED";
            default -> null;
        };
        if (status == null) System.out.println("Error: Invalid status choice.");
        return status;
    }

    static void printRecords(List<AttendanceRecord> records) {
        if (records.isEmpty()) {
            System.out.println("No attendance records found.");
            return;
        }
        System.out.println("-".repeat(70));
        System.out.printf("%-5s | %-10s | %-20s | %-10s | %-8s%n", "ID", "Student ID", "Student", "Date", "Status");
        System.out.println("-".repeat(70));
        for (AttendanceRecord r : records) {
            System.out.printf("%-5d | %-10d | %-20s | %-10s | %-8s%n",
                    r.id(), r.studentId(), r.studentName(), r.classDate(), r.status());
        }
        System.out.println("-".repeat(70));
    }
}
