package fr._42.repositories;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class EmbeddedDataSourceTest {
    private EmbeddedDatabase database;

    @BeforeEach
    void setUp() {
        database = EmbeddedDataSourceFactory.create();
    }

    @AfterEach
    void tearDown() {
        database.shutdown();
    }

    @Test
    void connectionIsAvailableAndSeedDataWasLoaded() throws SQLException {
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM products")) {
            assertNotNull(connection);
            result.next();
            assertEquals(5, result.getInt(1));
        }
    }

    @Test
    void eachCallGetsAUsableConnection() throws SQLException {
        try (Connection first = database.getConnection();
             Connection second = database.getConnection()) {
            assertNotNull(first);
            assertNotNull(second);
            assertEquals(false, first.isClosed());
            assertEquals(false, second.isClosed());
        }
    }
}
