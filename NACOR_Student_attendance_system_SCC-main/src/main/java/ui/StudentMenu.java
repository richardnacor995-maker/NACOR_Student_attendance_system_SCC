package ui;

import dao.AttendanceDao;
import model.User;
import java.util.Scanner;

public class StudentMenu {

    private final AttendanceDao attendanceDao = new AttendanceDao();
    private final Scanner scanner;
    private final User student;

    public StudentMenu(Scanner scanner, User student) {
        this.scanner = scanner;
        this.student = student;
    }

    public void displayMenu() {
        while (true) {
            System.out.println("\n=== STUDENT MENU (" + student.getUsername() + ") ===");
            System.out.println("1. View My Attendance");
            System.out.println("2. Logout");
            System.out.print("Select an option: ");

            switch (InputHelper.readChoice(scanner)) {
                case 1 -> InstructorMenu.printRecords(attendanceDao.getRecordsByStudentId(student.getId()));
                case 2 -> { return; }
                default -> System.out.println("Invalid selection. Try again.");
            }
        }
    }
}
