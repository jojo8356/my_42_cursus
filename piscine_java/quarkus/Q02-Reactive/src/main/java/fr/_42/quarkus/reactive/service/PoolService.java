package fr._42.quarkus.reactive.service;

import fr._42.quarkus.reactive.model.Pool;
import fr._42.quarkus.reactive.model.PoolStats;
import fr._42.quarkus.reactive.repository.PoolRepository;
import io.smallrye.mutiny.Uni;
import io.vertx.pgclient.PgException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@ApplicationScoped
public class PoolService {
    private final PoolRepository repository;

    @Inject
    public PoolService(PoolRepository repository) {
        this.repository = Objects.requireNonNull(repository, "Pool repository is required");
    }

    public Uni<List<Pool>> list(String city, Boolean open, Integer minimumCapacity) {
        if (minimumCapacity != null && minimumCapacity < 0) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "pool.capacity.invalid", "minCapacity cannot be negative"));
        }
        return repository.findAll(city, open, minimumCapacity);
    }

    public Uni<Pool> get(int id) {
        if (id < 1) {
            return Uni.createFrom().failure(new BusinessException(404,
                    "pool.not_found", "Pool " + id + " was not found"));
        }
        return repository.findById(id).onItem().transformToUni(pool -> pool == null
                ? Uni.createFrom().<Pool>failure(new BusinessException(404,
                        "pool.not_found", "Pool " + id + " was not found"))
                : Uni.createFrom().item(pool));
    }

    public Uni<Pool> create(Pool incoming) {
        return validated(incoming)
                .onItem().transformToUni(pool -> repository.existsByNameAndCity(
                                pool.name, pool.city)
                        .onItem().transformToUni(exists -> exists
                                ? Uni.createFrom().<Pool>failure(new BusinessException(409,
                                        "pool.duplicate", "A pool with this name and city exists"))
                                : repository.create(pool))
                        .onFailure(PgException.class).transform(PoolService::mapUniqueViolation));
    }

    public Uni<Boolean> update(int id, Pool incoming) {
        if (id < 1) {
            return Uni.createFrom().failure(new BusinessException(404,
                    "pool.not_found", "Pool " + id + " was not found"));
        }
        return get(id).onItem().transformToUni(ignored -> updateValidated(id, incoming));
    }

    private Uni<Boolean> updateValidated(int id, Pool incoming) {
        return validated(incoming)
                .onItem().transformToUni(pool -> repository.existsByNameAndCityExceptId(
                                pool.name, pool.city, id)
                        .onItem().transformToUni(duplicate -> {
                            if (duplicate) {
                                return Uni.createFrom().<Boolean>failure(new BusinessException(409,
                                        "pool.duplicate", "A pool with this name and city exists"));
                            }
                            return repository.update(id, pool)
                                    .onItem().transformToUni(updated -> {
                                        if (updated) return Uni.createFrom().item(Boolean.TRUE);
                                        return repository.findById(id).onItem().transformToUni(current -> {
                                            if (current == null) {
                                                return Uni.createFrom().<Boolean>failure(
                                                        new BusinessException(404, "pool.not_found",
                                                                "Pool " + id + " was not found"));
                                            }
                                            return Uni.createFrom().<Boolean>failure(
                                                    new BusinessException(409,
                                                            "pool.capacity.below_booked",
                                                            "capacity cannot be lower than current bookings"));
                                        });
                                    });
                        }))
                .onFailure(PgException.class).transform(PoolService::mapUniqueViolation);
    }

    public Uni<Void> delete(int id) {
        if (id < 1) {
            return Uni.createFrom().failure(new BusinessException(404,
                    "pool.not_found", "Pool " + id + " was not found"));
        }
        return repository.softDelete(id).onItem().transformToUni(deleted -> deleted
                ? Uni.createFrom().voidItem()
                : Uni.createFrom().<Void>failure(new BusinessException(404,
                        "pool.not_found", "Pool " + id + " was not found")));
    }

    public Uni<Pool> clonePool(int id) {
        return get(id).onItem().transformToUni(pool -> create(new Pool(null,
                pool.name + " (copia)", pool.city, pool.capacity, pool.open, 0, pool.owner)));
    }

    public Uni<PoolStats> stats() {
        return Uni.combine().all().unis(repository.countActive(), repository.countOpen(),
                        repository.averageCapacity())
                .asTuple()
                .onItem().transform(tuple -> new PoolStats(tuple.getItem1(),
                        tuple.getItem2(), tuple.getItem3()));
    }

    public static String upperName(Pool pool) {
        return pool.name.toUpperCase(Locale.ROOT);
    }

    private static Throwable mapUniqueViolation(Throwable error) {
        if (error instanceof PgException pgError && "23505".equals(pgError.getCode())) {
            return new BusinessException(409, "pool.duplicate",
                    "A pool with this name and city exists");
        }
        return error;
    }

    private static Uni<Pool> validated(Pool incoming) {
        return Uni.createFrom().item(Boolean.TRUE)
                .onItem().transform(ignored -> normalizeAndValidate(incoming));
    }

    private static Pool normalizeAndValidate(Pool pool) {
        if (pool == null) {
            throw new BusinessException(400, "pool.required", "pool body is required");
        }
        if (pool.name == null || pool.name.isBlank() || pool.city == null || pool.city.isBlank()) {
            throw new BusinessException(400, "pool.required", "name and city are required");
        }
        int capacity = pool.capacity == null ? 0 : pool.capacity;
        if (capacity < 0) {
            throw new BusinessException(400, "pool.capacity.invalid",
                    "capacity cannot be negative");
        }
        return new Pool(pool.id, pool.name.trim(), pool.city.trim(), capacity,
                pool.open, pool.booked, pool.owner);
    }
}
