# Module09 ex00 — Registration over sockets

This Maven reactor contains separate `socket-server` and `socket-client` applications.
The server accepts one registration session, stores a BCrypt hash using JdbcTemplate,
and closes the connection after `Successful!`.

```sh
mvn clean package
java -jar socket-server/target/socket-server.jar --port=8081
java -jar socket-client/target/socket-client.jar --server-port=8081
```

Configure `socket-server/src/main/resources/db.properties` and ensure the PostgreSQL
user/database are available before launching the server.
