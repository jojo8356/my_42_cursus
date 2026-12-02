package edu.school21.cinema.repositories;

import edu.school21.cinema.models.UploadedImage;
import java.sql.PreparedStatement;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

public class ImageRepository {
    private final JdbcTemplate jdbcTemplate;

    public ImageRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public UploadedImage insert(long userId, String storedName, String originalName) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        PreparedStatementCreator creator = connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO uploaded_images (user_id, stored_name, original_name) "
                            + "VALUES (?, ?, ?)",
                    new String[]{"id"});
            statement.setLong(1, userId);
            statement.setString(2, storedName);
            statement.setString(3, originalName);
            return statement;
        };
        jdbcTemplate.update(creator, keyHolder);
        Number generatedId = keyHolder.getKey();
        if (generatedId == null) {
            throw new IllegalStateException("The database did not return an image id.");
        }
        return jdbcTemplate.queryForObject(
                "SELECT id, user_id, stored_name, original_name, uploaded_at "
                        + "FROM uploaded_images WHERE id = ?",
                (resultSet, rowNumber) -> new UploadedImage(
                        resultSet.getLong("id"),
                        resultSet.getLong("user_id"),
                        resultSet.getString("stored_name"),
                        resultSet.getString("original_name"),
                        resultSet.getTimestamp("uploaded_at")),
                generatedId.longValue());
    }

    public List<UploadedImage> findByUserId(long userId) {
        return jdbcTemplate.query(
                "SELECT id, user_id, stored_name, original_name, uploaded_at "
                        + "FROM uploaded_images WHERE user_id = ? "
                        + "ORDER BY uploaded_at DESC, id DESC",
                (resultSet, rowNumber) -> mapImage(resultSet.getLong("id"),
                        resultSet.getLong("user_id"), resultSet.getString("stored_name"),
                        resultSet.getString("original_name"),
                        resultSet.getTimestamp("uploaded_at")),
                userId);
    }

    public UploadedImage findByStoredNameAndUserId(String storedName, long userId) {
        List<UploadedImage> rows = jdbcTemplate.query(
                "SELECT id, user_id, stored_name, original_name, uploaded_at "
                        + "FROM uploaded_images WHERE stored_name = ? AND user_id = ?",
                (resultSet, rowNumber) -> mapImage(resultSet.getLong("id"),
                        resultSet.getLong("user_id"), resultSet.getString("stored_name"),
                        resultSet.getString("original_name"),
                        resultSet.getTimestamp("uploaded_at")),
                storedName, userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private static UploadedImage mapImage(long id, long userId, String storedName,
                                          String originalName, java.sql.Timestamp uploadedAt) {
        return new UploadedImage(id, userId, storedName, originalName, uploadedAt);
    }
}
