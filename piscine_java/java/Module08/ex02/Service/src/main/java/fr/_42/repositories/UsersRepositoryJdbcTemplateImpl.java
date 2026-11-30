package fr._42.repositories;

import fr._42.models.User;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository("usersRepositoryJdbcTemplate")
public final class UsersRepositoryJdbcTemplateImpl implements UsersRepository {
    private static final RowMapper<User> USER_MAPPER = (result, row) -> new User(
            result.getLong("id"), result.getString("email"), result.getString("password"));
    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedTemplate;

    @Autowired
    public UsersRepositoryJdbcTemplateImpl(@Qualifier("dataSource") DataSource dataSource) {
        Objects.requireNonNull(dataSource, "DataSource is required");
        jdbcTemplate = new JdbcTemplate(dataSource);
        namedTemplate = new NamedParameterJdbcTemplate(dataSource);
    }

    @Override
    public User findById(Long id) {
        if (id == null || id <= 0) return null;
        List<User> result = jdbcTemplate.query(
                "SELECT id, email, password FROM users WHERE id = ?", USER_MAPPER, id);
        return result.isEmpty() ? null : result.get(0);
    }

    @Override
    public List<User> findAll() {
        return jdbcTemplate.query("SELECT id, email, password FROM users ORDER BY id",
                USER_MAPPER);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        if (email == null || email.isBlank()) return Optional.empty();
        List<User> result = namedTemplate.query(
                "SELECT id, email, password FROM users WHERE email = :email",
                new MapSqlParameterSource("email", email), USER_MAPPER);
        return result.stream().findFirst();
    }

    @Override
    public void save(User user) {
        validate(user, false);
        KeyHolder keys = new GeneratedKeyHolder();
        int changed = jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO users (email, password) VALUES (?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, user.getEmail());
            statement.setString(2, user.getPassword());
            return statement;
        }, keys);
        Number id = keys.getKey();
        if (changed != 1 || id == null) {
            throw new RepositoryException("Insert failed to return exactly one user id",
                    new IllegalStateException("rows=" + changed + ", id=" + id));
        }
        user.setId(id.longValue());
    }

    @Override
    public void update(User user) {
        validate(user, true);
        int changed = jdbcTemplate.update(
                "UPDATE users SET email = ?, password = ? WHERE id = ?",
                user.getEmail(), user.getPassword(), user.getId());
        if (changed == 0) throw new UserNotFoundException(user.getId());
    }

    @Override
    public void delete(Long id) {
        if (id != null && id > 0) jdbcTemplate.update("DELETE FROM users WHERE id = ?", id);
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
