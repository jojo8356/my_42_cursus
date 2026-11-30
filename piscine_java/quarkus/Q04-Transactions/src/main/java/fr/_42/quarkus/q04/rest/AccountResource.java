package fr._42.quarkus.q04.rest;

import fr._42.quarkus.q04.model.Account;
import fr._42.quarkus.q04.model.AccountRequest;
import fr._42.quarkus.q04.service.AccountService;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.net.URI;

@Path("/accounts")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AccountResource {
    @Inject
    AccountService service;

    @POST
    public Uni<Response> create(AccountRequest request) {
        return service.create(request).onItem().transform(account ->
                Response.created(URI.create("/accounts/" + account.id()))
                        .entity(account).build());
    }

    @GET
    @Path("/{id}")
    public Uni<Account> get(@PathParam("id") int id) {
        return service.findById(id);
    }
}
