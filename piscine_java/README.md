# Piscines Java & Quarkus

This directory contains two distinct tracks, kept separate from the C Piscine in
`../piscine42/`.

## Standard Java curriculum

`java/Module00/` through `java/Module09/` contain the 40 exercise folders from the
community copy of the Java subject set. Provenance, version notes, and the limits of
what can be called official are documented in [`SOURCES.md`](SOURCES.md). The PDFs
identified no explicit bonus exercises. Published student tests were reviewed in
[`TEST_REVIEW.md`](TEST_REVIEW.md).

The Python contract runner covers Modules00–04; individual Maven projects and
integration tests cover later modules. A full JDK (`java` + `javac`) and Maven are
required for execution.

### Current validation status

The default development PATH has no `java`, `javac`, `mvn`, or Docker binary; a direct
`python3 tests/run_tests.py` therefore skips the suite. As a supplemental check, the
Module00–04 contract suite was compiled with Eclipse JDT/ECJ 3.39 targeting Java 17 and
run on a Java 21 runtime: **18/18 tests passed**. Maven dependency resolution and the
Quarkus build/integration tests have not been run here. A separate static audit parsed
**327 Java files**, **32 Maven POMs**, and **36 PostgreSQL migration files** with no
syntax/XML/SQL parse errors. These checks do not replace a full JDK/Maven build, Quarkus
startup, or database-backed integration tests.

```sh
python3 tests/run_tests.py
# Maven projects are built/tested from their individual directories, e.g.
cd java/Module08/ex01/Service && mvn clean test
```

## FWA Cinema — Java Servlet API project

`fwa_cinema/` contains independent Maven WARs for FWA Cinema exercises ex00, ex01 and
ex02. The final ex02 build includes servlet registration/sign-in, BCrypt, the Spring
Java-config context exposed by a `ServletContextListener`, JdbcTemplate repositories,
authorization/CSRF filters, a JSTL profile with login history, and private disk-backed
PNG/JPEG uploads. Source provenance and the subject's email-field inconsistency are
recorded in [`SOURCES.md`](SOURCES.md); there are no explicit bonus tasks in the selected
12-page FWA2 PDF. Security hardening here is supplemental, not a claim of rubric bonus.

```sh
cd fwa_cinema && mvn clean verify
# Or build only the final version:
cd fwa_cinema/ex02/Cinema && mvn clean verify
```

A JDK 8+ and Maven are required to execute these tests. They have not been run in this
shell because `java`, `javac`, and `mvn` are absent; see [`TEST_REVIEW.md`](TEST_REVIEW.md).

## Quarkus extension — separate community track

`quarkus/` follows the Q00–Q07 exercises from the separate community-authored
Quarkus extension. It is **not** an official Piscine Java subject. The intended layout
is one self-contained Maven project per module; current coverage is:

| Path | Coverage |
|---|---|
| `quarkus/Q00-REST/` | REST routes, path/query parameters, arithmetic, JSON body, concurrent in-memory CRUD |
| `quarkus/Q01-CDI/` | CDI scopes, service injection, email validation, config, exception mapping |
| `quarkus/Q02-Reactive/` | Flyway/PgPool CRUD, filtering, soft delete, clone and stats (plus integration labs) |
| `quarkus/Q03-Mutiny/` | Standalone `Uni` transform/flatMap/combine/recovery/failure/delay examples |
| `quarkus/Q04-Transactions/` | Standalone reactive account transfers with row locks, rollback and history |
| Q05–Q07 | Not implemented yet |

```sh
cd quarkus/Q00-REST && mvn test
cd quarkus/Q01-CDI && mvn test
cd quarkus/Q02-Reactive && mvn test
cd quarkus/Q03-Mutiny && mvn test
cd quarkus/Q04-Transactions && mvn test
```

The reactive project uses PostgreSQL Dev Services for development/tests when Docker is
available. See [`SOURCES.md`](SOURCES.md) for the extension's source and scope.
