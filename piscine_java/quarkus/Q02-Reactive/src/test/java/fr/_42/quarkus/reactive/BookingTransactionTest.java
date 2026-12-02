package fr._42.quarkus.reactive;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
class BookingTransactionTest {
    @Test
    void capacityAndBookingCounterChangeAtomicallyAndDeleteReleasesOnePlace() {
        int poolId = given().contentType(ContentType.JSON)
                .body(Map.of("name", "Capacity One", "city", "Nice", "capacity", 1))
                .when().post("/pools").then().statusCode(201).extract().path("id");
        int bookingId = given().contentType(ContentType.JSON)
                .body(Map.of("email", "guest@example.test"))
                .when().post("/pools/{id}/book", poolId).then().statusCode(201)
                .body("poolId", equalTo(poolId)).extract().path("id");
        given().when().get("/pools/{id}", poolId).then().statusCode(200)
                .body("booked", equalTo(1));
        given().contentType(ContentType.JSON)
                .body(Map.of("name", "Capacity One", "city", "Nice", "capacity", 0))
                .when().put("/pools/{id}", poolId).then().statusCode(409)
                .body("code", equalTo("pool.capacity.below_booked"));

        given().contentType(ContentType.JSON).body(Map.of("email", "another@example.test"))
                .when().post("/pools/{id}/book", poolId).then().statusCode(409)
                .body("code", equalTo("pool.full"));
        given().when().get("/pools/{id}", poolId).then().statusCode(200)
                .body("booked", equalTo(1));

        given().when().delete("/bookings/{id}", bookingId).then().statusCode(204);
        given().when().get("/pools/{id}", poolId).then().statusCode(200)
                .body("booked", equalTo(0));
        given().when().delete("/bookings/{id}", bookingId).then().statusCode(404);
    }

    @Test
    void closedPoolRejectsBookingsWithoutChangingItsCounter() {
        int poolId = given().contentType(ContentType.JSON)
                .body(Map.of("name", "Closed Pool", "city", "Nice", "capacity", 4,
                        "open", false))
                .when().post("/pools").then().statusCode(201)
                .body("open", equalTo(false)).extract().path("id");

        given().contentType(ContentType.JSON).body(Map.of("email", "guest@example.test"))
                .when().post("/pools/{id}/book", poolId).then().statusCode(409)
                .body("code", equalTo("pool.closed"));
        given().when().get("/pools/{id}", poolId).then().statusCode(200)
                .body("booked", equalTo(0));
    }
}
