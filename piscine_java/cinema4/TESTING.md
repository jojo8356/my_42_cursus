# Tests et comparaison — Cinema4

## Commandes de validation

Sur une machine munie d’un JDK 8 et de Maven :

```sh
mvn clean verify
```

Cela compile les sources, exécute les tests JUnit 5 et construit les trois WAR. Pour exécuter seulement les tests du module partagé :

```sh
mvn -pl core test
```

Les rapports Surefire sont sous `core/target/surefire-reports/`. Cette validation Maven reste à faire dans un environnement équipé : aucune exécution de test n’est revendiquée dans ce dépôt pour l’environnement courant.

## Couverture automatisée écrite

| Niveau | Vérifications principales |
| --- | --- |
| Unitaires — salles, films, séances | bornes, chaînes vides/trop longues, doublons, références manquantes, prix, dates passées, créneaux déjà occupés |
| Unitaires — chat et identité | contenu vide/trop long, UUID invalide, canonicalisation, cookie HTTP/HTTPS, identité absente sur STOMP |
| Unitaires — CSRF | création/réutilisation du jeton, comparaison résistante au timing, jeton falsifié ou d’une autre session, absence de création de session lors de la vérification |
| Unitaires — images | PNG/JPEG réels, détection du type plutôt que de l’extension, tailles/dimensions, fichier corrompu, nom unique, nettoyage, traversal et symlink |
| HTTP (MockMvc) | rendu des pages, schéma JSON Ajax, recherche insensible à la casse et échappement des jokers, détail/404, CSRF, échappement HTML, headers, upload et restitution d’image, historique IP/horodatage, limite des 20 messages |
| Persistance | messages de chat retrouvés après fermeture puis réouverture de l’application sur la même base H2 fichier |

Les tests vivent dans `core/src/test/java/edu/school21/cinema/`. Ils sont écrits, mais doivent encore être compilés et exécutés avec `mvn clean verify`; la vérification syntaxique seule ne garantit ni les signatures d’API, ni la configuration Spring/Hibernate, ni le comportement des requêtes.

## Recherche de tests/sujets d’élèves

Le PDF du sujet est la référence fonctionnelle. Plusieurs solutions publiques du même sujet ont été consultées pour comparer les parcours et conventions, sans reprendre leur code :

- [ssbaytri/Cinema](https://github.com/ssbaytri/Cinema) ;
- [rbiodies/Cinema](https://github.com/rbiodies/Cinema) ;
- [AdmiralXy/42cinema](https://github.com/AdmiralXy/42cinema).

Aucune suite de tests communautaire ou officielle n’a été repérée dans les arbres consultés. Rien ne permet d’établir que ces dépôts sont ceux des « meilleurs élèves » ; ils sont donc des exemples publics de solutions, pas des références de notation. La matrice ci-dessus est indépendante et déduite des exigences du PDF et des risques applicatifs. Aucun test n’est présenté comme venant de l’école ou comme officiel.
