package fr._42.quarkus.q03;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

public class ExceptionMappers {
    @ServerExceptionMapper
    public Response map(LabException error) {
        return Response.status(error.status())
                .entity(new ErrorResponse(error.code(), error.getMessage()))
                .type(MediaType.APPLICATION_JSON).build();
    }
}
