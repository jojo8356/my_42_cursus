package edu.school21.cinema.repositories;

import edu.school21.cinema.models.User;
import edu.school21.cinema.models.UserCredentials;
import java.sql.PreparedStatement;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

public class UserRepository {
    private final JdbcTemplate jdbcTemplate;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public User insert(String firstName, String lastName, String phone,
                       String email, String passwordHash) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        PreparedStatementCreator creator = connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO users (first_name, last_name, phone, email, password_hash) "
                            + "VALUES (?, ?, ?, ?, ?)",
                    new String[]{"id"});
            statement.setString(1, firstName);
            statement.setString(2, lastName);
            statement.setString(3, phone);
            statement.setString(4, email);
            statement.setString(5, passwordHash);
            return statement;
        };
        jdbcTemplate.update(creator, keyHolder);
        Number generatedId = keyHolder.getKey();
        if (generatedId == null) {
            throw new IllegalStateException("The database did not return a user id.");
        }
        return new User(generatedId.longValue(), firstName, lastName, phone, email);
    }

    public UserCredentials findCredentialsByEmail(String email) {
        List<UserCredentials> rows = jdbcTemplate.query(
                "SELECT id, first_name, last_name, phone, email, password_hash "
                        + "FROM users WHERE email = ?",
                (resultSet, rowNumber) -> {
                    User user = new User(
                            resultSet.getLong("id"),
                            resultSet.getString("first_name"),
                            resultSet.getString("last_name"),
                            resultSet.getString("phone"),
                            resultSet.getString("email"));
                    return new UserCredentials(user, resultSet.getString("password_hash"));
                },
                email);
        return rows.isEmpty() ? null : rows.get(0);
    }
}
