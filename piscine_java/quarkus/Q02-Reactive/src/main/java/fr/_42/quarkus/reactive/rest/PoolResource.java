package fr._42.quarkus.reactive.rest;

import fr._42.quarkus.reactive.model.Pool;
import fr._42.quarkus.reactive.service.PoolService;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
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
import java.util.List;

@Path("/pools")
@Produces(MediaType.APPLICATION_JSON)
public class PoolResource {
    @Inject
    PoolService service;

    @GET
    public Uni<List<Pool>> list(@QueryParam("city") String city,
                                @QueryParam("open") Boolean open,
                                @QueryParam("minCapacity") Integer minimumCapacity) {
        return service.list(city, open, minimumCapacity);
    }

    @GET
    @Path("/{id}")
    public Uni<Pool> get(@PathParam("id") int id) {
        return service.get(id);
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Uni<Response> create(Pool pool) {
        return service.create(pool).onItem().transform(saved ->
                Response.created(URI.create("/pools/" + saved.id)).entity(saved).build());
    }

    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public Uni<Boolean> update(@PathParam("id") int id, Pool pool) {
        return service.update(id, pool);
    }

    @DELETE
    @Path("/{id}")
    public Uni<Response> delete(@PathParam("id") int id) {
        return service.delete(id).onItem().transform(ignored -> Response.noContent().build());
    }

    @POST
    @Path("/{id}/clone")
    public Uni<Response> clonePool(@PathParam("id") int id) {
        return service.clonePool(id).onItem().transform(copy ->
                Response.created(URI.create("/pools/" + copy.id)).entity(copy).build());
    }

}
