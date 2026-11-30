package fr._42.quarkus.q00;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
class PoolResourceTest {
    @Test
    void postGetFilterUpdateAndDeleteRespectStatusesAndBodies() {
        int id = given().contentType(ContentType.JSON)
                .body(Map.of("name", "Piscine Q00", "city", "Nice"))
                .when().post("/pools")
                .then().statusCode(201)
                .header("Location", notNullValue())
                .body("name", equalTo("Piscine Q00"), "city", equalTo("Nice"))
                .extract().path("id");

        given().when().get("/pools?city=nice")
                .then().statusCode(200).body("find { it.id == " + id + " }.city", equalTo("Nice"));
        given().when().get("/pools/{id}", id)
                .then().statusCode(200).body("id", equalTo(id));
        given().contentType(ContentType.JSON)
                .body(Map.of("name", "Updated Pool", "city", "Paris"))
                .when().put("/pools/{id}", id)
                .then().statusCode(200).body("name", equalTo("Updated Pool"));
        given().when().get("/pools?city=Paris")
                .then().statusCode(200).body("find { it.id == " + id + " }.city", equalTo("Paris"));
        given().when().delete("/pools/{id}", id).then().statusCode(204);
        given().when().get("/pools/{id}", id).then().statusCode(404);
        given().when().delete("/pools/{id}", id).then().statusCode(404);
    }

    @Test
    void createRejectsMissingRequiredFieldsAndFiltersAreOptional() {
        given().contentType(ContentType.JSON).body(Map.of("city", "Nice"))
                .when().post("/pools").then().statusCode(400);
        given().when().get("/pools").then().statusCode(200);
    }
}
