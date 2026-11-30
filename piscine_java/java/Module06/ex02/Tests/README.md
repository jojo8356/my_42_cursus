# Module06 ex02 — JDBC repository integration tests

The repository uses only prepared statements and generated keys. Every test gets a
fresh HSQLDB database; writes are followed by a reload (and delete is also checked by
row count, avoiding the false-positive pattern found in one public student suite).

```sh
mvn clean compile test
```
