FWA Cinema — Exercise 02: JSP, login history and images

Requirements: JDK 8+, Maven 3.6.3+, Tomcat 9, and either the bundled H2 database or PostgreSQL.

Build and test:
  mvn clean verify

Deploy target/fwa-cinema-ex02.war to Tomcat 9. Open /fwa-cinema-ex02/signIn.
At startup, the Spring context is created by ApplicationContextListener and initializes
sql/schema.sql plus sql/data.sql. The WAR uses standard Servlet/JSP APIs, JdbcTemplate,
BCrypt and JSTL; Spring MVC and Hibernate are not used.

Database settings are in src/main/resources/application.properties. Override them with
the DB_DRIVER, DB_URL, DB_USER and DB_PASSWORD environment variables, or `db.*` JVM
properties. `storage.path` defaults to `${user.home}/.fwa-cinema/uploads`; set the
`STORAGE_PATH` environment variable or `-Dstorage.path=/absolute/private/path` to use a
private directory outside the deployed web application.

Routes:
  GET/POST /signIn       authentication form and login
  GET/POST /signUp       registration form and account creation
  GET      /profile      authenticated profile and history
  POST     /images       authenticated multipart PNG/JPEG upload (field `image`)
  GET      /images/{id}  authenticated owner's uploaded image

Demo account:
  email: ada@example.com
  password: CinemaDemo2026!

The registration form asks for email as well as the four fields listed in FWA2, because
the same subject requires email for sign-in/profile. User passwords are BCrypt hashes;
authentication history records UTC timestamps and the request's remote IP (Forwarded/X-
Forwarded-For headers are deliberately not trusted). Uploaded names are UUID-based,
images are checked by decoding their content, requests are limited to 10 MiB, and files
are kept private to the account that uploaded them. JSP values are escaped with JSTL.
All state-changing forms use session-bound CSRF tokens.

Remove/change the demo account before public deployment. Configure PostgreSQL, HTTPS,
private storage and appropriate operational backups before exposing the prototype. This
is an educational app, not a production identity provider.
