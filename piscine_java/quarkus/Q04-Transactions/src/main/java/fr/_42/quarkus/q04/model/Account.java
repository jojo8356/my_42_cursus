package fr._42.quarkus.q04.model;

import java.math.BigDecimal;

public record Account(Integer id, String owner, BigDecimal balance) {
}
