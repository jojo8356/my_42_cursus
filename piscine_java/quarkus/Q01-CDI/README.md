# Quarkus Q01 — CDI, services, configuration, and errors

Builds on Q00 with an injected `@ApplicationScoped` pool service, three counter scopes,
email validation, MicroProfile config overrides, and JSON exception mappers. The
resource delegates; it never constructs its service with `new`.

```sh
mvn quarkus:dev
mvn test
```

Override the greeting with `-Dpiscina.greeting=boo` or `PISCINA_GREETING=boo`.
