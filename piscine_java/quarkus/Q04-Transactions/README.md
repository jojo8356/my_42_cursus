# Quarkus Q04 — Reactive transactions

A standalone PostgreSQL-backed transfer API for the community Q04 transaction
exercises. Each transfer locks both accounts in a stable ID order, checks the balance,
debits and credits inside one Mutiny `PgPool.withTransaction` chain, and records the
transfer. Any failed check or write fails the chain so the transaction rolls back.

## Run

```sh
mvn quarkus:dev
mvn test
```

Quarkus Dev Services starts PostgreSQL for dev/test when Docker is available. Production
connection values are read from `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, and
`DB_PASSWORD`. Tests create their own accounts and do not depend on the seeded examples.

Java, Maven and Docker are not installed in the current workspace, so the Maven suite is
written but has not been executed. See [`../../README.md`](../../README.md) for the
validation summary.
