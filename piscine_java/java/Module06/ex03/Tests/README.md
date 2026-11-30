# Module06 ex03 — service tests with Mockito

The test module isolates `UsersServiceImpl` from its repository. It covers success,
wrong password, missing user, duplicate authentication, blank login and a persistence
failure rollback of the in-memory authentication flag.

```sh
mvn clean compile test
```
