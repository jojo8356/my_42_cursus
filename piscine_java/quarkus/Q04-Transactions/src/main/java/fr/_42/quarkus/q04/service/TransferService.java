package fr._42.quarkus.q04.service;

import fr._42.quarkus.q04.model.Account;
import fr._42.quarkus.q04.model.Transfer;
import fr._42.quarkus.q04.model.TransferRequest;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.pgclient.PgPool;
import io.vertx.mutiny.sqlclient.Row;
import io.vertx.mutiny.sqlclient.SqlConnection;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.math.BigDecimal;
import java.math.RoundingMode;

@ApplicationScoped
public class TransferService {
    private static final BigDecimal MAX_BALANCE = new BigDecimal("999999999999.99");
    private final PgPool client;

    @Inject
    public TransferService(PgPool client) {
        this.client = client;
    }

    public Uni<Transfer> transfer(TransferRequest request) {
        if (request == null || request.fromAccountId() == null
                || request.toAccountId() == null || request.amount() == null) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "transfer.required", "fromAccountId, toAccountId and amount are required"));
        }
        int fromId = request.fromAccountId();
        int toId = request.toAccountId();
        if (fromId < 1 || toId < 1) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "transfer.account_id.invalid", "account IDs must be positive"));
        }
        if (fromId == toId) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "transfer.accounts.same", "source and destination must differ"));
        }
        if (request.amount().signum() <= 0) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "transfer.amount.invalid", "amount must be positive"));
        }
        final BigDecimal amount;
        try {
            amount = request.amount().setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException invalidScale) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "transfer.amount.scale", "amount supports at most two decimals"));
        }
        if (amount.compareTo(MAX_BALANCE) > 0) {
            return Uni.createFrom().failure(new BusinessException(400,
                    "transfer.amount.too_large", "amount exceeds the supported account limit"));
        }

        int firstId = Math.min(fromId, toId);
        int secondId = Math.max(fromId, toId);
        return client.withTransaction(connection -> lockAccount(connection, firstId)
                .onItem().transformToUni(first -> lockAccount(connection, secondId)
                        .onItem().transformToUni(second -> move(connection, fromId, toId,
                                amount, first, second))));
    }

    private Uni<Account> lockAccount(SqlConnection connection, int id) {
        return connection.preparedQuery("SELECT id, owner, balance FROM account "
                        + "WHERE id = $1 FOR UPDATE")
                .execute(Tuple.of(id))
                .onItem().transformToUni(rows -> rows.iterator().hasNext()
                        ? Uni.createFrom().item(AccountService.fromRow(rows.iterator().next()))
                        : Uni.createFrom().<Account>failure(new BusinessException(404,
                                "account.not_found", "Account " + id + " was not found")));
    }

    private Uni<Transfer> move(SqlConnection connection, int fromId, int toId,
                               BigDecimal amount, Account first, Account second) {
        Account source = first.id().equals(fromId) ? first : second;
        Account destination = first.id().equals(toId) ? first : second;
        if (source.balance().compareTo(amount) < 0) {
            return Uni.createFrom().failure(new BusinessException(409,
                    "transfer.insufficient_funds", "source account has insufficient funds"));
        }
        if (destination.balance().add(amount).compareTo(MAX_BALANCE) > 0) {
            return Uni.createFrom().failure(new BusinessException(409,
                    "transfer.destination.limit", "destination account balance limit would be exceeded"));
        }
        return connection.preparedQuery("UPDATE account SET balance = balance - $1 "
                        + "WHERE id = $2 AND balance >= $1")
                .execute(Tuple.of(amount, fromId))
                .onItem().transformToUni(debited -> {
                    if (debited.rowCount() != 1) {
                        return Uni.createFrom().<Transfer>failure(new BusinessException(409,
                                "transfer.insufficient_funds", "source account has insufficient funds"));
                    }
                    return connection.preparedQuery("UPDATE account SET balance = balance + $1 "
                                    + "WHERE id = $2")
                            .execute(Tuple.of(amount, toId))
                            .onItem().transformToUni(credited -> {
                                if (credited.rowCount() != 1) {
                                    return Uni.createFrom().<Transfer>failure(new BusinessException(404,
                                            "account.not_found", "destination account was not found"));
                                }
                                return connection.preparedQuery("INSERT INTO transfer_record "
                                                + "(from_account_id, to_account_id, amount) "
                                                + "VALUES ($1, $2, $3) RETURNING id, from_account_id, "
                                                + "to_account_id, amount, created_at")
                                        .execute(Tuple.of(fromId, toId, amount))
                                        .map(rows -> toTransfer(rows.iterator().next()));
                            });
                });
    }

    private static Transfer toTransfer(Row row) {
        Object createdAt = row.getValue("created_at");
        return new Transfer(row.getInteger("id"), row.getInteger("from_account_id"),
                row.getInteger("to_account_id"), row.getBigDecimal("amount"),
                createdAt == null ? null : createdAt.toString());
    }
}
