package fr._42.quarkus.q00;

import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

@Path("/greet")
@Produces(MediaType.TEXT_PLAIN)
public class GreetResource {
    @GET
    @Path("/{name}")
    public String greetPath(@PathParam("name") String name) {
        return "ciao " + name;
    }

    @GET
    public String greetQuery(@QueryParam("name") @DefaultValue("mondo") String name,
                             @QueryParam("lang") @DefaultValue("it") String language) {
        return "en".equalsIgnoreCase(language) ? "hello " + name : "ciao " + name;
    }
}
