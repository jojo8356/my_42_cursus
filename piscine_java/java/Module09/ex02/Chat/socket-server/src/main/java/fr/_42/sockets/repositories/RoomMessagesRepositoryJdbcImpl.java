package fr._42.sockets.repositories;

import fr._42.sockets.models.RoomMessage;
import fr._42.sockets.models.User;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public final class RoomMessagesRepositoryJdbcImpl implements RoomMessagesRepository {
    private static final RowMapper<RoomMessage> MESSAGE_MAPPER = (row, index) -> {
        Timestamp timestamp = row.getTimestamp("sent_at");
        return new RoomMessage(row.getLong("id"), row.getLong("room_id"),
                row.getLong("sender_id"), row.getString("username"),
                row.getString("message_text"),
                timestamp == null ? null : timestamp.toLocalDateTime().toString());
    };
    private final JdbcTemplate jdbcTemplate;

    public RoomMessagesRepositoryJdbcImpl(DataSource dataSource) {
        jdbcTemplate = new JdbcTemplate(Objects.requireNonNull(dataSource,
                "DataSource is required"));
    }

    @Override
    public RoomMessage save(User sender, Long roomId, String text) {
        Objects.requireNonNull(sender, "Sender is required");
        Objects.requireNonNull(roomId, "Room id is required");
        KeyHolder keys = new GeneratedKeyHolder();
        int rows = jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO messages (sender_id, room_id, message_text, sent_at) "
                            + "VALUES (?, ?, ?, CURRENT_TIMESTAMP)",
                    Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, sender.id());
            statement.setLong(2, roomId);
            statement.setString(3, text);
            return statement;
        }, keys);
        Number id = keys.getKey();
        if (rows != 1 || id == null) {
            throw new IllegalStateException("Message insert did not return a generated id");
        }
        return jdbcTemplate.queryForObject(
                "SELECT m.id, m.room_id, m.sender_id, u.username, m.message_text, m.sent_at "
                        + "FROM messages m JOIN users u ON u.id = m.sender_id WHERE m.id = ?",
                MESSAGE_MAPPER, id.longValue());
    }

    @Override
    public List<RoomMessage> findLastMessages(Long roomId, int limit) {
        if (roomId == null || roomId <= 0) {
            throw new IllegalArgumentException("A valid room id is required");
        }
        if (limit < 1 || limit > 100) {
            throw new IllegalArgumentException("Message history limit must be in the range 1..100");
        }
        String sql = "SELECT m.id, m.room_id, m.sender_id, u.username, m.message_text, m.sent_at "
                + "FROM messages m JOIN users u ON u.id = m.sender_id "
                + "WHERE m.room_id = ? ORDER BY m.id DESC FETCH FIRST " + limit + " ROWS ONLY";
        List<RoomMessage> messages = new ArrayList<>(jdbcTemplate.query(sql, MESSAGE_MAPPER,
                roomId));
        Collections.reverse(messages);
        return List.copyOf(messages);
    }
}
