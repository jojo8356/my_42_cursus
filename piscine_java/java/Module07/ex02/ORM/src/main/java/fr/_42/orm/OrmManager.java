package fr._42.orm;

import fr._42.annotations.OrmColumn;
import fr._42.annotations.OrmColumnId;
import fr._42.annotations.OrmEntity;
import fr._42.exceptions.EntityNotFoundException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import javax.sql.DataSource;

public final class OrmManager {
    private static final Pattern SQL_IDENTIFIER = Pattern.compile("[A-Za-z][A-Za-z0-9_]*");
    private final DataSource dataSource;
    private final Map<Class<?>, EntityMetadata> entities = new HashMap<>();

    public OrmManager(DataSource dataSource, Class<?>... entityTypes) {
        this.dataSource = Objects.requireNonNull(dataSource, "DataSource is required");
        if (entityTypes == null || entityTypes.length == 0) {
            throw new IllegalArgumentException("At least one @OrmEntity type is required");
        }
        for (Class<?> type : entityTypes) {
            EntityMetadata metadata = inspect(type);
            if (entities.putIfAbsent(type, metadata) != null) {
                throw new IllegalArgumentException("Duplicate entity type: " + type.getName());
            }
        }
        initializeTables();
    }

    public void save(Object entity) {
        Objects.requireNonNull(entity, "Entity must not be null");
        EntityMetadata metadata = metadataFor(entity.getClass());
        String columnNames = joinColumnNames(metadata.columns);
        String placeholders = String.join(", ",
                java.util.Collections.nCopies(metadata.columns.size(), "?"));
        String sql = metadata.columns.isEmpty()
                ? "INSERT INTO " + metadata.table + " DEFAULT VALUES"
                : "INSERT INTO " + metadata.table + " (" + columnNames
                + ") VALUES (" + placeholders + ")";
        logSql(sql);
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql,
                     Statement.RETURN_GENERATED_KEYS)) {
            for (int index = 0; index < metadata.columns.size(); index++) {
                bindField(statement, index + 1, entity, metadata.columns.get(index));
            }
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Insert did not create exactly one row");
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Database did not return a generated id");
                }
                metadata.idField.set(entity, keys.getLong(1));
            }
        } catch (SQLException | IllegalAccessException error) {
            throw new OrmException("Could not save " + metadata.type.getSimpleName(), error);
        }
    }

    public void update(Object entity) {
        Objects.requireNonNull(entity, "Entity must not be null");
        EntityMetadata metadata = metadataFor(entity.getClass());
        Long id = readId(metadata, entity);
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("A persisted entity id is required");
        }
        if (metadata.columns.isEmpty()) {
            throw new IllegalArgumentException("Entity has no mapped columns to update");
        }
        StringBuilder assignments = new StringBuilder();
        for (ColumnMetadata column : metadata.columns) {
            if (assignments.length() > 0) {
                assignments.append(", ");
            }
            assignments.append(column.name).append(" = ?");
        }
        String sql = "UPDATE " + metadata.table + " SET " + assignments
                + " WHERE id = ?";
        logSql(sql);
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < metadata.columns.size(); index++) {
                bindField(statement, index + 1, entity, metadata.columns.get(index));
            }
            statement.setLong(metadata.columns.size() + 1, id);
            if (statement.executeUpdate() == 0) {
                throw new EntityNotFoundException(metadata.type, id);
            }
        } catch (SQLException | IllegalAccessException error) {
            throw new OrmException("Could not update " + metadata.type.getSimpleName(), error);
        }
    }

    public <T> T findById(Long id, Class<T> type) {
        if (id == null || id <= 0) {
            return null;
        }
        EntityMetadata metadata = metadataFor(type);
        String columns = metadata.columns.isEmpty() ? "id"
                : "id, " + joinColumnNames(metadata.columns);
        String sql = "SELECT " + columns + " FROM " + metadata.table + " WHERE id = ?";
        logSql(sql);
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                Constructor<T> constructor = type.getDeclaredConstructor();
                constructor.setAccessible(true);
                T entity = constructor.newInstance();
                metadata.idField.set(entity, result.getLong("id"));
                for (ColumnMetadata column : metadata.columns) {
                    Object value = readColumn(result, column);
                    column.field.set(entity, value);
                }
                return entity;
            }
        } catch (SQLException | ReflectiveOperationException error) {
            throw new OrmException("Could not find " + type.getSimpleName() + " " + id, error);
        }
    }

    private void initializeTables() {
        for (EntityMetadata metadata : entities.values()) {
            executeDdl("DROP TABLE IF EXISTS " + metadata.table);
            StringBuilder sql = new StringBuilder("CREATE TABLE ")
                    .append(metadata.table)
                    .append(" (id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY");
            for (ColumnMetadata column : metadata.columns) {
                sql.append(", ").append(column.name).append(' ')
                        .append(column.sqlType);
            }
            sql.append(')');
            executeDdl(sql.toString());
        }
    }

    private void executeDdl(String sql) {
        logSql(sql);
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException error) {
            throw new OrmException("Could not execute ORM initialization SQL", error);
        }
    }

    private static EntityMetadata inspect(Class<?> type) {
        Objects.requireNonNull(type, "Entity type must not be null");
        OrmEntity entity = type.getAnnotation(OrmEntity.class);
        if (entity == null) {
            throw new IllegalArgumentException(type.getName() + " is missing @OrmEntity");
        }
        String table = validateIdentifier(entity.table(), "table");
        Field idField = null;
        List<ColumnMetadata> columns = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (Field field : type.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(field.getModifiers())
                    || java.lang.reflect.Modifier.isTransient(field.getModifiers())) {
                continue;
            }
            boolean id = field.isAnnotationPresent(OrmColumnId.class);
            OrmColumn column = field.getAnnotation(OrmColumn.class);
            if (id && column != null) {
                throw new IllegalArgumentException("Id field cannot also be a regular column: "
                        + field.getName());
            }
            if (id) {
                if (idField != null || (field.getType() != Long.class
                        && field.getType() != long.class)) {
                    throw new IllegalArgumentException("Entity must have one Long id field");
                }
                idField = field;
                idField.setAccessible(true);
            } else if (column != null) {
                String name = validateIdentifier(column.name(), "column");
                if (!names.add(name)) {
                    throw new IllegalArgumentException("Duplicate ORM column: " + name);
                }
                String sqlType = sqlType(field.getType(), column.length());
                field.setAccessible(true);
                columns.add(new ColumnMetadata(field, name, sqlType, sqlTypeCode(field.getType())));
            }
        }
        if (idField == null) {
            throw new IllegalArgumentException(type.getName() + " has no @OrmColumnId field");
        }
        try {
            type.getDeclaredConstructor();
        } catch (NoSuchMethodException error) {
            throw new IllegalArgumentException("Entity needs an empty constructor: "
                    + type.getName(), error);
        }
        return new EntityMetadata(type, table, idField, List.copyOf(columns));
    }

    private static String validateIdentifier(String value, String kind) {
        if (value == null || !SQL_IDENTIFIER.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid SQL " + kind + " identifier: " + value);
        }
        return value;
    }

    private static String sqlType(Class<?> type, int length) {
        if (type == String.class) {
            if (length < 1 || length > 10000) {
                throw new IllegalArgumentException("String column length must be 1..10000");
            }
            return "VARCHAR(" + length + ")";
        }
        if (type == Integer.class || type == int.class) {
            return "INTEGER";
        }
        if (type == Double.class || type == double.class) {
            return "DOUBLE";
        }
        if (type == Boolean.class || type == boolean.class) {
            return "BOOLEAN";
        }
        if (type == Long.class || type == long.class) {
            return "BIGINT";
        }
        throw new IllegalArgumentException("Unsupported ORM field type: " + type.getName());
    }

    private static int sqlTypeCode(Class<?> type) {
        if (type == String.class) return Types.VARCHAR;
        if (type == Integer.class || type == int.class) return Types.INTEGER;
        if (type == Double.class || type == double.class) return Types.DOUBLE;
        if (type == Boolean.class || type == boolean.class) return Types.BOOLEAN;
        if (type == Long.class || type == long.class) return Types.BIGINT;
        throw new IllegalArgumentException("Unsupported ORM field type: " + type.getName());
    }

    private static String joinColumnNames(List<ColumnMetadata> columns) {
        StringBuilder result = new StringBuilder();
        for (ColumnMetadata column : columns) {
            if (result.length() > 0) {
                result.append(", ");
            }
            result.append(column.name);
        }
        return result.toString();
    }

    private static void bindField(PreparedStatement statement, int index, Object entity,
                                  ColumnMetadata column)
            throws IllegalAccessException, SQLException {
        Object value = column.field.get(entity);
        if (value == null) {
            statement.setNull(index, column.sqlTypeCode);
        } else {
            statement.setObject(index, value);
        }
    }

    private static Object readColumn(ResultSet result, ColumnMetadata column)
            throws SQLException {
        Object value = result.getObject(column.name);
        if (value == null) {
            return null;
        }
        Class<?> type = column.field.getType();
        if (type == Integer.class || type == int.class) {
            return ((Number) value).intValue();
        }
        if (type == Long.class || type == long.class) {
            return ((Number) value).longValue();
        }
        if (type == Double.class || type == double.class) {
            return ((Number) value).doubleValue();
        }
        return value;
    }

    private static Long readId(EntityMetadata metadata, Object entity) {
        try {
            Object value = metadata.idField.get(entity);
            return value == null ? null : ((Number) value).longValue();
        } catch (IllegalAccessException error) {
            throw new OrmException("Could not read entity id", error);
        }
    }

    private EntityMetadata metadataFor(Class<?> type) {
        EntityMetadata metadata = entities.get(type);
        if (metadata == null) {
            throw new IllegalArgumentException("Entity type was not registered: "
                    + type.getName());
        }
        return metadata;
    }

    private static void logSql(String sql) {
        System.out.println(sql + ";");
    }

    private static final class EntityMetadata {
        private final Class<?> type;
        private final String table;
        private final Field idField;
        private final List<ColumnMetadata> columns;

        private EntityMetadata(Class<?> type, String table, Field idField,
                               List<ColumnMetadata> columns) {
            this.type = type;
            this.table = table;
            this.idField = idField;
            this.columns = columns;
        }
    }

    private static final class ColumnMetadata {
        private final Field field;
        private final String name;
        private final String sqlType;
        private final int sqlTypeCode;

        private ColumnMetadata(Field field, String name, String sqlType, int sqlTypeCode) {
            this.field = field;
            this.name = name;
            this.sqlType = sqlType;
            this.sqlTypeCode = sqlTypeCode;
        }
    }
}
