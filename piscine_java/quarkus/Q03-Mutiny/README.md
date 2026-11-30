# Quarkus Q03 — Mutiny

A standalone Quarkus REST project for the community Q03 Mutiny track. It keeps the
six reactive examples independent from the Q02 PostgreSQL project: item transforms,
`transformToUni`, combining `Uni` values, recovery, failure transformation, and
non-blocking delay.

## Run

```sh
mvn quarkus:dev
mvn test
```

No database or external model is required. Tests exercise the actual REST endpoints
with Quarkus and RestAssured. The suite has not yet been run in this workspace because
Java and Maven are not installed; see [`../../README.md`](../../README.md) for the
current validation status.
