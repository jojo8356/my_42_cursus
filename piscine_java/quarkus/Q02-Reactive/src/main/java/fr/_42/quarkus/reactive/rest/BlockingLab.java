package fr._42.quarkus.reactive.rest;

import io.smallrye.common.annotation.Blocking;
import io.smallrye.mutiny.Uni;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.time.Duration;

@Path("/lab/blocking")
@Produces(MediaType.TEXT_PLAIN)
public class BlockingLab {
    @GET
    @Path("/sleep")
    public Uni<String> sleepOnEventLoop() {
        sleepThreeSeconds();
        return Uni.createFrom().item("finished (blocking method)");
    }

    @GET
    @Path("/sleep-blocking")
    @Blocking
    public Uni<String> sleepOnWorker() {
        sleepThreeSeconds();
        return Uni.createFrom().item("finished (worker thread)");
    }

    @GET
    @Path("/delay")
    public Uni<String> delayWithoutBlocking() {
        return Uni.createFrom().item("finished (delayed)")
                .onItem().delayIt().by(Duration.ofSeconds(3));
    }

    private static void sleepThreeSeconds() {
        try {
            Thread.sleep(3_000);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Sleep interrupted", interrupted);
        }
    }
}
