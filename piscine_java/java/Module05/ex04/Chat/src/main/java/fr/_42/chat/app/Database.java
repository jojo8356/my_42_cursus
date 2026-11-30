package fr._42.chat.app;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

public final class Database {
    private Database() {
    }

    public static HikariDataSource createDataSource() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(System.getenv().getOrDefault("CHAT_DB_URL",
                "jdbc:postgresql://localhost:5432/Chat"));
        config.setUsername(System.getenv().getOrDefault("CHAT_DB_USER", "postgres"));
        config.setPassword(System.getenv().getOrDefault("CHAT_DB_PASSWORD", "postgres"));
        config.setMaximumPoolSize(5);
        config.setPoolName("module05-chat-pool");
        return new HikariDataSource(config);
    }
}
