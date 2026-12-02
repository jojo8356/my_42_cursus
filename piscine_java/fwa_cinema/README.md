# FWA Cinema — Java Servlet API

Implémentation cumulative des trois exercices du sujet retenu `FWA2.pdf` :
`ex00` (inscription/authentification), `ex01` (filtre d’autorisation), puis `ex02`
(profil JSP, historique des connexions et upload d’images). Le sujet communautaire ne
contient pas de section bonus explicite. Les contrôles CSRF, la validation réelle des
images, la séparation des fichiers par propriétaire et les tests d’intégration sont des
mesures de qualité ajoutées, pas des bonus attribués au sujet.

## Contenu

- `ex00/Cinema/` — projet WAR autonome pour l’exercice 00.
- `ex01/Cinema/` — WAR autonome pour les exercices 00–01.
- `ex02/Cinema/` — WAR final autonome pour les exercices 00–02.
- `pom.xml` — agrégateur Maven; construit et teste les trois projets.

Chaque `Cinema/` embarque ses sources, `README.txt`, `schema.sql` et `data.sql` dans
`src/main/resources/sql/`. Les étapes antérieures restent volontairement déployables
indépendamment; l’exercice final ajoute les fonctions demandées sans dépendre des
répertoires frères.

## Environnement

- JDK 8 ou plus récent, Maven 3.6.3+ et Tomcat 9 (API `javax.servlet`, JSP/JSTL).
- H2 embarqué par défaut pour lancer le prototype sans serveur DB.
- PostgreSQL est pris en charge en remplaçant `DB_DRIVER`, `DB_URL`, `DB_USER` et
  `DB_PASSWORD` ou les propriétés `db.*` système. Le schéma fourni est compatible H2 et
  PostgreSQL.

Depuis `piscine_java/fwa_cinema/` :

```sh
mvn clean verify
```

Depuis la racine du dépôt, le runner global exécute nos projets et clone/lance aussi
la suite communautaire épinglée :

```sh
./test_all.sh --only fwa_cinema,fwa_community --rerun-all
```

Le clone communautaire est temporaire et séparé de notre code; `--rerun-all` force
l’exécution même si le cache global contient une réussite antérieure.

Pour une seule version :

```sh
cd ex02/Cinema && mvn clean package
```

Déployer `target/fwa-cinema-ex02.war` dans Tomcat 9. L’application initialise le schéma
et les données de démonstration au démarrage. Le contexte `/fwa-cinema-ex02` sert la
page d’accueil sur `/signIn`; les routes exigées sont `/signIn`, `/signUp`, `/profile`,
`POST /images` et `/images/{nom-unique}`.

Compte de démonstration de chaque version :

- e-mail : `ada@example.com`
- mot de passe : `CinemaDemo2026!`

Ce compte est fourni uniquement pour les essais locaux. Supprimez/modifiez les données
de démonstration avant toute exposition publique. En production, fournissez des
identifiants PostgreSQL dédiés, une valeur `storage.path` hors du répertoire web, HTTPS,
et les secrets via l’environnement plutôt que dans le WAR.

## Validation et limites

Les projets fournissent des tests JUnit pour l’inscription, BCrypt, l’authentification,
les filtres, le contexte Spring, l’historique, l’isolation et le stockage d’images. La
validation Maven doit être exécutée avec un JDK/Maven disponibles. Dans l’environnement
Agent actuel, `java`, `javac` et `mvn` ne sont pas installés; aucune exécution Maven/Tomcat
ne sera prétendue. Les 60 sources Java et les sept fichiers XML ont passé une validation
syntaxique/statique; cela ne remplace pas la compilation ni l’exécution des tests.

## Écart du sujet documenté

La liste des champs d’inscription de FWA2 demande nom, prénom, téléphone et mot de passe,
mais la connexion et la page de profil exigent aussi l’e-mail. L’application demande
donc l’e-mail à l’inscription et le rend unique; c’est le choix minimal permettant aux
routes prescrites de fonctionner sans compte incomplet.
