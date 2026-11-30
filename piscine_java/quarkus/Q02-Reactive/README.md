# Quarkus Q02 — Reactive PostgreSQL pool API

A standalone reactive REST service built around Quarkus `PgPool` and versioned Flyway
migrations. It provides pool CRUD, filters, soft deletion, cloning and aggregate stats.
The repository uses parameterized PostgreSQL queries and returns Mutiny `Uni` values.

This project also retains a few cross-module demonstration endpoints for Mutiny and
transactional bookings. The canonical independent exercises live in the sibling
projects [`../Q03-Mutiny/`](../Q03-Mutiny/) and
[`../Q04-Transactions/`](../Q04-Transactions/).

```sh
mvn quarkus:dev
mvn test
```

Quarkus Dev Services starts PostgreSQL in dev/test when Docker is available. Production
connection values are read from `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, and
`DB_PASSWORD`. Migrations are immutable and versioned. Java, Maven and Docker are not
installed in the current workspace, so the Maven suite has not been executed; see
[`../../README.md`](../../README.md) for the static-audit and toolchain status.
