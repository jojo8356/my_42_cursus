package fr._42.chat.repositories;

import fr._42.chat.models.Chatroom;
import fr._42.chat.models.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.sql.DataSource;

public final class UsersRepositoryJdbcImpl implements UsersRepository {
    private static final String FIND_ALL_PAGE = "SELECT u.id AS user_id, u.login, "
            + "u.password, c.id AS created_id, c.name AS created_name, "
            + "r.id AS room_id, r.name AS room_name, owner.id AS owner_id, "
            + "owner.login AS owner_login, owner.password AS owner_password "
            + "FROM (SELECT id, login, password FROM users ORDER BY id "
            + "LIMIT ? OFFSET ?) u "
            + "LEFT JOIN chatrooms c ON c.owner_id = u.id "
            + "LEFT JOIN user_chatrooms uc ON uc.user_id = u.id "
            + "LEFT JOIN chatrooms r ON r.id = uc.room_id "
            + "LEFT JOIN users owner ON owner.id = r.owner_id "
            + "ORDER BY u.id, c.id, r.id";
    private final DataSource dataSource;

    public UsersRepositoryJdbcImpl(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "DataSource is required");
    }

    @Override
    public List<User> findAll(int page, int size) {
        if (page < 0 || size < 1) {
            throw new IllegalArgumentException("Page must be non-negative and size positive");
        }
        final int offset;
        try {
            offset = Math.multiplyExact(page, size);
        } catch (ArithmeticException overflow) {
            throw new IllegalArgumentException("Page offset is too large", overflow);
        }

        Map<Long, User> users = new LinkedHashMap<>();
        Map<Long, Set<Long>> createdIds = new HashMap<>();
        Map<Long, Set<Long>> roomIds = new HashMap<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_ALL_PAGE)) {
            statement.setInt(1, size);
            statement.setInt(2, offset);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    long userId = result.getLong("user_id");
                    User user = users.computeIfAbsent(userId,
                            ignored -> new User(userId, resultString(result, "login"),
                                    resultString(result, "password")));
                    addCreatedRoom(result, user, createdIds);
                    addMemberRoom(result, user, roomIds);
                }
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not load users page", error);
        }
        return new ArrayList<>(users.values());
    }

    private static void addCreatedRoom(ResultSet result, User user,
                                       Map<Long, Set<Long>> seen) throws SQLException {
        Long roomId = nullableLong(result, "created_id");
        if (roomId == null || !seen.computeIfAbsent(user.getId(), key -> new HashSet<>())
                .add(roomId)) {
            return;
        }
        user.addCreatedRoom(new Chatroom(roomId, result.getString("created_name"),
                user, List.of()));
    }

    private static void addMemberRoom(ResultSet result, User user,
                                      Map<Long, Set<Long>> seen) throws SQLException {
        Long roomId = nullableLong(result, "room_id");
        if (roomId == null || !seen.computeIfAbsent(user.getId(), key -> new HashSet<>())
                .add(roomId)) {
            return;
        }
        Long ownerId = nullableLong(result, "owner_id");
        User owner = ownerId == null ? null
                : new User(ownerId, result.getString("owner_login"),
                result.getString("owner_password"));
        user.addRoom(new Chatroom(roomId, result.getString("room_name"), owner, List.of()));
    }

    private static Long nullableLong(ResultSet result, String column) throws SQLException {
        Object value = result.getObject(column);
        return value == null ? null : ((Number) value).longValue();
    }

    private static String resultString(ResultSet result, String column) {
        try {
            return result.getString(column);
        } catch (SQLException error) {
            throw new IllegalStateException(error);
        }
    }
}
