package fr._42.sockets.repositories;

import fr._42.sockets.models.User;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public final class UsersRepositoryJdbcImpl implements UsersRepository {
    private static final RowMapper<User> USER_MAPPER = (row, index) -> new User(
            row.getLong("id"), row.getString("username"), row.getString("password_hash"));
    private final JdbcTemplate jdbcTemplate;

    public UsersRepositoryJdbcImpl(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(Objects.requireNonNull(dataSource,
                "DataSource is required"));
    }

    @Override
    public Optional<User> findByUsername(String username) {
        List<User> users = jdbcTemplate.query(
                "SELECT id, username, password_hash FROM users WHERE username = ?",
                USER_MAPPER, username);
        return users.stream().findFirst();
    }

    @Override
    public void save(String username, String passwordHash) {
        int rows = jdbcTemplate.update(
                "INSERT INTO users (username, password_hash) VALUES (?, ?)",
                username, passwordHash);
        if (rows != 1) {
            throw new IllegalStateException("Expected to insert one user, inserted " + rows);
        }
    }
}
