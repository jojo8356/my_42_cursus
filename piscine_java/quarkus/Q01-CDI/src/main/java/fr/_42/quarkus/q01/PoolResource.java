package fr._42.quarkus.q01;

import jakarta.enterprise.context.ApplicationScoped;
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
@ApplicationScoped
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PoolResource {
    @Inject
    PoolService service;

    @GET
    public List<Pool> list(@QueryParam("city") String city) {
        return service.list(city);
    }

    @GET
    @Path("/{id}")
    public Pool get(@PathParam("id") int id) {
        return service.get(id);
    }

    @POST
    public Response create(Pool pool) {
        Pool saved = service.create(pool);
        return Response.created(URI.create("/pools/" + saved.id)).entity(saved).build();
    }

    @PUT
    @Path("/{id}")
    public Pool update(@PathParam("id") int id, Pool pool) {
        return service.update(id, pool);
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") int id) {
        service.delete(id);
        return Response.noContent().build();
    }
}
