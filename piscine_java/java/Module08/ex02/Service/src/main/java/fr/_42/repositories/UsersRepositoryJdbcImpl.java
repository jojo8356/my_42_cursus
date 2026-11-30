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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;

@Repository("usersRepositoryJdbc")
public final class UsersRepositoryJdbcImpl implements UsersRepository {
    private final DataSource dataSource;

    @Autowired
    public UsersRepositoryJdbcImpl(@Qualifier("dataSource") DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "DataSource is required");
    }

    @Override
    public User findById(Long id) {
        if (id == null || id <= 0) return null;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id, email, password FROM users WHERE id = ?")) {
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
        List<User> users = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id, email, password FROM users ORDER BY id");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) users.add(map(result));
            return users;
        } catch (SQLException error) {
            throw new RepositoryException("Could not list users", error);
        }
    }

    @Override
    public Optional<User> findByEmail(String email) {
        if (email == null || email.isBlank()) return Optional.empty();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id, email, password FROM users WHERE email = ?")) {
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
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO users (email, password) VALUES (?, ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, user.getEmail());
            statement.setString(2, user.getPassword());
            if (statement.executeUpdate() != 1) throw new SQLException("Insert failed");
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("No generated user id returned");
                user.setId(keys.getLong(1));
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not save user", error);
        }
    }

    @Override
    public void update(User user) {
        validate(user, true);
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE users SET email = ?, password = ? WHERE id = ?")) {
            statement.setString(1, user.getEmail());
            statement.setString(2, user.getPassword());
            statement.setLong(3, user.getId());
            if (statement.executeUpdate() == 0) throw new UserNotFoundException(user.getId());
        } catch (SQLException error) {
            throw new RepositoryException("Could not update user " + user.getId(), error);
        }
    }

    @Override
    public void delete(Long id) {
        if (id == null || id <= 0) return;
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
        return new User(result.getLong("id"), result.getString("email"),
                result.getString("password"));
    }

    private static void validate(User user, boolean requireId) {
        Objects.requireNonNull(user, "User is required");
        if (user.getEmail() == null || user.getEmail().isBlank()
                || user.getPassword() == null || user.getPassword().isBlank()) {
            throw new IllegalArgumentException("Email and password are required");
        }
        if (requireId && (user.getId() == null || user.getId() <= 0)) {
            throw new IllegalArgumentException("Persisted user id is required");
        }
    }
}
