package fr._42.repositories;

import fr._42.models.Product;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductsRepositoryJdbcImplTest {
    private EmbeddedDatabase database;
    private ProductsRepository repository;
    private final List<Product> expected = List.of(
            new Product(1L, "Product 1", new BigDecimal("1299.99")),
            new Product(2L, "Product 2", new BigDecimal("89.50")),
            new Product(3L, "Product 3", new BigDecimal("34.99")),
            new Product(4L, "Product 4", new BigDecimal("249.99")),
            new Product(5L, "Product 5", new BigDecimal("49.95")));

    @BeforeEach
    void setUp() {
        database = EmbeddedDataSourceFactory.create();
        repository = new ProductsRepositoryJdbcImpl(database);
    }

    @AfterEach
    void tearDown() {
        database.shutdown();
    }

    @Test
    void findAllReturnsEverySeedRowInStableOrder() {
        assertEquals(expected, repository.findAll());
    }

    @Test
    void findByIdDistinguishesPresentMissingAndInvalidIds() {
        assertEquals(Optional.of(expected.get(0)), repository.findById(1L));
        assertEquals(Optional.empty(), repository.findById(999L));
        assertEquals(Optional.empty(), repository.findById(null));
        assertEquals(Optional.empty(), repository.findById(0L));
    }

    @Test
    void saveUsesGeneratedIdAndPersistsParameterizedText() {
        Product product = new Product(null, "O'Reilly; DROP TABLE products;--",
                new BigDecimal("12.34"));
        repository.save(product);
        assertNotNull(product.getId());
        assertEquals(Optional.of(product), repository.findById(product.getId()));
        assertEquals(6, repository.findAll().size());
    }

    @Test
    void updatePersistsAllFieldsAndMissingIdIsReported() {
        Product changed = new Product(1L, "Updated", new BigDecimal("1399.00"));
        repository.update(changed);
        assertEquals(Optional.of(changed), repository.findById(1L));
        assertThrows(ProductNotFoundException.class,
                () -> repository.update(new Product(999L, "missing",
                        new BigDecimal("1.00"))));
    }

    @Test
    void deleteIsVerifiedByReloadAndRowCount() throws Exception {
        repository.delete(1L);
        assertFalse(repository.findById(1L).isPresent());
        assertEquals(4, repository.findAll().size());
        repository.delete(999L);
        assertEquals(4, repository.findAll().size());
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM products")) {
            assertTrue(result.next());
            assertEquals(4, result.getInt(1));
        }
    }
}
