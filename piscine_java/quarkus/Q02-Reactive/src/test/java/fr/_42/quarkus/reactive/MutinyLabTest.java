package fr._42.quarkus.reactive;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
class MutinyLabTest {
    @Test
    void mapAndFailureOperatorsKeepFailuresInTheUniChain() {
        given().when().get("/lab/map/1").then().statusCode(200);
        for (String path : new String[] {"/lab/failure/before", "/lab/failure/map",
                "/lab/failure/flat-map"}) {
            given().when().get(path).then().statusCode(400)
                    .body("code", equalTo("lab.failure"));
        }
        given().when().get("/lab/recover").then().statusCode(200)
                .body(equalTo("default value"));
        given().when().get("/lab/transform-failure").then().statusCode(409)
                .body("code", equalTo("lab.transformed"));
    }
}
