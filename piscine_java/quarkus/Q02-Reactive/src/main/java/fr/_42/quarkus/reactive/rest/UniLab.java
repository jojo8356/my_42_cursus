package fr._42.quarkus.reactive.rest;

import fr._42.quarkus.reactive.service.BusinessException;
import fr._42.quarkus.reactive.service.PoolService;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/lab")
@Produces(MediaType.TEXT_PLAIN)
public class UniLab {
    @Inject
    PoolService pools;

    @GET
    @Path("/map/{id}")
    public Uni<String> upperPoolName(@PathParam("id") int id) {
        return pools.get(id).onItem().transform(PoolService::upperName);
    }

    // A synchronous throw before returning a Uni is mapped by the same REST exception mapper.
    @GET
    @Path("/failure/before")
    public Uni<String> failBeforeChain() {
        throw new BusinessException(400, "lab.failure", "failure before Uni chain");
    }

    // Exceptions thrown inside transform are converted into a failed Uni by Mutiny.
    @GET
    @Path("/failure/map")
    public Uni<String> failInMap() {
        return Uni.createFrom().item("start")
                .onItem().<String>transform(value -> {
                    throw new BusinessException(400, "lab.failure", "failure inside map");
                });
    }

    // transformToUni flattens the failure Uni; the client observes the same mapped error.
    @GET
    @Path("/failure/flat-map")
    public Uni<String> failInFlatMap() {
        return Uni.createFrom().item("start")
                .onItem().transformToUni(value -> Uni.createFrom().<String>failure(
                        new BusinessException(400, "lab.failure", "failure inside flatMap")));
    }

    @GET
    @Path("/recover")
    public Uni<String> recoverWithDefault() {
        return Uni.createFrom().item("start")
                .onItem().<String>transform(value -> {
                    throw new IllegalStateException("lab failure");
                })
                .onFailure().recoverWithItem("default value");
    }

    @GET
    @Path("/transform-failure")
    public Uni<String> transformFailure() {
        return Uni.createFrom().<String>failure(new IllegalStateException("database error"))
                .onFailure().transform(error -> new BusinessException(409,
                        "lab.transformed", "operation could not be completed"));
    }
}
