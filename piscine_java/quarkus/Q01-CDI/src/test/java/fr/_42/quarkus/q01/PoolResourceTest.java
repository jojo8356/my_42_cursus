package fr._42.quarkus.q01;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
class PoolResourceTest {
    @Test
    void serviceBackedCrudAndMappedNotFound() {
        int id = given().contentType(ContentType.JSON)
                .body(Map.of("name", "Service pool", "city", "Nice"))
                .when().post("/pools")
                .then().statusCode(201).body("name", equalTo("Service pool"))
                .extract().path("id");
        given().when().get("/pools/{id}", id).then().statusCode(200)
                .body("city", equalTo("Nice"));
        given().contentType(ContentType.JSON)
                .body(Map.of("name", "Changed", "city", "Paris"))
                .when().put("/pools/{id}", id).then().statusCode(200)
                .body("name", equalTo("Changed"));
        given().when().delete("/pools/{id}", id).then().statusCode(204);
        given().when().get("/pools/{id}", id).then().statusCode(404)
                .body("code", equalTo("error.not_found"));
    }
}
