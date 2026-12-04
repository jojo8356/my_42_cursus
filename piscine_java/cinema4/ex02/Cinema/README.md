# ex02 — Chat, visites et images

Module WAR de l’exercice 02 du sujet Cinema4, construit sur l’application partagée `../../core`.

- `GET /films/{filmId}/chat` affiche le chat d’un film et l’historique des visites (date/heure et adresse IP) ;
- handshake WebSocket sur `/ws`, envoi STOMP à `/app/films/{filmId}/chat/send` et diffusion à `/films/{filmId}/chat/messages` ;
- seuls les 20 messages les plus récents par film sont conservés en base ;
- `POST /images` accepte un avatar PNG/JPEG, génère un nom serveur unique et affiche un lien avec le nom d’origine assaini.

Depuis `piscine_java/cinema4` : `mvn -pl ex02/Cinema -am package`. Le WAR s’appelle `target/cinema4-ex02.war`. Les scripts `src/main/resources/sql/schema.sql` et `data.sql` sont fournis avec l’exercice ; les copies de référence se trouvent dans `core/src/main/resources/sql/`. Voir le README racine pour le déploiement, les limites d’authentification et la configuration.
