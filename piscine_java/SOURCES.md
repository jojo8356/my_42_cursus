# Source de référence et périmètre

## Piscine Java standard

La référence de travail est l’ensemble public des dix sujets anglais `Module00` à
`Module09`, tous marqués **Version 1.00** dans les PDF. Les copies consultées sont
celles du commit [`d42732bb865ef23664b4d5e807ad75d4a7879ad1`](https://github.com/kchaouki/JAVA_pool/tree/d42732bb865ef23664b4d5e807ad75d4a7879ad1), dans le dépôt
communautaire [`kchaouki/JAVA_pool`](https://github.com/kchaouki/JAVA_pool). Les métadonnées
PDF situent la compilation des sujets entre le 1er et le 5 mars 2023.

| Module | Sujet | Exercices |
|---|---|---:|
| 00 | Types primitifs, entrées/sorties, chaînes et tableaux | 6 |
| 01 | POO, collections et transferts bancaires | 6 |
| 02 | E/S, fichiers et système de fichiers | 3 |
| 03 | Threads | 4 |
| 04 | Packages, JAR et bibliothèques externes | 3 |
| 05 | PostgreSQL et JDBC | 5 |
| 06 | JUnit 5, HSQLDB et Mockito | 4 |
| 07 | Réflexion, annotations et mini-ORM | 3 |
| 08 | Spring | 3 |
| 09 | Sockets | 3 |
| **Total** |  | **40** |

**Limite d’autorité :** ce dépôt est un dépôt d’élève, sans licence déclarée; les PDF
ne portent pas de licence de redistribution vérifiée. Je ne les recopie donc pas dans
ce dépôt. Les liens et empreintes ci-dessous permettent de retrouver la même source.
Je n’ai pas établi de lien vers une publication officielle 42/1337, ni de preuve qu’il
s’agisse de la dernière révision officielle. Il s’agit de l’ensemble public le plus complet
que j’ai pu vérifier, pas d’une certification d’officialité ou d’actualité. Aucun des dix
PDF ne contient de section/exercice explicitement intitulé « Bonus ».

### Fichiers source et SHA-256

- `Module00/en.subject.pdf` — `49fe178500b360360fbed1f2a83b44857e20b434468d1e2cf17a494924cf7390`
- `Module01/en.subject.pdf` — `dfb90616de9b7f0c191e9623d5b72ee9d4a6cc72955257490283535f8fb71383`
- `Module02/en.subject.pdf` — `27a973087c9321e923afbc9618e27a0b0ddebd6e789be92fbb885c1d84ebadef`
- `Module03/en.subject (1).pdf` — `8ed8dcd3b17db58506452af4b3ac831bd14a206a55edeacee44908b8834b7ee9`
- `Module04/en.subject.pdf` — `ae2a5653d90cd5f4d0e201a6c0e10532c3e51cd0815af7cab0a62c5db167faf1`
- `Module05/en.subject (1).pdf` — `7e8d5159970fc1c5032b29d2512f301a8f7407140646ae2696f88794b34245dc`
- `Module06/en.subject.pdf` — `dbd93226172c7c463e5aa41d84721c88e535ae8325975efc3fc54deea6c6f9b0`
- `Module07/en.subject.pdf` — `283650258bce328062482c11b3c1e8c3859f2615520b173824288a705c4be74b`
- `Module08/en.subject (1).pdf` — `a4b2cf7ea9902e23fad7d250e6bd5607d795ef3dc1ce8e85a8736860ffae53f9`
- `Module09/en.subject.pdf` — `6e469a7e2464554f1288233fede90511a0110381abe9124cb6d5f79f54cd2226`

## FWA Cinema — sujet de travail sélectionné

À la demande de l’utilisateur, la référence de travail est le fichier [`FWA2.pdf`](https://github.com/TheoM-e/All-42-subject/blob/main/pdf/Fo..%20-%3E%20Get../FWA2.pdf) du dépôt communautaire [`TheoM-e/All-42-subject`](https://github.com/TheoM-e/All-42-subject), commit [`e1624806e114c36deb4e072d029eb00a25ecdb2e`](https://github.com/TheoM-e/All-42-subject/commit/e1624806e114c36deb4e072d029eb00a25ecdb2e). La copie locale de travail reste exclue de Git sous `piscine_java/research/`.

- FWA2 : 12 pages, PDF SHA-256 `7b3a8b7d205476de941d51ed9be46ffcbd6c3f661b4a1f34833dbdb146d400c4`, Git blob `97fb571c7810a847a91cde0d3863033db6524052`.
- `FWA1.pdf` a le même Git blob SHA que `FWA2.pdf` : ce sont des copies binaires identiques.
- Le fichier frère `FWA.pdf` correspond à la copie de secours déjà examinée, explicitement marquée « Version: 1 »; son PDF a une date de création plus récente (23 mai 2022) que FWA2 (13 février 2021). Les exigences extraites sont sémantiquement les mêmes; la différence visible est le libellé Version 1 et des différences de composition/encodage.
- FWA2 est retenu comme référence de travail parce que l’utilisateur a demandé le fichier portant le suffixe le plus élevé. La numérotation du miroir ne prouve toutefois pas la chronologie. Le dépôt est un miroir communautaire sans licence déclarée et son officialité, ses droits de redistribution et son actualité n’ont pas été indépendamment établis.
- Le sujet couvre ex00–ex02, Java 1.8, WAR/Maven/Tomcat, JdbcTemplate, BCrypt, ServletContextListener, filtre d’authentification, profil JSP, historique des connexions et upload d’images. Aucune section bonus/extra-credit explicite n’apparaît dans le texte extrait.
- Incohérence à traiter explicitement : la liste des champs d’inscription omet l’e-mail alors que l’authentification et le profil l’exigent.

Aucune suite officielle ou suite d’évaluation FWA fiable n’a été trouvée. Un candidat
communautaire est épinglé pour comparaison : [`somethingthaticantdecide/FWA` au commit
`17c7b8a04aa378967482d3f2dfd15ecd3a2e6fb8`](https://github.com/somethingthaticantdecide/FWA/tree/17c7b8a04aa378967482d3f2dfd15ecd3a2e6fb8).
Il contient six tests JUnit 4/Mockito dans `SignInServletTest` et `SignUpServletTest`,
centrés sur les servlets de connexion/inscription; ce n’est ni un testeur officiel ni un
oracle complet (pas de couverture adéquate du filtre, du JSP, de la base ou des uploads).
Le script `piscine_java/fwa_cinema/tests/run_community_tests.sh` le clone à ce commit dans
un dossier temporaire et lance `mvn clean test`. Le runner global l’exécute sous
l’identifiant `fwa_community`; `fwa_cinema` lance nos trois projets. La validation du
projet doit aussi reposer sur nos tests conçus pour les exigences du sujet, avec toute
limite d’exécution signalée.

## Extension Quarkus retenue

À la demande de l’utilisateur, le périmètre ajoute les modules **Q00–Q07** du dépôt
communautaire MIT [`Luceva2002/Piscine_42_Java_Quarkus`](https://github.com/Luceva2002/Piscine_42_Java_Quarkus),
au commit [`71edf3ca1fc1de2362dbe47336b2162efe81c22b`](https://github.com/Luceva2002/Piscine_42_Java_Quarkus/tree/71edf3ca1fc1de2362dbe47336b2162efe81c22b), daté du 4 novembre 2026. Cette piste est une
extension communautaire, **pas un sujet officiel de Piscine Java**. Le dépôt contient
aussi une piste Java J00–J09 distincte; elle n’est pas dupliquée ici, puisque le cursus
standard Module00–09 constitue déjà le socle retenu.

| Extension | Thème | Exercices décrits |
|---|---|---:|
| Q00 | REST sans DB | 6 |
| Q01 | CDI, services, configuration et erreurs | 5 |
| Q02 | Flyway et PgPool réactif | 7 |
| Q03 | Mutiny | 6 |
| Q04 | Transactions | 4 |
| Q05 | OIDC et rôles | 5 |
| Q06 | Uploads et exports de fichiers | 5 |
| Q07 | Tests et mini-`AdminResource` | 4 + projet final |

Les pages Quarkus contiennent également des fragments de correction; elles sont
utilisées comme cahier des charges et pour vérifier le périmètre, sans reprendre de
solutions d’élèves. Les énoncés complets restent consultables dans le dépôt source.
