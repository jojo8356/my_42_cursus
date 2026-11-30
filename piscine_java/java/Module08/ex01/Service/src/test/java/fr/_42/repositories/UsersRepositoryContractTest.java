package fr._42.repositories;

import fr._42.models.User;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UsersRepositoryContractTest {
    private EmbeddedDatabase database;

    @BeforeEach
    void setUp() {
        database = new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.HSQL)
                .addScript("schema.sql")
                .addScript("data.sql")
                .build();
    }

    @AfterEach
    void tearDown() {
        database.shutdown();
    }

    @ParameterizedTest(name = "{0} implements the CRUD contract")
    @MethodSource("repositoryImplementations")
    void bothImplementationsBehaveConsistently(
            String name, Function<DataSource, UsersRepository> factory) {
        UsersRepository repository = factory.apply(database);
        List<User> initial = repository.findAll();
        assertEquals(2, initial.size());
        assertEquals(List.of("alice@example.test", "bob@example.test"),
                initial.stream().map(User::getEmail).toList());
        assertEquals(initial.get(0), repository.findById(initial.get(0).getId()));
        assertNull(repository.findById(999L));
        assertNull(repository.findById(null));
        assertNull(repository.findById(0L));
        assertEquals(Optional.of(initial.get(1)), repository.findByEmail("bob@example.test"));
        assertEquals(Optional.empty(), repository.findByEmail("missing@example.test"));
        assertEquals(Optional.empty(), repository.findByEmail(" "));

        User created = new User(null, "quote' OR 'x'='x@example.test");
        repository.save(created);
        assertNotNull(created.getId());
        assertTrue(initial.stream().noneMatch(user -> user.getId().equals(created.getId())));
        assertEquals(created, repository.findById(created.getId()));
        assertEquals(Optional.of(created), repository.findByEmail(created.getEmail()));

        created.setEmail("updated@example.test");
        repository.update(created);
        assertEquals(created, repository.findById(created.getId()));
        assertEquals(Optional.empty(), repository.findByEmail("quote' OR 'x'='x@example.test"));
        assertThrows(UserNotFoundException.class,
                () -> repository.update(new User(999L, "not-found@example.test")));
        assertThrows(IllegalArgumentException.class,
                () -> repository.save(new User(null, "  ")));

        repository.delete(created.getId());
        assertNull(repository.findById(created.getId()));
        repository.delete(null);
        repository.delete(0L);
        repository.delete(999L);
        assertEquals(initial, repository.findAll());
    }

    static Stream<Arguments> repositoryImplementations() {
        return Stream.of(
                Arguments.of("JDBC", (Function<DataSource, UsersRepository>)
                        UsersRepositoryJdbcImpl::new),
                Arguments.of("JdbcTemplate", (Function<DataSource, UsersRepository>)
                        UsersRepositoryJdbcTemplateImpl::new));
    }
}
