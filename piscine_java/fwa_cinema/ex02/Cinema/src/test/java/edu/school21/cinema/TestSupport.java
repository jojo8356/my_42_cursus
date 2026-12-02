package edu.school21.cinema;

import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;

public final class TestSupport {
    private TestSupport() {
    }

    public static JdbcTemplate newJdbcTemplate() {
        String databaseName = "cinema" + UUID.randomUUID().toString().replace("-", "");
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + databaseName + ";DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
                "sa", "");
        dataSource.setDriverClassName("org.h2.Driver");
        DataSource source = dataSource;
        new ResourceDatabasePopulator(new ClassPathResource("sql/schema.sql")).execute(source);
        return new JdbcTemplate(source);
    }
}
