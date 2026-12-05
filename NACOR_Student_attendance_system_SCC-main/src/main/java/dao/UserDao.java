package dao;

import model.User;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class UserDao {
    public static final List<String> VALID_ROLES = List.of("ADMIN", "INSTRUCTOR", "STUDENT");
    public static final List<String> VALID_STATUSES = List.of("PENDING", "APPROVED", "DISABLED");

    private final ActivityLogDao logDao = new ActivityLogDao();

    private static final String USER_COLUMNS = "SELECT id, username, password, role, status FROM users ";

    private User mapUser(ResultSet rs) throws SQLException {
        return new User(
                rs.getInt("id"),
                rs.getString("username"),
                rs.getString("password"),
                rs.getString("role"),
                rs.getString("status")
        );
    }

    public User login(String username, String password) {
        String sql = USER_COLUMNS + "WHERE username = ? AND password = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, username);
            stmt.setString(2, password);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return mapUser(rs);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /** Returns null on success (status is set automatically), or an error message. */
    public String register(String username, String password, String role) {
        if (username == null || username.isBlank()) return "Username cannot be empty.";
        if (password == null || password.isBlank()) return "Password cannot be empty.";
        username = username.trim();

        try (Connection conn = DatabaseConnection.getConnection()) {
            try (PreparedStatement check = conn.prepareStatement("SELECT 1 FROM users WHERE username = ?")) {
                check.setString(1, username);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) return "Username already exists.";
                }
            }

            // Bootstrap: the very first ADMIN is approved automatically,
            // otherwise nobody could ever approve any account.
            String status = "PENDING";
            if ("ADMIN".equals(role)) {
                try (PreparedStatement st = conn.prepareStatement(
                        "SELECT COUNT(*) FROM users WHERE role = 'ADMIN' AND status = 'APPROVED'");
                     ResultSet rs = st.executeQuery()) {
                    if (rs.next() && rs.getInt(1) == 0) status = "APPROVED";
                }
            }

            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO users (username, password, role, status) VALUES (?, ?, ?, ?)")) {
                stmt.setString(1, username);
                stmt.setString(2, password);
                stmt.setString(3, role);
                stmt.setString(4, status);
                stmt.executeUpdate();
            }
            return null;
        } catch (SQLException e) {
            e.printStackTrace();
            return "Database error: " + e.getMessage();
        }
    }

    public String getStatus(String username) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT status FROM users WHERE username = ?")) {
            stmt.setString(1, username.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getString(1);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "PENDING";
    }

    public User findById(int id) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(USER_COLUMNS + "WHERE id = ?")) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return mapUser(rs);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public List<User> getAllUsers() {
        return query(USER_COLUMNS + "ORDER BY id");
    }

    public List<User> getUsersByStatus(String status) {
        return query(USER_COLUMNS + "WHERE status = ? ORDER BY id", status);
    }

    public List<User> getUsersByRoleAndStatus(String role, String status) {
        return query(USER_COLUMNS + "WHERE role = ? AND status = ? ORDER BY id", role, status);
    }

    private List<User> query(String sql, String... params) {
        List<User> users = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) stmt.setString(i + 1, params[i]);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) users.add(mapUser(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return users;
    }

    /** Deliverable 5: Account approval with auto-logging. Returns null on success, or an error message. */
    public String approveUser(int adminId, int targetUserId) {
        User target = findById(targetUserId);
        if (target == null) return "User ID " + targetUserId + " does not exist.";
        if (!"PENDING".equalsIgnoreCase(target.getStatus())) return "User ID " + targetUserId + " is not pending approval.";

        String sql = "UPDATE users SET status = 'APPROVED' WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, targetUserId);
            if (stmt.executeUpdate() == 0) return "Approval failed.";
        } catch (SQLException e) {
            e.printStackTrace();
            return "Database error: " + e.getMessage();
        }

        logDao.logAction(adminId, "USER_APPROVED",
                "Admin [" + adminId + "] approved account for User ID " + targetUserId);
        return null;
    }

    /** Deliverable 7: Role/status update with validation and auto-logging. Returns null on success, or an error message. */
    public String updateUserRoleAndStatus(int adminId, int targetUserId, String newRole, String newStatus) {
        if (adminId == targetUserId) return "You cannot edit your own account.";
        if (newRole == null || !VALID_ROLES.contains(newRole.toUpperCase())) return "Invalid role.";
        if (newStatus == null || !VALID_STATUSES.contains(newStatus.toUpperCase())) return "Invalid status.";
        if (findById(targetUserId) == null) return "User ID " + targetUserId + " does not exist.";

        String role = newRole.toUpperCase();
        String status = newStatus.toUpperCase();
        String sql = "UPDATE users SET role = ?, status = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, role);
            stmt.setString(2, status);
            stmt.setInt(3, targetUserId);
            if (stmt.executeUpdate() == 0) return "Update failed.";
        } catch (SQLException e) {
            e.printStackTrace();
            return "Database error: " + e.getMessage();
        }

        logDao.logAction(adminId, "USER_UPDATED",
                "Admin [" + adminId + "] changed role of User " + targetUserId + " to " + role
                        + ", status to " + status);
        return null;
    }
}
