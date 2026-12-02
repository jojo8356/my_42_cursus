package fr._42.quarkus.reactive.rest;

import fr._42.quarkus.reactive.model.BookingRequest;
import fr._42.quarkus.reactive.service.BookingService;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URI;

@Path("/pools/{id}/book")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PoolBookingResource {
    @Inject
    BookingService service;

    @POST
    public Uni<Response> book(@PathParam("id") int poolId, BookingRequest request) {
        return service.book(poolId, request).onItem().transform(booking ->
                Response.created(URI.create("/bookings/" + booking.id())).entity(booking).build());
    }
}
