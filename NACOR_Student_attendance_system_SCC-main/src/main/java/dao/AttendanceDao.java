package dao;

import model.AttendanceRecord;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class AttendanceDao {
    public static final List<String> VALID_STATUSES = List.of("PRESENT", "LATE", "ABSENT", "EXCUSED");

    private final ActivityLogDao logDao = new ActivityLogDao();

    private static final String SELECT_RECORDS =
            "SELECT a.id, a.student_id, u.username, a.class_date, a.status "
                    + "FROM attendance_records a JOIN users u ON u.id = a.student_id ";

    /** Core business process: records attendance for a student and logs ATTENDANCE_LOGGED. Returns null on success, or an error. */
    public String recordAttendance(int instructorId, int studentId, String status) {
        if (status == null || !VALID_STATUSES.contains(status.toUpperCase())) return "Invalid attendance status.";
        status = status.toUpperCase();

        String studentName = null;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement find = conn.prepareStatement(
                     "SELECT username FROM users WHERE id = ? AND role = 'STUDENT' AND status = 'APPROVED'")) {
            find.setInt(1, studentId);
            try (ResultSet rs = find.executeQuery()) {
                if (rs.next()) studentName = rs.getString(1);
            }
            if (studentName == null) return "No approved student with ID " + studentId + ".";

            try (PreparedStatement ins = conn.prepareStatement(
                    "INSERT INTO attendance_records (student_id, recorded_by, status) VALUES (?, ?, ?)")) {
                ins.setInt(1, studentId);
                ins.setInt(2, instructorId);
                ins.setString(3, status);
                ins.executeUpdate();
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return "Database error: " + e.getMessage();
        }

        logDao.logAction(instructorId, "ATTENDANCE_LOGGED",
                "Recorded attendance for Student " + studentName + " (ID: " + studentId + ") - Status: " + status);
        return null;
    }

    /** Lifecycle / state change: edits an attendance status and logs ATTENDANCE_UPDATED. Returns null on success, or an error. */
    public String updateAttendanceStatus(int instructorId, int attendanceId, String newStatus) {
        if (newStatus == null || !VALID_STATUSES.contains(newStatus.toUpperCase())) return "Invalid attendance status.";
        newStatus = newStatus.toUpperCase();

        String oldStatus = null;
        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement find = conn.prepareStatement("SELECT status FROM attendance_records WHERE id = ?")) {
                find.setInt(1, attendanceId);
                try (ResultSet rs = find.executeQuery()) {
                    if (rs.next()) oldStatus = rs.getString(1);
                }
            }
            if (oldStatus == null) return "Attendance record #" + attendanceId + " does not exist.";
            if (oldStatus.equals(newStatus)) return "Record #" + attendanceId + " is already " + newStatus + ".";

            try (PreparedStatement upd = conn.prepareStatement("UPDATE attendance_records SET status = ? WHERE id = ?")) {
                upd.setString(1, newStatus);
                upd.setInt(2, attendanceId);
                upd.executeUpdate();
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return "Database error: " + e.getMessage();
        }

        logDao.logAction(instructorId, "ATTENDANCE_UPDATED",
                "Updated Attendance #" + attendanceId + " status from " + oldStatus + " to " + newStatus);
        return null;
    }

    public List<AttendanceRecord> getAllRecords() {
        return query(SELECT_RECORDS + "ORDER BY a.id DESC", -1);
    }

    public List<AttendanceRecord> getRecordsByStudentId(int studentId) {
        return query(SELECT_RECORDS + "WHERE a.student_id = ? ORDER BY a.id DESC", studentId);
    }

    private List<AttendanceRecord> query(String sql, int studentId) {
        List<AttendanceRecord> records = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            if (studentId >= 0) stmt.setInt(1, studentId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    records.add(new AttendanceRecord(
                            rs.getInt("id"), rs.getInt("student_id"), rs.getString("username"),
                            rs.getString("class_date"), rs.getString("status")));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return records;
    }
}
