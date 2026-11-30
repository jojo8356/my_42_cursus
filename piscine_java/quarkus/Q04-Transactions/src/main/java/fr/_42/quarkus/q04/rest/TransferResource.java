package fr._42.quarkus.q04.rest;

import fr._42.quarkus.q04.model.Transfer;
import fr._42.quarkus.q04.model.TransferRequest;
import fr._42.quarkus.q04.service.TransferService;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URI;

@Path("/transfers")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TransferResource {
    @Inject
    TransferService service;

    @POST
    public Uni<Response> create(TransferRequest request) {
        return service.transfer(request).onItem().transform((Transfer transfer) ->
                Response.created(URI.create("/transfers/" + transfer.id()))
                        .entity(transfer).build());
    }
}
