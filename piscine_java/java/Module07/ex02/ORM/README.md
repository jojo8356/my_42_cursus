# Module07 ex02 — Reflection-driven mini ORM

`OrmManager` registers annotated classes, drops/recreates tables, prints every DDL and
DML statement, and implements generated-key `save`, full-field `update` (including
SQL `NULL`) and reflective `findById`. SQL identifiers and mapped types are validated.

```sh
mvn clean test
```
