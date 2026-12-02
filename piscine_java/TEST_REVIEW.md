# Revue des tests communautaires

Les références ont été consultées pour guider la stratégie de tests; aucun code de ces
référentiels n’a été copié.

## Références examinées

- [`kchaouki/JAVA_pool`](https://github.com/kchaouki/JAVA_pool/tree/d42732bb865ef23664b4d5e807ad75d4a7879ad1/Module06) — tests JUnit 5 / HSQLDB / Mockito dans Module06 `ex00`–`ex03`.
- [`Dahuum/Java_Module_06`](https://github.com/Dahuum/Java_Module_06/tree/8d1dde74e239283fb2b61d5198d0b539de6b0385) — travail de module publié en août 2025; le commit de tête annonce 35 tests. Les tests `ex03` ont été lus pour comparer la couverture des cas d’authentification et du CRUD.

## Ce que ces suites apportent

- Tests paramétrés pour nombres premiers/composés/invalides et données CSV pour les
  sommes de chiffres.
- Base HSQLDB réinitialisée par test, opérations CRUD du dépôt JDBC, et service
  d’authentification isolé par Mockito.
- La suite Dahuum couvre en plus `findById` absent, la suppression observable et le
  cas `AlreadyAuthenticatedException`.

## Lacunes observées à ne pas reproduire

- Dans la suite Kchaouki, `testDelete` annule l’observation en assignant `null` à la
  variable puis en vérifiant cette variable; l’assertion passerait même si la suppression
  échouait. La version Dahuum vérifie au contraire `findById` et le nombre de lignes.
- Les tests de `NumberWorker` publiés ciblent surtout de petits exemples. Ils ne couvrent
  pas l’itération du sujet Module00, les grandes bornes d’`int`, les sommes de chiffres
  négatives, ni des propriétés sur une large plage.
- Le test de `DataSource` ne vérifie que la présence d’une connexion; il ne valide pas
  l’initialisation du schéma ni les données attendues.
- Les tests du service ne suffisent pas à vérifier les transitions d’état, les interactions
  interdites, les exceptions propagées et l’isolation en cas d’échec.
- Le jeu de tests du cursus officiel ne se limite pas à Module06 : CLI, structures de
  données, fichiers, concurrence, ORM, Spring, sockets et endpoints Quarkus demandent
  des tests propres à leurs contrats.

La suite de ce dépôt ajoute donc des tests de frontières, cas d’erreur, effets de bord,
rechargement après écriture, isolation entre cas et scénarios d’intégration reproductibles.
Le rapport indiquera séparément ce qui a réellement été exécuté et ce qui nécessite un
JDK/Maven/PostgreSQL/Docker absent de l’environnement.

## FWA Cinema ex00–ex02

`fwa_cinema/` contient des tests JUnit 5 sur H2 pour l’inscription, la normalisation de
l’e-mail, l’unicité, BCrypt, l’authentification, l’initialisation Spring/SQL, les filtres
d’autorisation et CSRF, l’historique par IP, la validation réelle des PNG/JPEG, la
limite de taille, l’unicité des noms, l’isolation par propriétaire, le rejet de chemins
et le nettoyage d’un fichier si l’écriture DB échoue. Ils ciblent les contrats décrits
dans le PDF retenu; aucune suite d’évaluation FWA officielle n’a été trouvée.

Le candidat communautaire [`somethingthaticantdecide/FWA` au commit
`17c7b8a04aa378967482d3f2dfd15ecd3a2e6fb8`](https://github.com/somethingthaticantdecide/FWA/tree/17c7b8a04aa378967482d3f2dfd15ecd3a2e6fb8)
contient six tests JUnit 4/Mockito répartis entre `SignInServletTest` et
`SignUpServletTest`. Ils portent surtout sur ces deux servlets; ils ne couvrent pas
suffisamment les filtres, JSP, persistance ou uploads et ne constituent pas un oracle
officiel. Le script `fwa_cinema/tests/run_community_tests.sh` clone cette révision précise
dans un répertoire temporaire puis lance `mvn clean test`.

Ces nouveaux tests sont écrits mais pas encore exécutés : l’environnement courant ne
contient ni JDK (`java`/`javac`) ni Maven. Pour les lancer :

```sh
cd piscine_java/fwa_cinema && mvn clean verify
```

Ils ne sont donc pas présentés comme passants tant que cette commande n’a pas été exécutée.
