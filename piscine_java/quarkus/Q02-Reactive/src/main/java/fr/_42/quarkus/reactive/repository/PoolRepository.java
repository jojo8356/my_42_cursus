package fr._42.quarkus.reactive.repository;

import fr._42.quarkus.reactive.model.Pool;
import fr._42.quarkus.reactive.model.PoolStats;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import io.vertx.mutiny.sqlclient.Row;
import io.vertx.mutiny.sqlclient.RowSet;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class PoolRepository {
    private final PgPool client;

    @Inject
    public PoolRepository(PgPool client) {
        this.client = client;
    }

    public Uni<List<Pool>> findAll(String city, Boolean open, Integer minimumCapacity) {
        StringBuilder sql = new StringBuilder("SELECT " + columns()
                + " FROM pool WHERE deleted_at IS NULL");
        List<Object> parameters = new ArrayList<>();
        if (city != null && !city.isBlank()) {
            parameters.add(city.trim());
            sql.append(" AND LOWER(city) = LOWER($").append(parameters.size()).append(')');
        }
        if (open != null) {
            parameters.add(open);
            sql.append(" AND open = $").append(parameters.size());
        }
        if (minimumCapacity != null) {
            parameters.add(minimumCapacity);
            sql.append(" AND capacity >= $").append(parameters.size());
        }
        sql.append(" ORDER BY id");
        if (parameters.isEmpty()) {
            return client.query(sql.toString()).execute().map(PoolRepository::toList);
        }
        // Mutiny's Tuple.of(Object) overload would bind the whole Object[] as one value.
        Tuple tuple = Tuple.tuple();
        for (Object parameter : parameters) {
            tuple.addValue(parameter);
        }
        return client.preparedQuery(sql.toString())
                .execute(tuple)
                .map(PoolRepository::toList);
    }

    public Uni<Pool> findById(int id) {
        return client.preparedQuery("SELECT " + columns()
                        + " FROM pool WHERE id = $1 AND deleted_at IS NULL")
                .execute(Tuple.of(id))
                .map(rows -> rows.iterator().hasNext() ? fromRow(rows.iterator().next()) : null);
    }

    public Uni<Boolean> existsByNameAndCity(String name, String city) {
        return client.preparedQuery("SELECT 1 FROM pool WHERE LOWER(name) = LOWER($1) "
                        + "AND LOWER(city) = LOWER($2) AND deleted_at IS NULL")
                .execute(Tuple.of(name, city))
                .map(rows -> rows.iterator().hasNext());
    }

    public Uni<Boolean> existsByNameAndCityExceptId(String name, String city, int id) {
        return client.preparedQuery("SELECT 1 FROM pool WHERE LOWER(name) = LOWER($1) "
                        + "AND LOWER(city) = LOWER($2) AND id <> $3 AND deleted_at IS NULL")
                .execute(Tuple.of(name, city, id))
                .map(rows -> rows.iterator().hasNext());
    }

    public Uni<Pool> create(Pool pool) {
        return client.preparedQuery("INSERT INTO pool (name, city, capacity, open) "
                        + "VALUES ($1, $2, $3, COALESCE($4, TRUE)) RETURNING " + columns())
                .execute(Tuple.of(pool.name, pool.city, pool.capacity, pool.open))
                .map(rows -> fromRow(rows.iterator().next()));
    }

    public Uni<Boolean> update(int id, Pool pool) {
        return client.preparedQuery("UPDATE pool SET name = $1, city = $2, capacity = $3, "
                        + "open = COALESCE($4, open) WHERE id = $5 AND deleted_at IS NULL "
                        + "AND $3 >= booked")
                .execute(Tuple.of(pool.name, pool.city, pool.capacity, pool.open, id))
                .map(rows -> rows.rowCount() > 0);
    }

    public Uni<Boolean> softDelete(int id) {
        return client.preparedQuery("UPDATE pool SET deleted_at = CURRENT_TIMESTAMP "
                        + "WHERE id = $1 AND deleted_at IS NULL")
                .execute(Tuple.of(id))
                .map(rows -> rows.rowCount() > 0);
    }

    public Uni<Long> countActive() {
        return client.query("SELECT COUNT(*) AS total FROM pool WHERE deleted_at IS NULL")
                .execute().map(rows -> rows.iterator().next().getLong("total"));
    }

    public Uni<Long> countOpen() {
        return client.query("SELECT COUNT(*) AS total FROM pool "
                        + "WHERE deleted_at IS NULL AND open = TRUE")
                .execute().map(rows -> rows.iterator().next().getLong("total"));
    }

    public Uni<Double> averageCapacity() {
        return client.query("SELECT COALESCE(AVG(capacity)::DOUBLE PRECISION, "
                        + "0::DOUBLE PRECISION) AS average FROM pool WHERE deleted_at IS NULL")
                .execute().map(rows -> rows.iterator().next().getDouble("average"));
    }

    private static String columns() {
        return "id, name, city, capacity, open, booked, owner";
    }

    private static List<Pool> toList(RowSet<Row> rows) {
        List<Pool> pools = new ArrayList<>();
        for (Row row : rows) pools.add(fromRow(row));
        return List.copyOf(pools);
    }

    public static Pool fromRow(Row row) {
        return new Pool(row.getInteger("id"), row.getString("name"), row.getString("city"),
                row.getInteger("capacity"), row.getBoolean("open"),
                row.getInteger("booked"), row.getString("owner"));
    }
}
