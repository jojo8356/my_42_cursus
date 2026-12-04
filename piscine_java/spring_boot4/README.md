# Spring Boot4 — Cinema

Implémentation des exercices ex00–ex02 du sujet Spring Boot4. Le module `shared` contient l’application Cinema commune; chaque exercice possède son application, sa configuration et ses scripts SQL `schema.sql` / `data.sql`.

## Prérequis et vérification

- JDK 8 ou supérieur, Maven 3.8 ou supérieur.
- Depuis ce dossier :

```sh
mvn clean verify
```

La commande compile les trois exercices, exécute les tests unitaires et MockMvc, puis produit le rapport JaCoCo dans `target/site/jacoco/` pour chaque module.

## Démarrage

Construire le module voulu, puis lancer son exécutable Spring Boot. Exemple pour ex02 :

```sh
export CINEMA_ADMIN_EMAIL='admin@example.com'
export CINEMA_ADMIN_PASSWORD='Choisir-Un-Mot-De-Passe-Fort-2026'
export CINEMA_REMEMBER_ME_KEY='remplacer-par-un-secret-long-et-aleatoire'
mvn -pl ex02/Cinema -am package
java -jar ex02/Cinema/target/cinema-spring-boot4-ex02.jar
```

Le compte administrateur est créé avec le rôle `ADMIN` et le statut `CONFIRMED` au premier démarrage, si `CINEMA_ADMIN_PASSWORD` est défini et conforme à la politique de mot de passe (8 caractères minimum, majuscule, minuscule et chiffre; maximum 72 octets UTF-8). Le démarrage suivant laisse intact le compte déjà créé. Aucun mot de passe administrateur par défaut n’est livré. Si l’adresse configurée existe déjà pour un compte non administrateur ou non confirmé, le démarrage échoue explicitement au lieu de promouvoir ou de réutiliser silencieusement ce compte.

ex00 et ex01 ont la confirmation par e-mail désactivée; ex02 l’active. Pour ex02, configurer également `SMTP_HOST`, `SMTP_PORT`, les identifiants SMTP si requis, `CINEMA_MAIL_FROM` et `CINEMA_PUBLIC_BASE_URL`. La base par défaut est H2 fichier dans `./data`; les variables `CINEMA_DB_URL`, `CINEMA_DB_USERNAME`, `CINEMA_DB_PASSWORD` et `CINEMA_DB_DRIVER` permettent de la remplacer.

En production, définir impérativement un `CINEMA_REMEMBER_ME_KEY` secret et stable, ainsi que les secrets SMTP et de base de données appropriés. Le paramètre `lang=en` ou `lang=fr` change la langue et la préférence est conservée dans le cookie `cinema-locale`.
