package fr._42.quarkus.q01;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
class BasicResourcesTest {
    @Test
    void helloAndGreetingRoutes() {
        given().when().get("/hello").then().statusCode(200)
                .body(equalTo("hello piscina"));
        given().when().get("/greet/Luca").then().statusCode(200).body(equalTo("ciao Luca"));
        given().when().get("/greet?name=Luca").then().statusCode(200).body(equalTo("ciao Luca"));
        given().when().get("/greet?name=Luca&lang=en")
                .then().statusCode(200).body(equalTo("hello Luca"));
    }

    @Test
    void arithmeticHandlesDivisionByZeroAsClientError() {
        given().when().get("/math/sum?a=2&b=3")
                .then().statusCode(200).body(equalTo("5"));
        given().when().get("/math/div?a=10&b=2")
                .then().statusCode(200).body(equalTo("5"));
        given().when().get("/math/div?a=10&b=0")
                .then().statusCode(400).body(equalTo("division by zero"));
    }
}
