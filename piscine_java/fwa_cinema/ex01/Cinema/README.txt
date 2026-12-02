FWA Cinema — Exercise 01: Authentication

Requirements: JDK 8+, Maven 3.6.3+, Tomcat 9, and either the bundled H2 database or PostgreSQL.

Build and test:
  mvn clean verify

Deploy target/fwa-cinema-ex01.war to Tomcat 9. Open /fwa-cinema-ex01/signIn.
The application initializes sql/schema.sql and sql/data.sql from the WAR at startup. The authentication filter protects the profile and redirects signed-in users away from the sign-in/sign-up pages.
Database settings are in src/main/resources/application.properties. Override them with
DB_DRIVER, DB_URL, DB_USER and DB_PASSWORD environment variables. The upload directory
setting is storage.path (used by the later exercise).

Demo account:
  email: ada@example.com
  password: CinemaDemo2026!

Registration asks for first name, last name, phone, email and password. Email is added
because FWA2 requires an email at sign-in and in the profile, despite omitting it from
its registration-field list. Passwords are BCrypt hashes and are never stored in clear.
A successful sign-in creates a session attribute named "user" and redirects to /profile.

The database starts with a local demo account. Remove/change it before public deployment.
This is a student prototype, not a production identity provider.
