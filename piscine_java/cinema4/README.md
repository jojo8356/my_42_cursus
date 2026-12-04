# Cinema4 — Spring MVC & Hibernate

Implémentation du sujet [Cinema — Spring MVC & Hibernate](https://github.com/TheoM-e/All-42-subject/blob/main/pdf/0..%20-%3E%20C%2B%2B../Cinema4.pdf), découpée en trois artefacts WAR et un module commun.

## Prérequis et lancement

- JDK 8 (le projet n’utilise pas Spring Boot) ;
- Maven 3.6.3+ ;
- un conteneur Servlet 4 compatible `javax.servlet`, par exemple Tomcat 9, pour déployer les WAR.

Depuis ce dossier :

```sh
mvn clean verify
```

Pour construire un seul exercice avec le module partagé :

```sh
mvn -pl ex00/Cinema -am package
mvn -pl ex01/Cinema -am package
mvn -pl ex02/Cinema -am package
```

Les WAR produits sont `ex00/Cinema/target/cinema4-ex00.war`, `ex01/Cinema/target/cinema4-ex01.war` et `ex02/Cinema/target/cinema4-ex02.war`. Déployer l’un d’eux sur Tomcat 9. L’application utilise H2 fichier et crée `./data/cinema` ainsi que `./data/uploads` relativement au répertoire de travail du conteneur ; ce répertoire doit être inscriptible et conservé lors des redéploiements.

## Exercices

- **ex00** — administration Freemarker des salles, films (avec poster facultatif) et séances, plus planning et détail publics ;
- **ex01** — recherche partielle et insensible à la casse en JSON/Ajax, et page détaillée d’une séance ;
- **ex02** — discussion STOMP/WebSocket par film, historique persistant des 20 derniers messages, journal des visites et téléversement d’images.

`core/` contient l’implémentation Java et les ressources communes. Chaque WAR réutilise ce module commun et embarque le même ensemble fonctionnel ; ce découpage évite de maintenir trois copies du code. Chaque module garde son propre README ainsi que des copies de `schema.sql` et `data.sql` pour l’inspection/l’évaluation de l’exercice. Les scripts de référence sont dans `core/src/main/resources/sql/`.

## Configuration

Les valeurs par défaut se trouvent dans `core/src/main/resources/application.properties` :

- `cinema.database.url`, `cinema.database.username`, `cinema.database.password` ;
- `cinema.storage.path` ;
- `cinema.upload.max-bytes` et `cinema.upload.max-dimensions`.

H2 exécute `sql/schema.sql` et `sql/data.sql` au démarrage. Les données de démonstration sont idempotentes. Le dossier de données et les fichiers envoyés ne font pas partie du dépôt.

## Sécurité et limites du sujet

Les formulaires d’écriture sont protégés par un jeton CSRF de session. Les noms de fichiers sont générés côté serveur ; les uploads sont limités en taille, décodés et vérifiés comme PNG/JPEG. Les pages activent l’échappement HTML Freemarker et des en-têtes de sécurité. L’identité du chat est un cookie anonyme, pas un compte authentifié. Le sujet ne demande pas de système de connexion ; les routes d’administration ne sont donc **pas authentifiées**. Ne pas exposer cette application telle quelle comme service de production.

Les protections supplémentaires (CSRF, validation stricte d’images, en-têtes HTTP, contrôles de saisie) sont des choix d’implémentation, pas des bonus officiels attestés par le PDF. Le sujet ne nomme pas de bonus explicites.

## Tests et comparaison

Voir [`TESTING.md`](TESTING.md) pour la matrice de tests et les solutions publiques examinées. La suite comprend des tests unitaires, des tests HTTP avec MockMvc et un test de persistance après redémarrage de contexte. Dans l’environnement de réalisation, aucun `javac` ni Maven n’était disponible : les tests n’ont donc pas pu être compilés ni exécutés ici. Une analyse syntaxique Javalang a, en revanche, analysé les 54 fichiers Java sans erreur ; cela ne remplace pas une compilation ni l’exécution Maven.
