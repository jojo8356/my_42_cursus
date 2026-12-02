package fr._42.repositories;

import fr._42.models.Product;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;

public final class ProductsRepositoryJdbcImpl implements ProductsRepository {
    private final DataSource dataSource;

    public ProductsRepositoryJdbcImpl(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "DataSource is required");
    }

    @Override
    public List<Product> findAll() {
        String sql = "SELECT id, name, price FROM products ORDER BY id";
        List<Product> products = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                products.add(new Product(result.getLong("id"),
                        result.getString("name"), result.getBigDecimal("price")));
            }
            return products;
        } catch (SQLException error) {
            throw new RepositoryException("Could not list products", error);
        }
    }

    @Override
    public Optional<Product> findById(Long id) {
        if (id == null || id <= 0) {
            return Optional.empty();
        }
        String sql = "SELECT id, name, price FROM products WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(new Product(result.getLong("id"),
                        result.getString("name"), result.getBigDecimal("price")));
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not find product " + id, error);
        }
    }

    @Override
    public void save(Product product) {
        Objects.requireNonNull(product, "Product must not be null");
        if (product.getName() == null || product.getPrice() == null) {
            throw new IllegalArgumentException("Product name and price are required");
        }
        String sql = "INSERT INTO products (name, price) VALUES (?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql,
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, product.getName());
            statement.setBigDecimal(2, product.getPrice());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Insert did not create exactly one row");
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Database did not return a generated id");
                }
                product.setId(keys.getLong(1));
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not save product", error);
        }
    }

    @Override
    public void update(Product product) {
        Objects.requireNonNull(product, "Product must not be null");
        if (product.getId() == null || product.getId() <= 0) {
            throw new IllegalArgumentException("Persisted product id is required");
        }
        String sql = "UPDATE products SET name = ?, price = ? WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, product.getName());
            statement.setBigDecimal(2, product.getPrice());
            statement.setLong(3, product.getId());
            if (statement.executeUpdate() == 0) {
                throw new ProductNotFoundException(product.getId());
            }
        } catch (SQLException error) {
            throw new RepositoryException("Could not update product "
                    + product.getId(), error);
        }
    }

    @Override
    public void delete(Long id) {
        if (id == null || id <= 0) {
            return;
        }
        String sql = "DELETE FROM products WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        } catch (SQLException error) {
            throw new RepositoryException("Could not delete product " + id, error);
        }
    }
}
