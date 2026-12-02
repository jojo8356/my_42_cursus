package fr._42.quarkus.q01;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
class CdiAndValidationTest {
    @Test
    void validatorsConfigurationAndExceptionMappersReachTheClient() {
        given().when().get("/greet-config").then().statusCode(200)
                .body(equalTo("ciao dal service"));
        given().contentType(ContentType.TEXT).body("luca@example.com")
                .when().post("/validate").then().statusCode(200).body(equalTo("true"));
        given().contentType(ContentType.TEXT).body("abc")
                .when().post("/validate").then().statusCode(200).body(equalTo("false"));
        given().when().get("/fail").then().statusCode(400)
                .body("code", equalTo("example.failure"))
                .body("message", equalTo("This request was rejected"));
        given().when().get("/pools/999999").then().statusCode(404)
                .body("code", equalTo("error.not_found"));
    }

    @Test
    void counterValuesDemonstrateApplicationRequestAndDependentScopes() {
        given().when().get("/counter/application").then().statusCode(200).body(equalTo("1"));
        given().when().get("/counter/application").then().statusCode(200).body(equalTo("2"));
        given().when().get("/counter/application").then().statusCode(200).body(equalTo("3"));
        for (int index = 0; index < 3; index++) {
            given().when().get("/counter/request").then().statusCode(200).body(equalTo("1"));
        }
        given().when().get("/counter/dependent").then().statusCode(200).body(equalTo("1"));
        given().when().get("/counter/dependent").then().statusCode(200).body(equalTo("2"));
        given().when().get("/counter/dependent").then().statusCode(200).body(equalTo("3"));
    }
}
