package fr._42.quarkus.q04.service;

import fr._42.quarkus.q04.model.Account;
import fr._42.quarkus.q04.model.AccountRequest;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import io.vertx.mutiny.sqlclient.Row;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.math.BigDecimal;
import java.math.RoundingMode;

@ApplicationScoped
public class AccountService {
    private static final BigDecimal MAX_BALANCE = new BigDecimal("999999999999.99");
    private final PgPool client;

    @Inject
    public AccountService(PgPool client) {
        this.client = client;
    }

    public Uni<Account> create(AccountRequest request) {
        if (request == null || request.owner() == null || request.owner().isBlank()) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "account.owner.required", "owner is required"));
        }
        if (request.owner().trim().length() > 120) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "account.owner.too_long", "owner cannot exceed 120 characters"));
        }
        if (request.openingBalance() == null || request.openingBalance().signum() < 0) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "account.balance.invalid", "openingBalance must be zero or positive"));
        }
        final BigDecimal balance;
        try {
            balance = request.openingBalance().setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException invalidScale) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "account.balance.scale", "openingBalance supports at most two decimals"));
        }
        if (balance.compareTo(MAX_BALANCE) > 0) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "account.balance.too_large", "openingBalance exceeds the supported account limit"));
        }
        return client.preparedQuery("INSERT INTO account (owner, balance) VALUES ($1, $2) "
                        + "RETURNING id, owner, balance")
                .execute(Tuple.of(request.owner().trim(), balance))
                .map(rows -> fromRow(rows.iterator().next()));
    }

    public Uni<Account> findById(int id) {
        if (id < 1) {
            return Uni.createFrom().failure(new BusinessException(404,
                    "account.not_found", "Account " + id + " was not found"));
        }
        return client.preparedQuery("SELECT id, owner, balance FROM account WHERE id = $1")
                .execute(Tuple.of(id))
                .onItem().transformToUni(rows -> rows.iterator().hasNext()
                        ? Uni.createFrom().item(fromRow(rows.iterator().next()))
                        : Uni.createFrom().<Account>failure(new BusinessException(404,
                                "account.not_found", "Account " + id + " was not found")));
    }

    static Account fromRow(Row row) {
        return new Account(row.getInteger("id"), row.getString("owner"),
                row.getBigDecimal("balance"));
    }
}
