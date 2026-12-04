# ex01 — Recherche et détail des séances

Module WAR de l’exercice 01 du sujet Cinema4. Il réutilise l’administration et les entités du module commun `../../core`.

- `GET /sessions/search?filmName=...` renvoie les séances qui correspondent au titre en JSON (recherche partielle et insensible à la casse ; jokers fournis par l’utilisateur échappés) ;
- `GET /sessions/{id}` affiche le film, sa description, la salle et les détails de la séance ;
- `GET /sessions` affiche le planning et la recherche dynamique.

Depuis `piscine_java/cinema4` : `mvn -pl ex01/Cinema -am package`. Le WAR s’appelle `target/cinema4-ex01.war`. Les fichiers `src/main/resources/sql/schema.sql` et `data.sql` sont fournis pour l’inspection de l’exercice ; les scripts de référence sont aussi dans `core/src/main/resources/sql/`. Voir le README racine pour le déploiement et la configuration.
