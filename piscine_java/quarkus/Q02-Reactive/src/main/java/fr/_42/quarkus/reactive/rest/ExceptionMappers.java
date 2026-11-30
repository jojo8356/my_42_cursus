package fr._42.quarkus.reactive.rest;

import fr._42.quarkus.reactive.model.ErrorResponse;
import fr._42.quarkus.reactive.service.BusinessException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

public class ExceptionMappers {
    @ServerExceptionMapper
    public Response map(BusinessException error) {
        return Response.status(error.status())
                .entity(new ErrorResponse(error.code(), error.getMessage()))
                .type(MediaType.APPLICATION_JSON).build();
    }
}
