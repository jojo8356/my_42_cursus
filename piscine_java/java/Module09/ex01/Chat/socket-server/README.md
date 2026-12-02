# socket-server

Server-side registration service for Module09 ex00. Configuration is loaded from
`src/main/resources/db.properties`; `schema.sql` creates the user table at startup.
The server accepts one TCP client and closes the socket after a completed signup.
