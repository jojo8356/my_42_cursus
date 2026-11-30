package fr._42.quarkus.q03;

import io.smallrye.mutiny.Uni;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.time.Duration;
import java.util.Locale;

@Path("/mutiny")
@Produces(MediaType.TEXT_PLAIN)
public class MutinyLabResource {
    @GET
    @Path("/map/{value}")
    public Uni<String> map(@PathParam("value") String value) {
        return Uni.createFrom().item(value)
                .onItem().transform(text -> text.toUpperCase(Locale.ROOT));
    }

    @GET
    @Path("/flat-map/{value}")
    public Uni<String> flatMap(@PathParam("value") int value) {
        return Uni.createFrom().item(value)
                .onItem().transformToUni(number -> {
                    if (number < 0) {
                        return Uni.createFrom().<String>failure(new LabException(400,
                                "mutiny.negative", "value must not be negative"));
                    }
                    try {
                        return Uni.createFrom().item("value=" + Math.multiplyExact(number, 2));
                    } catch (ArithmeticException overflow) {
                        return Uni.createFrom().<String>failure(new LabException(400,
                                "mutiny.overflow", "doubling the value exceeds the integer range"));
                    }
                });
    }

    @GET
    @Path("/combine")
    public Uni<String> combine(@QueryParam("left") int left, @QueryParam("right") int right) {
        return Uni.combine().all().unis(Uni.createFrom().item(left), Uni.createFrom().item(right))
                .asTuple().onItem().transform(values -> "sum="
                        + ((long) values.getItem1() + values.getItem2()));
    }

    @GET
    @Path("/recover")
    public Uni<String> recover() {
        return Uni.createFrom().<String>failure(new IllegalStateException("expected lab failure"))
                .onFailure().recoverWithItem("fallback");
    }

    @GET
    @Path("/transform-failure")
    public Uni<String> transformFailure() {
        return Uni.createFrom().<String>failure(new IllegalStateException("internal detail"))
                .onFailure().transform(error -> new LabException(409,
                        "mutiny.transformed", "operation could not be completed"));
    }

    @GET
    @Path("/delay")
    public Uni<String> delay() {
        return Uni.createFrom().item("delayed")
                .onItem().delayIt().by(Duration.ofMillis(20));
    }
}
