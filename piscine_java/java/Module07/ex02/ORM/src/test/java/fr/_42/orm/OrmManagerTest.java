package fr._42.orm;

import fr._42.annotations.OrmColumn;
import fr._42.annotations.OrmColumnId;
import fr._42.annotations.OrmEntity;
import fr._42.exceptions.EntityNotFoundException;
import fr._42.models.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrmManagerTest {
    private EmbeddedDatabase database;
    private OrmManager manager;

    @BeforeEach
    void setUp() {
        database = new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.HSQL)
                .build();
        manager = new OrmManager(database, User.class);
    }

    @AfterEach
    void tearDown() {
        database.shutdown();
    }

    @Test
    void saveGeneratesIdAndFindsAllSupportedFieldTypes() {
        User user = new User(null, "Ada", "Lovelace", 36, 99.5, true);
        manager.save(user);
        assertNotNull(user.getId());
        assertEquals(user.toString(), manager.findById(user.getId(), User.class).toString());
    }

    @Test
    void updatePersistsNullFieldsAndNonNullValues() {
        User user = new User(null, "Grace", "Hopper", 85, 1.25, true);
        manager.save(user);
        user.setLastName(null);
        user.setAge(null);
        user.setRating(null);
        user.setActive(false);
        manager.update(user);

        User reloaded = manager.findById(user.getId(), User.class);
        assertNotNull(reloaded);
        assertNull(reloaded.getLastName());
        assertNull(reloaded.getAge());
        assertNull(reloaded.getRating());
        assertEquals(false, reloaded.getActive());
    }

    @Test
    void absentIdReturnsNullAndUpdateAbsentIdThrows() {
        assertNull(manager.findById(999L, User.class));
        User absent = new User(999L, "nobody", "missing", 1, 0.0, false);
        assertThrows(EntityNotFoundException.class, () -> manager.update(absent));
    }

    @Test
    void managerInitializationDropsAndRecreatesMappedTable() {
        User user = new User(null, "Temporary", "Record", 1, 1.0, true);
        manager.save(user);
        OrmManager fresh = new OrmManager(database, User.class);
        assertNull(fresh.findById(user.getId(), User.class));
    }

    @Test
    void unsafeSqlIdentifiersAndUnsupportedTypesAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new OrmManager(database, UnsafeEntity.class));
        assertThrows(IllegalArgumentException.class,
                () -> new OrmManager(database, UnsupportedEntity.class));
    }

    @OrmEntity(table = "users; DROP TABLE products")
    static final class UnsafeEntity {
        @OrmColumnId
        private Long id;
        @OrmColumn(name = "name")
        private String name;
        public UnsafeEntity() { }
    }

    @OrmEntity(table = "unsupported_entity")
    static final class UnsupportedEntity {
        @OrmColumnId
        private Long id;
        @OrmColumn(name = "payload")
        private Object payload;
        public UnsupportedEntity() { }
    }
}
