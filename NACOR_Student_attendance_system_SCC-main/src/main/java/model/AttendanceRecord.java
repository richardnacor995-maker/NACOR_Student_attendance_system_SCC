package model;

public record AttendanceRecord(
        int id,
        int studentId,
        String studentName,
        String classDate,
        String status
) {}
