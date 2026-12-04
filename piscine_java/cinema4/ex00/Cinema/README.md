# ex00 — Administration du cinéma

Module WAR de l’exercice 00 du sujet Cinema4. Le code Java est partagé depuis `../../core`.

Fonctionnalités : administration Freemarker permettant de créer et consulter les salles, les films (titre, année, restriction d’âge, description et poster PNG/JPEG facultatif) et les séances (film, salle, date/heure future et prix). Le formulaire de séance charge les salles et les films disponibles. Le planning public et le détail d’une séance sont également inclus dans le noyau partagé.

Routes d’administration : `GET/POST /admin/panel/halls`, `GET/POST /admin/panel/films`, `GET/POST /admin/panel/sessions`.

Depuis `piscine_java/cinema4` : `mvn -pl ex00/Cinema -am package`. Le WAR s’appelle `target/cinema4-ex00.war`. Le schéma et les données de démonstration sont dans `src/main/resources/sql/schema.sql` et `src/main/resources/sql/data.sql`. Voir le README racine pour le déploiement, la configuration H2 et les limites de sécurité.
