package fr._42.repositories;

import fr._42.models.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;

public final class UsersRepositoryJdbcImpl implements UsersRepository {
    private static final String SELECT_COLUMNS = "id, email";
    private final DataSource dataSource;

    public UsersRepositoryJdbcImpl(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "DataSource is required");
    }

    @Override
    public User findById(Long id) {
        if (id == null || id <= 0) {
            return null;
        }
        String sql = "SELECT " + SELECT_COLUMNS + " FROM users WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? map(result) : null;
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not find user " + id, error);
        }
    }

    @Override
    public List<User> findAll() {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM users ORDER BY id";
        List<User> users = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                users.add(map(result));
            }
            return users;
        } catch (SQLException error) {
            throw new RepositoryException("Could not list users", error);
        }
    }

    @Override
    public Optional<User> findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        String sql = "SELECT " + SELECT_COLUMNS + " FROM users WHERE email = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(map(result)) : Optional.empty();
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not find user by email", error);
        }
    }

    @Override
    public void save(User user) {
        validate(user, false);
        String sql = "INSERT INTO users (email) VALUES (?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql,
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, user.getEmail());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Insert did not create exactly one row");
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Database did not return a generated id");
                }
                user.setId(keys.getLong(1));
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not save user", error);
        }
    }

    @Override
    public void update(User user) {
        validate(user, true);
        String sql = "UPDATE users SET email = ? WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, user.getEmail());
            statement.setLong(2, user.getId());
            if (statement.executeUpdate() == 0) {
                throw new UserNotFoundException(user.getId());
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not update user " + user.getId(), error);
        }
    }

    @Override
    public void delete(Long id) {
        if (id == null || id <= 0) {
            return;
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM users WHERE id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        } catch (SQLException error) {
            throw new RepositoryException("Could not delete user " + id, error);
        }
    }

    private static User map(ResultSet result) throws SQLException {
        return new User(result.getLong("id"), result.getString("email"));
    }

    private static void validate(User user, boolean requireId) {
        Objects.requireNonNull(user, "User is required");
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        if (requireId && (user.getId() == null || user.getId() <= 0)) {
            throw new IllegalArgumentException("A persisted user id is required");
        }
    }
}
