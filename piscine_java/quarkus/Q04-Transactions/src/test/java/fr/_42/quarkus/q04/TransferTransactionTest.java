package fr._42.quarkus.q04;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@QuarkusTest
class TransferTransactionTest {
    @Test
    void transferDebitsAndCreditsBothAccountsAndWritesHistory() {
        int source = createAccount("transaction-source", "25.00");
        int destination = createAccount("transaction-destination", "7.25");

        var response = given().contentType(ContentType.JSON)
                .body(Map.of("fromAccountId", source, "toAccountId", destination,
                        "amount", new BigDecimal("10.50")))
                .when().post("/transfers").then().statusCode(201).extract().response();
        assertNotNull(response.path("id"));
        assertEquals(new BigDecimal("10.50"), new BigDecimal(
                response.path("amount").toString()).setScale(2));
        assertEquals(new BigDecimal("14.50"), balance(source));
        assertEquals(new BigDecimal("17.75"), balance(destination));
    }

    @Test
    void insufficientFundsRollBackWithoutChangingEitherAccount() {
        int source = createAccount("poor-source", "2.00");
        int destination = createAccount("safe-destination", "5.00");

        given().contentType(ContentType.JSON)
                .body(Map.of("fromAccountId", source, "toAccountId", destination,
                        "amount", new BigDecimal("3.00")))
                .when().post("/transfers").then().statusCode(409)
                .body("code", org.hamcrest.Matchers.equalTo("transfer.insufficient_funds"));
        assertEquals(new BigDecimal("2.00"), balance(source));
        assertEquals(new BigDecimal("5.00"), balance(destination));
    }

    @Test
    void invalidAndMissingAccountsAreRejected() {
        int account = createAccount("validation-account", "10.00");
        given().contentType(ContentType.JSON)
                .body(Map.of("fromAccountId", account, "toAccountId", account,
                        "amount", new BigDecimal("1.00")))
                .when().post("/transfers").then().statusCode(400)
                .body("code", org.hamcrest.Matchers.equalTo("transfer.accounts.same"));
        given().contentType(ContentType.JSON)
                .body(Map.of("fromAccountId", account, "toAccountId", 999999,
                        "amount", new BigDecimal("1.00")))
                .when().post("/transfers").then().statusCode(404)
                .body("code", org.hamcrest.Matchers.equalTo("account.not_found"));
        assertEquals(new BigDecimal("10.00"), balance(account));
    }

    private static int createAccount(String owner, String balance) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("owner", owner, "openingBalance", new BigDecimal(balance)))
                .when().post("/accounts").then().statusCode(201).extract().path("id");
    }

    private static BigDecimal balance(int id) {
        String value = given().when().get("/accounts/{id}", id).then().statusCode(200)
                .extract().path("balance").toString();
        return new BigDecimal(value).setScale(2);
    }
}
