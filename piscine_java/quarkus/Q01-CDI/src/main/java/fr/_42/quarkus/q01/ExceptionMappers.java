package fr._42.quarkus.q01;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

public class ExceptionMappers {
    @ServerExceptionMapper
    public Response map(CustomException error) {
        return Response.status(Response.Status.BAD_REQUEST)
                .entity(new ErrorResponse(error.code(), error.getMessage()))
                .type(MediaType.APPLICATION_JSON).build();
    }

    @ServerExceptionMapper
    public Response map(NotFoundBusinessException error) {
        return Response.status(Response.Status.NOT_FOUND)
                .entity(new ErrorResponse("error.not_found", error.getMessage()))
                .type(MediaType.APPLICATION_JSON).build();
    }
}
