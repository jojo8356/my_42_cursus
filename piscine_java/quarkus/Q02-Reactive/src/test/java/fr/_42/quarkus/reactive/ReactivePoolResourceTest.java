package fr._42.quarkus.reactive;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;

@QuarkusTest
class ReactivePoolResourceTest {
    @Test
    void reactiveCrudFilteringCloneAndSoftDelete() {
        int id = given().contentType(ContentType.JSON)
                .body(Map.of("name", "Q02 Test Pool", "city", "Nice", "capacity", 80))
                .when().post("/pools").then().statusCode(201)
                .body("open", equalTo(true)).body("booked", equalTo(0))
                .extract().path("id");

        given().queryParam("city", "nice").queryParam("open", true)
                .queryParam("minCapacity", 50).when().get("/pools")
                .then().statusCode(200).body("find { it.id == " + id + " }.name",
                        equalTo("Q02 Test Pool"));
        given().when().get("/pools/{id}", id).then().statusCode(200)
                .body("city", equalTo("Nice"));
        given().contentType(ContentType.JSON)
                .body(Map.of("name", "Q02 Updated", "city", "Paris", "capacity", 100,
                        "open", false))
                .when().put("/pools/{id}", id).then().statusCode(200).body(equalTo("true"));
        given().when().get("/pools/{id}", id).then().statusCode(200)
                .body("open", equalTo(false));

        int cloneId = given().when().post("/pools/{id}/clone", id)
                .then().statusCode(201).body("name", equalTo("Q02 Updated (copia)"))
                .body("open", equalTo(false)).extract().path("id");
        given().when().get("/pools/{id}", cloneId).then().statusCode(200);

        given().when().delete("/pools/{id}", id).then().statusCode(204);
        given().when().get("/pools/{id}", id).then().statusCode(404)
                .body("code", equalTo("pool.not_found"));
        given().when().delete("/pools/{id}", id).then().statusCode(404);
        given().when().get("/stats").then().statusCode(200)
                .body("total", greaterThanOrEqualTo(3))
                .body("averageCapacity", greaterThanOrEqualTo(0.0f));
    }

    @Test
    void invalidAndDuplicatePoolsAreRejectedWithoutDatabaseWrites() {
        given().contentType(ContentType.JSON).body(Map.of("city", "Nice"))
                .when().post("/pools").then().statusCode(400)
                .body("code", equalTo("pool.required"));
        given().contentType(ContentType.JSON)
                .body(Map.of("name", "Negative", "city", "Nice", "capacity", -1))
                .when().post("/pools").then().statusCode(400);
        Map<String, Object> unique = Map.of("name", "Duplicate Guard", "city", "Nice",
                "capacity", 10);
        given().contentType(ContentType.JSON).body(unique).when().post("/pools")
                .then().statusCode(201);
        given().contentType(ContentType.JSON).body(unique).when().post("/pools")
                .then().statusCode(409).body("code", equalTo("pool.duplicate"));
        given().contentType(ContentType.JSON).body(unique).when()
                .put("/pools/{id}", Integer.MAX_VALUE).then().statusCode(404)
                .body("code", equalTo("pool.not_found"));

        int secondId = given().contentType(ContentType.JSON)
                .body(Map.of("name", "Distinct Pool", "city", "Paris", "capacity", 20))
                .when().post("/pools").then().statusCode(201).extract().path("id");
        given().contentType(ContentType.JSON).body(unique).when().put("/pools/{id}", secondId)
                .then().statusCode(409).body("code", equalTo("pool.duplicate"));
        given().when().get("/pools/{id}", secondId).then().statusCode(200)
                .body("name", equalTo("Distinct Pool"));
    }
}
