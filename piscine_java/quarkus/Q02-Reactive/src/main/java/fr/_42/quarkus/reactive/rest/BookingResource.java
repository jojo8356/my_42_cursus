package fr._42.quarkus.reactive.rest;

import fr._42.quarkus.reactive.service.BookingService;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/bookings")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class BookingResource {
    @Inject
    BookingService service;

    @DELETE
    @Path("/{id}")
    public Uni<Response> delete(@PathParam("id") int bookingId) {
        return service.delete(bookingId).onItem().transform(ignored -> Response.noContent().build());
    }
}
