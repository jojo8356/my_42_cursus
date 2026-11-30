# Module09 ex01 — Multi-user messaging

The reactor contains server and client projects. Accounts use BCrypt; authenticated
clients can send messages which are persisted with sender and timestamp, then
broadcast to every connected user. The server accepts connections concurrently.

```sh
mvn clean package
java -jar socket-server/target/socket-server.jar --port=8081
java -jar socket-client/target/socket-client.jar --server-port=8081
```

Configure `socket-server/src/main/resources/db.properties` and prepare the PostgreSQL
database before starting the server.
