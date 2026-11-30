package fr._42.quarkus.q01;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

@ApplicationScoped
public class PoolService {
    private final ConcurrentMap<Integer, Pool> pools = new ConcurrentHashMap<>();
    private final AtomicInteger sequence = new AtomicInteger();

    public List<Pool> list(String city) {
        return pools.values().stream()
                .filter(pool -> city == null || city.isBlank()
                        || city.equalsIgnoreCase(pool.city))
                .sorted(Comparator.comparing(pool -> pool.id))
                .toList();
    }

    public Pool get(int id) {
        Pool pool = pools.get(id);
        if (pool == null) throw new NotFoundBusinessException("Pool " + id + " was not found");
        return pool;
    }

    public Pool create(Pool incoming) {
        if (!valid(incoming)) {
            throw new CustomException("pool.invalid", "name and city are required");
        }
        Pool saved = new Pool(sequence.incrementAndGet(), incoming.name.trim(),
                incoming.city.trim());
        pools.put(saved.id, saved);
        return saved;
    }

    public Pool update(int id, Pool incoming) {
        if (!valid(incoming)) {
            throw new CustomException("pool.invalid", "name and city are required");
        }
        Pool updated = new Pool(id, incoming.name.trim(), incoming.city.trim());
        Pool result = pools.computeIfPresent(id, (key, old) -> updated);
        if (result == null) throw new NotFoundBusinessException("Pool " + id + " was not found");
        return result;
    }

    public void delete(int id) {
        if (pools.remove(id) == null) {
            throw new NotFoundBusinessException("Pool " + id + " was not found");
        }
    }

    private static boolean valid(Pool pool) {
        return pool != null && pool.name != null && !pool.name.isBlank()
                && pool.city != null && !pool.city.isBlank();
    }
}
