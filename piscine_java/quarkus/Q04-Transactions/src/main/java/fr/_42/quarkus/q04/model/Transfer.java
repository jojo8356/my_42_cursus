package fr._42.quarkus.q04.model;

import java.math.BigDecimal;

public record Transfer(Integer id, Integer fromAccountId, Integer toAccountId,
                       BigDecimal amount, String createdAt) {
}
