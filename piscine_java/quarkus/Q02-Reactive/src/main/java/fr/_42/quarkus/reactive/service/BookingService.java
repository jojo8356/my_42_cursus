package fr._42.quarkus.reactive.service;

import fr._42.quarkus.reactive.model.Booking;
import fr._42.quarkus.reactive.model.BookingRequest;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import io.vertx.mutiny.sqlclient.Row;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.Objects;

@ApplicationScoped
public class BookingService {
    private final PgPool client;

    @Inject
    public BookingService(PgPool client) {
        this.client = client;
    }

    public Uni<Booking> book(int poolId, BookingRequest request) {
        if (request == null || request.email == null || request.email.isBlank()) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "booking.email.required", "email is required"));
        }
        return client.withTransaction(connection -> connection.preparedQuery(
                                "SELECT id, capacity, booked, open FROM pool "
                                        + "WHERE id = $1 AND deleted_at IS NULL FOR UPDATE")
                        .execute(Tuple.of(poolId))
                        .onItem().transformToUni(pools -> {
                            if (!pools.iterator().hasNext()) {
                                return Uni.createFrom().<Booking>failure(new BusinessException(404,
                                        "pool.not_found", "Pool " + poolId + " was not found"));
                            }
                            Row pool = pools.iterator().next();
                            if (!Boolean.TRUE.equals(pool.getBoolean("open"))) {
                                return Uni.createFrom().<Booking>failure(new BusinessException(409,
                                        "pool.closed", "Bookings are not available for this pool"));
                            }
                            int capacity = Objects.requireNonNullElse(pool.getInteger("capacity"), 0);
                            int booked = Objects.requireNonNullElse(pool.getInteger("booked"), 0);
                            if (booked >= capacity) {
                                return Uni.createFrom().<Booking>failure(new BusinessException(409,
                                        "pool.full", "Pool capacity has been reached"));
                            }
                            return connection.preparedQuery("INSERT INTO booking (pool_id, email) "
                                            + "VALUES ($1, $2) RETURNING id, pool_id, email, created_at")
                                    .execute(Tuple.of(poolId, request.email.trim()))
                                    .onItem().transformToUni(bookings -> {
                                        if (!bookings.iterator().hasNext()) {
                                            return Uni.createFrom().<Booking>failure(
                                                    new IllegalStateException("Booking insert returned no row"));
                                        }
                                        Booking booking = fromRow(bookings.iterator().next());
                                        return connection.preparedQuery("UPDATE pool "
                                                        + "SET booked = booked + 1 WHERE id = $1")
                                                .execute(Tuple.of(poolId))
                                                .onItem().transformToUni(updated -> updated.rowCount() == 1
                                                        ? Uni.createFrom().item(booking)
                                                        : Uni.createFrom().<Booking>failure(
                                                                new BusinessException(404,
                                                                        "pool.not_found",
                                                                        "Pool " + poolId + " was not found")));
                                    });
                        }));
    }

    public Uni<Void> delete(int bookingId) {
        if (bookingId < 1) {
            return Uni.createFrom().failure(new BusinessException(404,
                    "booking.not_found", "Booking was not found"));
        }
        return client.withTransaction(connection -> connection.preparedQuery(
                                "DELETE FROM booking WHERE id = $1 RETURNING pool_id")
                        .execute(Tuple.of(bookingId))
                        .onItem().transformToUni(deleted -> {
                            if (!deleted.iterator().hasNext()) {
                                return Uni.createFrom().<Void>failure(new BusinessException(404,
                                        "booking.not_found", "Booking " + bookingId + " was not found"));
                            }
                            int poolId = deleted.iterator().next().getInteger("pool_id");
                            return connection.preparedQuery("UPDATE pool SET booked = "
                                            + "GREATEST(booked - 1, 0) WHERE id = $1")
                                    .execute(Tuple.of(poolId))
                                    .onItem().transformToUni(updated -> updated.rowCount() == 1
                                            ? Uni.createFrom().voidItem()
                                            : Uni.createFrom().<Void>failure(new BusinessException(404,
                                                    "pool.not_found", "Pool " + poolId + " was not found")));
                        }));
    }

    private static Booking fromRow(Row row) {
        Object createdAt = row.getValue("created_at");
        return new Booking(row.getInteger("id"), row.getInteger("pool_id"),
                row.getString("email"), createdAt == null ? null : createdAt.toString());
    }
}
