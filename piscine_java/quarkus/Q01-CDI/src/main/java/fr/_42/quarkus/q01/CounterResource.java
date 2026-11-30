package fr._42.quarkus.q01;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/counter")
@ApplicationScoped
@Produces(MediaType.TEXT_PLAIN)
public class CounterResource {
    @Inject ApplicationCounterService applicationCounter;
    @Inject RequestCounterService requestCounter;
    @Inject DependentCounterService dependentCounter;

    @GET
    @Path("/{scope}")
    public int next(@PathParam("scope") String scope) {
        return switch (scope) {
            case "application" -> applicationCounter.next();
            case "request" -> requestCounter.next();
            case "dependent" -> dependentCounter.next();
            default -> throw new CustomException("counter.scope", "Unknown counter scope");
        };
    }
}
