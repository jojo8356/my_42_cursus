package fr._42.quarkus.q01;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/math")
@Produces(MediaType.TEXT_PLAIN)
public class MathResource {
    @GET
    @Path("/sum")
    public int sum(@QueryParam("a") int a, @QueryParam("b") int b) {
        return Math.addExact(a, b);
    }

    @GET
    @Path("/div")
    public Response divide(@QueryParam("a") int dividend,
                           @QueryParam("b") int divisor) {
        if (divisor == 0) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("division by zero").build();
        }
        return Response.ok(dividend / divisor).build();
    }
}
