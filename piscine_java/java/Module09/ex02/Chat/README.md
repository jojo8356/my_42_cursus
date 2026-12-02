# Module09 ex02 — JSON chatrooms

This standalone Maven reactor ships `socket-server` and `socket-client`. All commands,
responses and chat messages are UTF-8 JSON lines. Users can register, authenticate,
create/list/join/leave rooms, and exchange persisted messages. On re-entry the server
restores the last visited room and returns its latest 30 messages.

```sh
mvn clean package
java -jar socket-server/target/socket-server.jar --port=8081
java -jar socket-client/target/socket-client.jar --server-port=8081
```

Configure PostgreSQL in `socket-server/src/main/resources/db.properties`; schema tables
are initialized idempotently on server startup. Client actions are `rooms`, `create`,
`join`, `message`, `leave`, and `exit` after signing in.
