package fr._42.quarkus.q04.model;

import java.math.BigDecimal;

public record TransferRequest(Integer fromAccountId, Integer toAccountId, BigDecimal amount) {
}
