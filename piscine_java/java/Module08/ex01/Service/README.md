# Module08 ex01 — JdbcTemplate

Two implementations share `UsersRepository`: explicit JDBC statements and
`JdbcTemplate` plus `NamedParameterJdbcTemplate`. The XML context exposes both and
configures DriverManagerDataSource and HikariDataSource from `db.properties`.
Tests run the same CRUD contract against both implementations on embedded HSQLDB.

```sh
mvn clean test
```
