package fr._42.chat.repositories;

import fr._42.chat.models.Chatroom;
import fr._42.chat.models.Message;
import fr._42.chat.models.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;

public final class MessagesRepositoryJdbcImpl implements MessagesRepository {
    private static final String FIND_BY_ID = "SELECT m.id, m.text, m.message_time, "
            + "m.author_id, u.login AS author_login, u.password AS author_password, "
            + "m.room_id, c.name AS room_name "
            + "FROM messages m LEFT JOIN users u ON u.id = m.author_id "
            + "LEFT JOIN chatrooms c ON c.id = m.room_id WHERE m.id = ?";
    private final DataSource dataSource;

    public MessagesRepositoryJdbcImpl(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "DataSource is required");
    }

    @Override
    public Optional<Message> findById(Long id) {
        if (id == null || id <= 0) {
            return Optional.empty();
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_ID)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                Long authorId = result.getObject("author_id", Long.class);
                User author = authorId == null ? null
                        : new User(authorId, result.getString("author_login"),
                        result.getString("author_password"));
                Long roomId = result.getObject("room_id", Long.class);
                Chatroom room = roomId == null ? null
                        : new Chatroom(roomId, result.getString("room_name"), null, null);
                Timestamp timestamp = result.getTimestamp("message_time");
                return Optional.of(new Message(result.getLong("id"), author, room,
                        result.getString("text"),
                        timestamp == null ? null : timestamp.toLocalDateTime()));
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not find message " + id, error);
        }
    }

    @Override
    public void save(Message message) {
        Objects.requireNonNull(message, "Message must not be null");
        Long authorId = message.getAuthor() == null ? null : message.getAuthor().getId();
        Long roomId = message.getChatroom() == null ? null : message.getChatroom().getId();
        if (!exists("users", authorId)) {
            throw new NotSavedSubEntityException("Message author must already exist");
        }
        if (!exists("chatrooms", roomId)) {
            throw new NotSavedSubEntityException("Message room must already exist");
        }
        String sql = "INSERT INTO messages (author_id, room_id, text, message_time) "
                + "VALUES (?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql,
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, authorId);
            statement.setLong(2, roomId);
            statement.setString(3, message.getText());
            setTimestamp(statement, 4, message);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Insert did not create exactly one row");
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Database did not return a generated id");
                }
                message.setId(keys.getLong(1));
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not save message", error);
        }
    }

    @Override
    public void update(Message message) {
        Objects.requireNonNull(message, "Message must not be null");
        if (message.getId() == null || message.getId() <= 0) {
            throw new IllegalArgumentException("A persisted message id is required");
        }
        Long authorId = message.getAuthor() == null ? null : message.getAuthor().getId();
        Long roomId = message.getChatroom() == null ? null : message.getChatroom().getId();
        if (authorId != null && !exists("users", authorId)) {
            throw new NotSavedSubEntityException("Message author does not exist");
        }
        if (roomId != null && !exists("chatrooms", roomId)) {
            throw new NotSavedSubEntityException("Message room does not exist");
        }
        String sql = "UPDATE messages SET author_id = ?, room_id = ?, text = ?, "
                + "message_time = ? WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            setNullableLong(statement, 1, authorId);
            setNullableLong(statement, 2, roomId);
            statement.setString(3, message.getText());
            setTimestamp(statement, 4, message);
            statement.setLong(5, message.getId());
            if (statement.executeUpdate() == 0) {
                throw new MessageNotFoundException(message.getId());
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not update message "
                    + message.getId(), error);
        }
    }

    private boolean exists(String table, Long id) {
        if (id == null || id <= 0) {
            return false;
        }
        String sql = "SELECT 1 FROM " + table + " WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not validate related entity", error);
        }
    }

    private static void setNullableLong(PreparedStatement statement, int index,
                                        Long value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.BIGINT);
        } else {
            statement.setLong(index, value);
        }
    }

    private static void setTimestamp(PreparedStatement statement, int index,
                                     Message message) throws SQLException {
        if (message.getDateTime() == null) {
            statement.setNull(index, Types.TIMESTAMP);
        } else {
            statement.setTimestamp(index, Timestamp.valueOf(message.getDateTime()));
        }
    }
}
