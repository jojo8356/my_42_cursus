package fr._42.quarkus.q01;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/validate")
@Consumes(MediaType.TEXT_PLAIN)
@Produces(MediaType.TEXT_PLAIN)
public class EmailValidationResource {
    @Inject
    EmailValidator validator;

    @POST
    public boolean validate(String email) {
        return validator.verifyEmailAddress(email);
    }
}
