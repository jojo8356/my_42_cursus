package fr._42.config;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackages = {"fr._42.repositories", "fr._42.services"})
@PropertySource("classpath:db.properties")
public class ApplicationConfig {
    @Bean(name = "dataSource", destroyMethod = "close")
    public DataSource dataSource(Environment environment) {
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(environment.getRequiredProperty("db.url"));
        dataSource.setUsername(environment.getRequiredProperty("db.user"));
        dataSource.setPassword(environment.getRequiredProperty("db.password"));
        dataSource.setDriverClassName(environment.getRequiredProperty("db.driver.name"));
        dataSource.setMaximumPoolSize(5);
        return dataSource;
    }
}
