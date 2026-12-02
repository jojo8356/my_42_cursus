package fr._42.repositories;

import fr._42.models.User;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

public final class UsersRepositoryJdbcTemplateImpl implements UsersRepository {
    private static final RowMapper<User> USER_MAPPER =
            (result, rowNumber) -> new User(result.getLong("id"), result.getString("email"));
    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedTemplate;

    public UsersRepositoryJdbcTemplateImpl(DataSource dataSource) {
        Objects.requireNonNull(dataSource, "DataSource is required");
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.namedTemplate = new NamedParameterJdbcTemplate(dataSource);
    }

    @Override
    public User findById(Long id) {
        if (id == null || id <= 0) {
            return null;
        }
        List<User> users = jdbcTemplate.query(
                "SELECT id, email FROM users WHERE id = ?", USER_MAPPER, id);
        return users.isEmpty() ? null : users.get(0);
    }

    @Override
    public List<User> findAll() {
        return jdbcTemplate.query("SELECT id, email FROM users ORDER BY id", USER_MAPPER);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        List<User> users = namedTemplate.query(
                "SELECT id, email FROM users WHERE email = :email",
                new MapSqlParameterSource("email", email), USER_MAPPER);
        return users.stream().findFirst();
    }

    @Override
    public void save(User user) {
        validate(user, false);
        KeyHolder keys = new GeneratedKeyHolder();
        int rows = jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO users (email) VALUES (?)", Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, user.getEmail());
            return statement;
        }, keys);
        Number id = keys.getKey();
        if (rows != 1 || id == null) {
            throw new RepositoryException("Insert did not return exactly one generated id",
                    new IllegalStateException("rows=" + rows + ", id=" + id));
        }
        user.setId(id.longValue());
    }

    @Override
    public void update(User user) {
        validate(user, true);
        int rows = jdbcTemplate.update("UPDATE users SET email = ? WHERE id = ?",
                user.getEmail(), user.getId());
        if (rows == 0) {
            throw new UserNotFoundException(user.getId());
        }
    }

    @Override
    public void delete(Long id) {
        if (id != null && id > 0) {
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", id);
        }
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
