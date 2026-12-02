package fr._42.quarkus.q04.model;

import java.math.BigDecimal;

public record AccountRequest(String owner, BigDecimal openingBalance) {
}
