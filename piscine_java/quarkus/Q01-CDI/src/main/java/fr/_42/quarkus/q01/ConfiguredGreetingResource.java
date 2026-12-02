package fr._42.quarkus.q01;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/greet-config")
@Produces(MediaType.TEXT_PLAIN)
public class ConfiguredGreetingResource {
    @Inject
    GreetingConfig greetingConfig;

    @GET
    public String greeting() {
        return greetingConfig.value();
    }
}
