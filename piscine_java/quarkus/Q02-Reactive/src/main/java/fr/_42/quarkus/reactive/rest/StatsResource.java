package fr._42.quarkus.reactive.rest;

import fr._42.quarkus.reactive.model.PoolStats;
import fr._42.quarkus.reactive.service.PoolService;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/stats")
@Produces(MediaType.APPLICATION_JSON)
public class StatsResource {
    @Inject
    PoolService pools;

    @GET
    public Uni<PoolStats> stats() {
        return pools.stats();
    }
}
