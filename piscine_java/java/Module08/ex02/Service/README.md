# Module08 ex02 — AnnotationConfig

The application uses `@Configuration`, `@PropertySource`, `@Bean`, component-scanned
repositories/services, constructor `@Autowired` and `@Qualifier`. The service creates
an unpredictable 16-character temporary password and persists it with the new user.
Integration tests use a separate embedded-HSQL `TestApplicationConfig`.

```sh
mvn clean test
```
