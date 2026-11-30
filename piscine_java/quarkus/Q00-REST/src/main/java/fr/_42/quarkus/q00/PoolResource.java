package fr._42.quarkus.q00;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

@Path("/pools")
@ApplicationScoped
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PoolResource {
    private final ConcurrentMap<Integer, Pool> pools = new ConcurrentHashMap<>();
    private final AtomicInteger sequence = new AtomicInteger();

    @GET
    public List<Pool> list(@QueryParam("city") String city) {
        return pools.values().stream()
                .filter(pool -> city == null || city.isBlank()
                        || city.equalsIgnoreCase(pool.city))
                .sorted(Comparator.comparing(pool -> pool.id))
                .toList();
    }

    @GET
    @Path("/{id}")
    public Response get(@PathParam("id") int id) {
        Pool pool = pools.get(id);
        return pool == null ? Response.status(Response.Status.NOT_FOUND).build()
                : Response.ok(pool).build();
    }

    @POST
    public Response create(Pool incoming) {
        if (!isValid(incoming)) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("name and city are required").type(MediaType.TEXT_PLAIN).build();
        }
        Pool saved = new Pool(sequence.incrementAndGet(), incoming.name.trim(),
                incoming.city.trim());
        pools.put(saved.id, saved);
        return Response.created(URI.create("/pools/" + saved.id)).entity(saved).build();
    }

    @PUT
    @Path("/{id}")
    public Response update(@PathParam("id") int id, Pool incoming) {
        if (id < 1 || !isValid(incoming)) {
            return Response.status(Response.Status.BAD_REQUEST).build();
        }
        Pool updated = new Pool(id, incoming.name.trim(), incoming.city.trim());
        Pool existing = pools.computeIfPresent(id, (key, current) -> updated);
        return existing == null ? Response.status(Response.Status.NOT_FOUND).build()
                : Response.ok(updated).build();
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") int id) {
        return pools.remove(id) == null ? Response.status(Response.Status.NOT_FOUND).build()
                : Response.noContent().build();
    }

    private static boolean isValid(Pool pool) {
        return pool != null && pool.name != null && !pool.name.isBlank()
                && pool.city != null && !pool.city.isBlank();
    }
}
