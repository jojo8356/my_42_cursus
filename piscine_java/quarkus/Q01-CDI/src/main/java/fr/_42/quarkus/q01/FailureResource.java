package fr._42.quarkus.q01;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;

@Path("/fail")
public class FailureResource {
    @GET
    public String fail() {
        throw new CustomException("example.failure", "This request was rejected");
    }
}
