package fr._42.quarkus.q03;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
class MutinyLabResourceTest {
    @Test
    void mapAndFlatMapTransformItems() {
        given().when().get("/mutiny/map/quarkus").then().statusCode(200)
                .body(equalTo("QUARKUS"));
        given().when().get("/mutiny/flat-map/21").then().statusCode(200)
                .body(equalTo("value=42"));
        given().when().get("/mutiny/flat-map/-1").then().statusCode(400)
                .body("code", equalTo("mutiny.negative"));
        given().when().get("/mutiny/flat-map/2147483647").then().statusCode(400)
                .body("code", equalTo("mutiny.overflow"));
    }

    @Test
    void combineRecoveryAndFailureTransformationStayInTheUniPipeline() {
        given().queryParam("left", 19).queryParam("right", 23)
                .when().get("/mutiny/combine").then().statusCode(200)
                .body(equalTo("sum=42"));
        given().when().get("/mutiny/recover").then().statusCode(200)
                .body(equalTo("fallback"));
        given().when().get("/mutiny/transform-failure").then().statusCode(409)
                .body("code", equalTo("mutiny.transformed"));
        given().when().get("/mutiny/delay").then().statusCode(200)
                .body(equalTo("delayed"));
    }
}
