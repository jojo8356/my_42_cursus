package fr._42.sockets.repositories;

import fr._42.sockets.models.Message;
import fr._42.sockets.models.User;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public final class MessagesRepositoryJdbcImpl implements MessagesRepository {
    private static final RowMapper<Message> MESSAGE_MAPPER = (row, index) -> {
        Timestamp timestamp = row.getTimestamp("sent_at");
        LocalDateTime sentAt = timestamp == null ? null : timestamp.toLocalDateTime();
        return new Message(row.getLong("id"), row.getLong("sender_id"),
                row.getString("username"), row.getString("message_text"), sentAt);
    };
    private final JdbcTemplate jdbcTemplate;

    public MessagesRepositoryJdbcImpl(javax.sql.DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(Objects.requireNonNull(dataSource,
                "DataSource is required"));
    }

    @Override
    public Message save(User sender, String text) {
        Objects.requireNonNull(sender, "Sender is required");
        KeyHolder keys = new GeneratedKeyHolder();
        int rows = jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO messages (sender_id, message_text, sent_at) "
                            + "VALUES (?, ?, CURRENT_TIMESTAMP)",
                    Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, sender.id());
            statement.setString(2, text);
            return statement;
        }, keys);
        Number id = keys.getKey();
        if (rows != 1 || id == null) {
            throw new IllegalStateException("Message insert did not return a generated id");
        }
        return jdbcTemplate.queryForObject(
                "SELECT m.id, m.sender_id, u.username, m.message_text, m.sent_at "
                        + "FROM messages m JOIN users u ON u.id = m.sender_id WHERE m.id = ?",
                MESSAGE_MAPPER, id.longValue());
    }

    @Override
    public List<Message> findAll() {
        return jdbcTemplate.query("SELECT m.id, m.sender_id, u.username, m.message_text, "
                        + "m.sent_at FROM messages m JOIN users u ON u.id = m.sender_id "
                        + "ORDER BY m.id",
                MESSAGE_MAPPER);
    }
}
