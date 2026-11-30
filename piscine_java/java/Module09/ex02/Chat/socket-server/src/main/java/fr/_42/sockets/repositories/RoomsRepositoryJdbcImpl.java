package fr._42.sockets.repositories;

import fr._42.sockets.models.Room;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public final class RoomsRepositoryJdbcImpl implements RoomsRepository {
    private static final RowMapper<Room> ROOM_MAPPER =
            (row, index) -> new Room(row.getLong("id"), row.getString("name"),
                    row.getLong("created_by"));
    private final JdbcTemplate jdbcTemplate;

    public RoomsRepositoryJdbcImpl(DataSource dataSource) {
        jdbcTemplate = new JdbcTemplate(Objects.requireNonNull(dataSource,
                "DataSource is required"));
    }

    @Override
    public Room create(String name, Long createdBy) {
        KeyHolder keys = new GeneratedKeyHolder();
        int rows = jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO rooms (name, created_by) VALUES (?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, name);
            statement.setLong(2, createdBy);
            return statement;
        }, keys);
        Number id = keys.getKey();
        if (rows != 1 || id == null) {
            throw new IllegalStateException("Room insert did not return a generated id");
        }
        return new Room(id.longValue(), name, createdBy);
    }

    @Override
    public List<Room> findAll() {
        return List.copyOf(jdbcTemplate.query(
                "SELECT id, name, created_by FROM rooms ORDER BY id", ROOM_MAPPER));
    }

    @Override
    public Optional<Room> findById(Long id) {
        if (id == null || id <= 0) return Optional.empty();
        return jdbcTemplate.query("SELECT id, name, created_by FROM rooms WHERE id = ?",
                        ROOM_MAPPER, id)
                .stream().findFirst();
    }

    @Override
    public void addMember(Long roomId, Long userId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM room_members WHERE room_id = ? AND user_id = ?",
                Integer.class, roomId, userId);
        if (count == null || count == 0) {
            jdbcTemplate.update("INSERT INTO room_members (room_id, user_id) VALUES (?, ?)",
                    roomId, userId);
        }
    }

    @Override
    public void removeMember(Long roomId, Long userId) {
        jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ? AND user_id = ?",
                roomId, userId);
    }

    @Override
    public boolean isMember(Long roomId, Long userId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM room_members WHERE room_id = ? AND user_id = ?",
                Integer.class, roomId, userId);
        return count != null && count > 0;
    }

    @Override
    public void setLastRoom(Long userId, Long roomId) {
        int rows = jdbcTemplate.update("UPDATE users SET last_room_id = ? WHERE id = ?",
                roomId, userId);
        if (rows != 1) {
            throw new IllegalArgumentException("User does not exist: " + userId);
        }
    }

    @Override
    public Optional<Long> findLastRoom(Long userId) {
        List<Long> ids = jdbcTemplate.query("SELECT last_room_id FROM users WHERE id = ?",
                (row, index) -> {
                    long id = row.getLong("last_room_id");
                    return row.wasNull() ? null : id;
                }, userId);
        return ids.isEmpty() ? Optional.empty() : Optional.ofNullable(ids.get(0));
    }
}
