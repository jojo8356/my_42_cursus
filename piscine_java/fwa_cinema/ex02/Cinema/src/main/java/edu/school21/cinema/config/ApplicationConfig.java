package edu.school21.cinema.config;

import edu.school21.cinema.repositories.ImageRepository;
import edu.school21.cinema.repositories.LoginHistoryRepository;
import edu.school21.cinema.repositories.UserRepository;
import edu.school21.cinema.services.AuthenticationService;
import edu.school21.cinema.services.ImageStorage;
import edu.school21.cinema.services.ImageUploadService;
import edu.school21.cinema.services.ProfileService;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.DataSourceInitializer;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@PropertySource("classpath:application.properties")
public class ApplicationConfig {
    @Bean
    public DataSource dataSource(@Value("${db.driver}") String driver,
                                 @Value("${db.url}") String url,
                                 @Value("${db.user}") String username,
                                 @Value("${db.password}") String password) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName(driver);
        dataSource.setUrl(url);
        dataSource.setUsername(username);
        dataSource.setPassword(password);
        return dataSource;
    }

    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    public UserRepository userRepository(JdbcTemplate jdbcTemplate) {
        return new UserRepository(jdbcTemplate);
    }

    @Bean
    public LoginHistoryRepository loginHistoryRepository(JdbcTemplate jdbcTemplate) {
        return new LoginHistoryRepository(jdbcTemplate);
    }

    @Bean
    public ImageRepository imageRepository(JdbcTemplate jdbcTemplate) {
        return new ImageRepository(jdbcTemplate);
    }

    @Bean
    public AuthenticationService authenticationService(
            UserRepository userRepository, PasswordEncoder passwordEncoder,
            LoginHistoryRepository loginHistoryRepository) {
        return new AuthenticationService(userRepository, passwordEncoder, loginHistoryRepository);
    }

    @Bean
    public ImageStorage imageStorage(@Value("${storage.path}") String storagePath) {
        return new ImageStorage(storagePath);
    }

    @Bean
    public ImageUploadService imageUploadService(ImageRepository imageRepository,
                                                 ImageStorage imageStorage) {
        return new ImageUploadService(imageRepository, imageStorage);
    }

    @Bean
    public ProfileService profileService(LoginHistoryRepository loginHistoryRepository,
                                         ImageRepository imageRepository) {
        return new ProfileService(loginHistoryRepository, imageRepository);
    }

    @Bean
    public DataSourceInitializer dataSourceInitializer(DataSource dataSource) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(
                new ClassPathResource("sql/schema.sql"),
                new ClassPathResource("sql/data.sql"));
        DataSourceInitializer initializer = new DataSourceInitializer();
        initializer.setDataSource(dataSource);
        initializer.setDatabasePopulator(populator);
        return initializer;
    }
}
