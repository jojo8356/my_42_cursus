# Module08 ex00 — Spring Context

The XML context wires both preprocessors, both renderers, and the two printers. The
prefix printer demonstrates constructor and setter injection; the datetime printer
writes through the stderr renderer.

```sh
mvn clean test
mvn -q exec:java -Dexec.mainClass=fr._42.application.Main
```
