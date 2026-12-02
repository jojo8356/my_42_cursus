package edu.school21.cinema.repositories;

import edu.school21.cinema.models.LoginHistoryEntry;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

public class LoginHistoryRepository {
    private final JdbcTemplate jdbcTemplate;

    public LoginHistoryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(long userId, Instant authenticatedAt, String ipAddress) {
        String safeAddress = ipAddress == null || ipAddress.trim().isEmpty()
                ? "unknown" : ipAddress.trim();
        if (safeAddress.length() > 45) {
            safeAddress = safeAddress.substring(0, 45);
        }
        jdbcTemplate.update(
                "INSERT INTO login_history (user_id, authenticated_at, ip_address) VALUES (?, ?, ?)",
                userId, Timestamp.from(authenticatedAt), safeAddress);
    }

    public List<LoginHistoryEntry> findByUserId(long userId) {
        return jdbcTemplate.query(
                "SELECT id, user_id, authenticated_at, ip_address FROM login_history "
                        + "WHERE user_id = ? ORDER BY authenticated_at DESC, id DESC",
                (resultSet, rowNumber) -> new LoginHistoryEntry(
                        resultSet.getLong("id"),
                        resultSet.getLong("user_id"),
                        resultSet.getTimestamp("authenticated_at"),
                        resultSet.getString("ip_address")),
                userId);
    }
}
