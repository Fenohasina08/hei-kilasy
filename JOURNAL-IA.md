# Journal IA — Kilasy

Outil utilisé : DeepSeek V4.1 Flash Free, via OpenCode.

## Changement : pénalité de retard (C1)

### Échange 1 — compréhension du besoin

Demande : « Voici le contexte de l'exercice C1. Comprends la demande du client et explique ce que tu as compris. »

Proposition :
- Appliquer une pénalité de 10 % par jour de retard entamé, plafonnée à 50 %.
- Formule : `note_finale = max(0, note_brute × (1 − min(0,10 × jours_de_retard, 0,50)))`, avec `note_brute = raw_points / max_points × 20`.
- Centraliser le calcul dans un nouveau composant `GradeCalculator`.
- Utiliser ce calcul dans la correction, le relevé de notes, l'export CSV et l'e-mail.
- Arrondir une seule fois à une décimale, au demi-supérieur, pour corriger l'incohérence existante entre le CSV (troncature) et le relevé (arrondi).
- Conserver la définition actuelle du retard : une soumission le jour de l'échéance reste à l'heure ; le premier jour de retard est le jour calendaire suivant.
- Aucun changement de schéma : la pénalité est dérivée de `submitted_at`, `deadline`, `raw_points` et `max_points`.

Décision : formule, calcul unique et arrondi gardés. Création d'un nouveau fichier de code refusée après lecture des consignes générales (voir échange 2).

Pourquoi : le calcul est correct et les exemples de démonstration sont reproduits. En revanche, la consigne du module interdit de réorganiser le code et de créer de nouveaux fichiers de code.

Vérification : non applicable à ce stade, C1 n'est pas encore implémenté.

### Échange 2 — consignes générales du module

Demande : « Prends en compte les consignes générales : pas de réorganisation, uniquement les fichiers existants, et journal IA après chaque exercice. Crée le fichier de journal. »

Proposition :
- Créer `JOURNAL-IA.md`.
- Adapter le plan C1 : placer le calcul partagé dans un fichier existant, par exemple `GradeReport`, et l'appeler depuis `SubmissionController` et `CsvExport`.
- Ne créer aucun nouveau fichier Java et ne déplacer aucun code existant.

Décision : gardé.

Pourquoi : cela respecte l'interdiction de réorganiser tout en évitant trois calculs divergents. Le besoin d'un calcul partagé illustre justement l'intérêt d'un service dédié, mais ce module sert à comprendre le problème, pas encore à le corriger.

Vérification : `JOURNAL-IA.md` créé. Implémentation et tests de C1 à faire.

## Analyse du code existant

Demande : comprendre où sont stockées les soumissions, la date limite et la date de remise, où la note est calculée, comment fonctionnent le relevé de notes et l'export CSV, et quels mois apparaissent dans les données.

### Soumissions des étudiants

Dans la base PostgreSQL `kilasy` (configurée dans `src/main/resources/application.properties:4-6`), table **`submission`** définie dans `src/main/resources/schema.sql:30-42` :

- `content` : le code rendu ;
- `repo_url` : le lien GitHub ;
- `submitted_at` : la date et l'heure de remise ;
- `raw_points`, `feedback`, `graded_at` : la correction ;
- contrainte `UNIQUE (exercise_id, student_id)` : une seule soumission par étudiant et par exercice.

L'insertion se fait dans `SubmissionController.java:65-67` via `POST /exercises/{id}/submissions`. Les données de démonstration sont dans `data.sql:20-36`.

Le conteneur PostgreSQL n'a pas de volume persistant (`README.md:29`) : un `docker compose down` efface les données.

### Date limite

Dans la colonne **`exercise.deadline`**, de type `DATE NOT NULL` (`schema.sql:26`). Elle est exposée par `Exercise.java:12,54-60`.

Elle est fixée à la création de l'exercice dans `ExerciseController.java:61-72` (validation du format `AAAA-MM-JJ` et du caractère futur), puis insérée aux lignes `86-88`. Exemples dans `data.sql:14-18`.

Il n'existe pas d'endpoint de modification de cette date.

### Date de remise effective

Dans **`submission.submitted_at`**, de type `TIMESTAMP NOT NULL DEFAULT now()` (`schema.sql:37`).

Elle est renseignée côté serveur avec `LocalDateTime.now()` puis insérée explicitement (`SubmissionController.java:62,65-67`) : le client ne peut pas fournir sa propre date. Dans les données de démo, elle est codée en dur (`data.sql`).

C'est cette valeur qui sert au calcul du retard :

- `SubmissionController.java:63,97,138` ;
- `GradeReport.java:59` ;
- `CsvExport.java:26` en SQL.

La comparaison se fait **par jour calendaire** : `submittedAt.toLocalDate().isAfter(deadline)`. Une remise le jour de l'échéance, même à 23 h 59, n'est donc pas en retard. Le premier jour de retard est le lendemain.

`graded_at` (date de correction) est une colonne distincte (`schema.sql:40`), mise à jour dans `SubmissionController.java:130`.

### Calcul de la note

Les points bruts sont saisis via `PUT /submissions/{id}/grade` (`SubmissionController.java:108-166`), contrôlés entre `0` et `max_points` (`126-128`), puis stockés dans `submission.raw_points` (`130-131`).

La conversion en note sur 20 est actuellement **dupliquée à plusieurs endroits** :

| Emplacement | Calcul | Arrondi |
| --- | --- | --- |
| `GradeReport.java:64-68` | `raw_points × 20 / max_points` en `BigDecimal` | 1 décimale, `HALF_UP` |
| `SubmissionController.java:134` (correction) | `Math.round(points / max * 20 * 10) / 10.0` | 1 décimale |
| `SubmissionController.java:102` (détail soumission) | idem | 1 décimale |
| `CsvExport.java:34-39` | `raw / max × 20` en `double` | **troncature** (`Math.floor`) |

Il n'y a **aucune pénalité de retard implémentée** dans le code actuel : la note est uniquement la conversion des points bruts. Le projet C1 (pénalité de 10 % par jour, plafonnée à 50 %) reste à réaliser.

L'incohérence d'arrondi est visible par exemple avec `27.5/40` : le relevé donne `13,8`, le CSV donne `13,7`.

Après correction, un e-mail contenant la note est envoyé à l'étudiant (`SubmissionController.java:144-155`).

### Relevé de notes

Endpoint : `GET /students/{id}/transcript` → `StudentController.java:27-34` → `GradeReport.build()` (`GradeReport.java:27-85`).

1. L'étudiant est recherché par son `id` ; s'il n'existe pas, l'API renvoie `404`.
2. La requête (`GradeReport.java:34-38`) fait un `LEFT JOIN` entre **tous les exercices** et les soumissions de cet étudiant, triées par date limite.
3. Pour chaque exercice :
   - pas de soumission et échéance passée → `NON RENDU` ;
   - pas de soumission et échéance future ou du jour → `À RENDRE` ;
   - soumission non corrigée → `EN ATTENTE DE CORRECTION` ;
   - soumission corrigée → `CORRIGÉ`, avec `grade`, `feedback`, `submittedAt` et `late`.
4. La moyenne est la **moyenne simple des notes sur 20 des exercices corrigés** : `total / nombre_corrigés`, arrondie à 2 décimales (`GradeReport.java:41-42,70-71,83`). Les exercices non rendus ou non corrigés ne comptent pas. Elle vaut `null` si aucune note n'existe.

Limites actuelles : tous les exercices sont inclus, sans filtrage par promotion ou enseignant, et la moyenne n'est pas pondérée par le barème. Aucune pénalité de retard n'est appliquée.

### Export CSV

Endpoint : `GET /exports/grades.csv` → `CsvExport.java:22-55`.

- **Requête** (`24-28`) : jointure interne `submission` + `student` + `exercise`. L'export ne contient donc **que les exercices ayant au moins une soumission** ; les exercices 4 et 5 de la démo sont absents.
- **Tri** : nom de l'étudiant, puis date limite.
- **Colonnes** (`31`) :
  `reference;etudiant;email;promotion;exercice;echeance;soumis_le;en_retard;note_sur_20`
- **Séparateur** : point-virgule, pour Excel.
- **Note** : convertie sur 20, tronquée à une décimale, avec une **virgule** décimale (`34-39`). Vide si l'exercice n'est pas corrigé.
- **Retard** : calculé en SQL par `s.submitted_at::date > e.deadline` → `oui`/`non`.
- **Réponse** : `Content-Type: text/csv; charset=UTF-8`, fichier `notes-kilasy.csv` (`51-54`).

Limites : pas d'échappement des `;`, guillemets ou retours à la ligne présents dans les champs ; pas de BOM UTF-8 (accents parfois incorrects dans Excel) ; pas de colonne de moyenne, de feedback ni de statut ; arrondi différent du relevé.

### Mois présents dans les données

Le code ne fait **aucun regroupement ni extraction de mois** (pas de `EXTRACT(MONTH)`, pas de colonne « mois »). Voici les mois réellement présents dans les données de démonstration :

| Source | Mois présents |
| --- | --- |
| Échéances (`exercise.deadline`) | **novembre 2026** (3 exercices), **janvier 2027** (1), **février 2027** (1) |
| Remises (`submission.submitted_at`) | **novembre 2026** uniquement (12 soumissions) |
| Corrections (`submission.graded_at`) | **novembre 2026** uniquement (9 corrections) |
| Export CSV | **novembre 2026** uniquement, car seules les soumissions des exercices 1 à 3 existent |

Autrement dit, l'export CSV ne liste pas les mois : il liste des lignes de soumissions. Si l'on veut un export mensuel, il faudrait ajouter un regroupement ou un filtre sur `deadline` / `submitted_at`.

Vérification : lecture des fichiers Java, `schema.sql`, `data.sql`, `README.md` et `application.properties` ; aucun code modifié.

## Parcours complet d'une note

Demande : tracer le parcours d'une note, de la soumission de l'étudiant jusqu'à son affichage dans les différentes parties de l'application.

Le dépôt est une API backend : il n'y a pas de vue HTML/UI. Les « affichages » sont les réponses JSON des contrôleurs, le fichier CSV et l'e-mail. La note sur 20 n'est jamais stockée en base : seuls `raw_points`, `feedback` et `graded_at` sont persistés. Elle est recalculée à chaque lecture, dans quatre endroits différents. La pénalité C1 n'est pas encore implémentée.

### Schéma textuel

```text
ÉTUDIANT
  POST /exercises/{id}/submissions
  body: studentId, content, repoUrl
        |
        v
SubmissionController.submit()
  - vérifie étudiant, exercice, doublon
  - now = LocalDateTime.now()
  - late = now.date > exercise.deadline
  - INSERT submission (raw_points = NULL, submitted_at = now)
        |
        v
PostgreSQL : submission
  content, repo_url, submitted_at,
  raw_points = NULL, feedback = NULL, graded_at = NULL
        |
        |  ENSEIGNANT
        |  PUT /submissions/{id}/grade
        |  body: points, feedback
        v
SubmissionController.grade()
  - lit submission + exercise + student
  - valide 0 <= points <= max_points
  - UPDATE raw_points = points, feedback, graded_at = now()
  - grade = arrondi(points / max_points * 20, 1 décimale)
  - late = submitted_at.date > deadline
  - envoie l'e-mail avec ce grade
  - renvoie le JSON de correction
        |
        +--> GET /submissions/{id}
        |      SubmissionController.get()
        |      relit raw_points en base et recalcule grade
        |
        +--> GET /students/{id}/transcript
        |      StudentController.transcript()
        |      -> GradeReport.build()
        |      recalcule chaque note + la moyenne
        |
        +--> GET /exports/grades.csv
        |      CsvExport.export()
        |      relit raw_points et recalcule note_sur_20
        |
        +--> e-mail
               texte construit dans SubmissionController.grade()
               avec le grade calculé en mémoire
```

### 1. Création de la soumission

- **Fichier** : `src/main/java/hei/school/SubmissionController.java`
- **Classe / méthode** : `SubmissionController.submit(long id, Map<String,Object> body)`, lignes 32-76.
- **Reçoit** : `id` de l'exercice, `studentId`, `content` et/ou `repoUrl`.
- **Vérifications** : `studentId` obligatoire ; au moins un contenu ou un lien GitHub ; lien commençant par `https://github.com/` ; exercice et étudiant existants ; pas déjà de soumission pour ce couple.
- **Lit** : l'exercice pour `deadline` ; l'étudiant ; le nombre de soumissions existantes.
- **Calcul** : `now = LocalDateTime.now()` ; `late = now.toLocalDate().isAfter(deadline)`.
- **Écrit** : `INSERT INTO submission (exercise_id, student_id, content, repo_url, submitted_at)`. `raw_points`, `feedback` et `graded_at` restent `NULL`.
- **Produit** : réponse `201` avec `id`, `submittedAt`, `late`, `message`.
- **Remarque** : une soumission après l'échéance est acceptée ; elle est seulement marquée `late`.

### 2. Enregistrement des points bruts

Les points bruts ne sont pas saisis lors de la soumission, mais lors de la correction.

- **Fichier** : `SubmissionController.java`
- **Classe / méthode** : `SubmissionController.grade(long id, Map<String,Object> body)`, lignes 108-166.
- **Reçoit** : `points` et `feedback`.
- **Lit** : la soumission, l'exercice (`deadline`, `max_points`) et l'étudiant (`full_name`, `email`, `phone`).
- **Valide** : `points >= 0` et `points <= max_points`.
- **Écrit** : `UPDATE submission SET raw_points = ?, feedback = ?, graded_at = now() WHERE id = ?`.
- **Stockage** : `raw_points` en `NUMERIC(5,2)`, `feedback` en texte, `graded_at` en timestamp.
- **Important** : `points` est exprimé sur le barème de l'exercice (10, 20, 40…), pas sur 20. PostgreSQL arrondit `raw_points` à deux décimales.

### 3. Correction par l'enseignant

Dans `SubmissionController.grade()` :

1. lecture de la soumission et de l'exercice ;
2. validation des points ;
3. mise à jour de `raw_points`, `feedback`, `graded_at` ;
4. calcul de la note sur 20 ;
5. calcul du retard ;
6. envoi de l'e-mail ;
7. réponse JSON.

- **Calcul de la note** : `grade = Math.round(points / max_points * 20 * 10) / 10.0`
- **Calcul du retard** : `late = submittedAt.toLocalDate().isAfter(deadline)`
- **Réponse** : `200` avec `id`, `rawPoints`, `maxPoints`, `grade`, `late`, `feedback`.
- **Erreurs** : `400` si `points` manquant ou hors barème ; `404` si soumission introuvable.
- **Remarque** : le calcul utilise `points` en mémoire, pas la valeur arrondie relue depuis `raw_points`.

### 4. Calcul de la note sur 20

Formule de base : `note_sur_20 = raw_points / max_points * 20`.

Elle est implémentée quatre fois, avec des arrondis différents :

| Emplacement | Méthode | Calcul | Arrondi |
| --- | --- | --- | --- |
| `SubmissionController.java:134` | `grade()` | `Math.round(points / max * 20 * 10) / 10.0` | 1 décimale |
| `SubmissionController.java:102` | `get()` | `Math.round(raw / max * 20 * 10) / 10.0` | 1 décimale |
| `GradeReport.java:64-68` | `build()` | `raw.multiply(20).divide(max, 1, HALF_UP)` | 1 décimale, `HALF_UP` |
| `CsvExport.java:34-39` | `export()` | `raw / max * 20`, puis `Math.floor(n * 10) / 10` | troncature |

Aucune note finale n'est stockée : elle est recalculée à chaque appel.

### 5. Réponses des contrôleurs

| Endpoint | Méthode | Résultat |
| --- | --- | --- |
| `POST /exercises/{id}/submissions` | `SubmissionController.submit()` | `201` : `id`, `submittedAt`, `late`, `message` |
| `PUT /submissions/{id}/grade` | `SubmissionController.grade()` | `200` : `id`, `rawPoints`, `maxPoints`, `grade`, `late`, `feedback` |
| `GET /submissions/{id}` | `SubmissionController.get()` | `200` : détail + `rawPoints`, `grade`, `feedback` si corrigé |
| `GET /students/{id}/transcript` | `StudentController.transcript()` | `200` : relevé complet + moyenne |
| `GET /exports/grades.csv` | `CsvExport.export()` | `200` : fichier CSV |

### 6. Affichage de la note dans la correction

Il n'y a pas d'interface graphique dans le dépôt. L'affichage de la correction est la réponse JSON de `PUT /submissions/{id}/grade` et l'e-mail envoyé à l'étudiant. La réponse contient `grade` sous forme de `double` JSON, par exemple `13.8`. L'e-mail utilise la même variable `grade`, donc la même valeur calculée en mémoire.

### 7. Relevé de notes

- **Fichier** : `src/main/java/hei/school/StudentController.java`
- **Méthode** : `transcript(long id)`, lignes 27-34.
- **Délègue à** : `GradeReport.build(long studentId)`, lignes 27-85.
- **Lit** : l'étudiant ; tous les exercices avec `LEFT JOIN submission` pour cet étudiant, triés par `deadline`.
- **Pour chaque exercice** :
  - pas de soumission et échéance passée → `NON RENDU` ;
  - pas de soumission et échéance future ou du jour → `À RENDRE` ;
  - soumission non corrigée → `EN ATTENTE DE CORRECTION` ;
  - soumission corrigée → `CORRIGÉ`, avec `grade`, `feedback`, `submittedAt`, `late`.
- **Calcul de la note** : `raw_points × 20 / max_points` en `BigDecimal`, arrondi à 1 décimale, `HALF_UP`.
- **Moyenne** : somme des notes des exercices corrigés divisée par le nombre d'exercices corrigés, arrondie à 2 décimales, `HALF_UP` ; `null` si aucune note.
- **Important** : la moyenne est une moyenne simple, non pondérée par le barème. Elle utilise les notes déjà arrondies à 1 décimale.

Exemples actuels, sans pénalité C1 :

| Étudiant | Notes | Moyenne |
| --- | --- | --- |
| Alice | 16 ; 17 ; 16,5 | 16,50 |
| Bob | 16 ; non corrigé | 16,00 |
| Clara | 16 ; 14 | 15,00 |
| David | 16 ; 15 | 15,50 |
| Emma | 13,8 | 13,80 |
| Felix | non corrigé | `null` |

### 8. Export CSV

- **Fichier** : `src/main/java/hei/school/CsvExport.java`
- **Classe / méthode** : `CsvExport.export()`, lignes 22-55.
- **Requête** : jointure interne `submission` + `student` + `exercise`.
- **Conséquence** : seules les soumissions existantes sont exportées. Les étudiants n'ayant pas soumis, et les exercices sans aucune soumission, sont absents.
- **Colonnes** : `reference;etudiant;email;promotion;exercice;echeance;soumis_le;en_retard;note_sur_20`.
- **Calcul de la note** : `raw_points / max_points * 20` en `double`, troncature à 1 décimale avec `Math.floor`, virgule décimale dans le fichier.
- **Retard** : calculé en SQL par `s.submitted_at::date > e.deadline` → `oui`/`non`.
- **Note vide** si `raw_points` est `NULL`.
- **Réponse** : `Content-Type: text/csv; charset=UTF-8`, fichier `notes-kilasy.csv`.
- **Différence importante** : pour `27,5/40`, le relevé donne `13,8` mais le CSV donne `13,7`.

### 9. E-mail de correction

- **Fichier** : `SubmissionController.java`
- **Méthode** : `grade()`, lignes 141-155.
- **Données utilisées** : prénom extrait de `full_name`, `email`, `title` de l'exercice, `grade` calculé ligne 134, `feedback`.
- **Contenu** : « Ta note pour … est disponible : X/20 », puis le feedback s'il existe.
- **Envoi** : `mailSender.send(message)`.
- **Important** : l'e-mail ne relit pas la note en base. Il utilise la valeur calculée en mémoire dans `grade()`, donc la même que la réponse de correction.

### Où se font les conversions

| Conversion | Où | Entrée | Sortie | Format |
| --- | --- | --- | --- | --- |
| Saisie des points | `SubmissionController.grade()` | JSON `points` | `raw_points` en base | `NUMERIC(5,2)` |
| Points → note /20, correction | `SubmissionController.grade():134` | `points`, `max_points` | `grade` | `double`, 1 décimale |
| Points → note /20, détail | `SubmissionController.get():102` | `raw_points` en base | `grade` | `double`, 1 décimale |
| Points → note /20, relevé | `GradeReport.build():64-68` | `raw_points`, `max_points` | `grade` | `BigDecimal`, 1 décimale, `HALF_UP` |
| Points → note /20, CSV | `CsvExport.export():34-39` | `raw_points`, `max_points` | `note_sur_20` | chaîne, 1 décimale, troncature, virgule |
| Notes → moyenne | `GradeReport.build():83` | notes corrigées | `average` | `BigDecimal`, 2 décimales, `HALF_UP` |
| Affichage JSON | contrôleurs | objets Java | JSON | point décimal |
| Affichage CSV | `CsvExport` | `double` | texte | virgule décimale |
| Affichage e-mail | `SubmissionController.grade()` | `double` | texte | point décimal |

### Tableau récapitulatif

| # | Étape | Fichier / classe.method | Reçoit / lit | Produit / écrit | Calcul |
| --- | --- | --- | --- | --- | --- |
| 1 | Création de la soumission | `SubmissionController.submit()` | `studentId`, `content`, `repoUrl`, `deadline` | ligne `submission`, `submitted_at`, `late` | aucun calcul de note |
| 2 | Points bruts | `SubmissionController.grade()` | `points`, `max_points` | `raw_points`, `feedback`, `graded_at` | validation 0 à `max_points` |
| 3 | Correction | `SubmissionController.grade()` | soumission, exercice, étudiant | JSON de correction + e-mail | `points / max_points × 20` |
| 4 | Note sur 20 | quatre emplacements | `raw_points`, `max_points` | note recalculée | arrondi ou troncature selon l'emplacement |
| 5 | Réponse contrôleur | `SubmissionController.grade()` / `get()` | données en mémoire ou en base | JSON | `grade`, `rawPoints`, `late`, `feedback` |
| 6 | Affichage correction | réponse JSON + e-mail | `grade` | texte/JSON | format décimal |
| 7 | Relevé | `StudentController.transcript()` → `GradeReport.build()` | toutes les soumissions de l'étudiant | JSON du relevé | note + moyenne |
| 8 | Export CSV | `CsvExport.export()` | soumissions + étudiants + exercices | fichier CSV | note tronquée, virgule |
| 9 | E-mail | `SubmissionController.grade()` | `grade` en mémoire | message envoyé | même note que la correction |

### Points d'attention

- Quatre calculs différents de la note sur 20, avec des arrondis différents.
- Aucune note finale stockée : le relevé et le CSV recalculent à partir de `raw_points`.
- Écart CSV/relevé : `27,5/40` donne `13,8` au relevé et `13,7` au CSV.
- Écart mémoire/base : un `points` à plus de deux décimales peut donner une note différente dans la réponse de correction et dans le relevé, car PostgreSQL arrondit `raw_points` à deux décimales. Exemple : `15,549/20` → correction `15,5`, mais relevé `15,6`.
- Moyenne : elle utilise les notes déjà arrondies à 1 décimale, puis arrondit à 2 décimales.
- CSV : uniquement les soumissions existantes ; les non-rendus ne figurent pas.
- C1 : la pénalité de retard n'est pas branchée ; les valeurs ci-dessus sont donc sans pénalité.

Vérification : lecture des fichiers Java, `schema.sql`, `data.sql` et `application.properties` ; aucun code modifié.

## Analyse de l'emplacement du calcul partagé (C1)

Demande : analyser la décision de placer le calcul commun de la note pénalisée dans `GradeReport`, comparer les emplacements possibles dans les fichiers existants, et préciser comment éviter la duplication et les divergences entre correction, relevé et export CSV.

### Conclusion courte

Parmi les fichiers existants, **`GradeReport.java` est le meilleur hôte** pour la logique commune. C'est le seul composant non-contrôleur, déjà annoté `@Component`, déjà injecté dans `StudentController`, et qui contient déjà un calcul de note en `BigDecimal`.

Mais cela ne suffit pas : il faut aussi **normaliser les points bruts** et **centraliser le calcul du retard**, sinon la correction, le relevé et le CSV peuvent encore diverger.

Le meilleur design serait un `GradeCalculator` dédié, mais il est interdit par les consignes. `GradeReport` est donc le compromis le moins mauvais.

### 1. Quel fichier existant est le mieux adapté ?

`GradeReport.java` est recommandé pour les raisons suivantes :

- c'est un `@Component`, donc un bean Spring réutilisable ;
- il est déjà injecté dans `StudentController` ;
- il contient déjà la conversion `raw_points × 20 / max_points` et l'arrondi `HALF_UP` ;
- il n'a pas de responsabilité HTTP, contrairement aux contrôleurs ;
- il est déjà le point de convergence du relevé de notes ;
- il peut recevoir une méthode publique sans créer de fichier ni réorganiser le projet.

Inconvénient : son nom et sa responsabilité actuelle sont « relevé de notes », pas « calculateur de note ». Y ajouter la politique de pénalité est sémantiquement imparfait, mais acceptable dans le cadre imposé.

Les autres fichiers existants :

- **`Exercise.java`** : modèle métier contenant `maxPoints` et `deadline`. Il pourrait porter un calcul, mais il ne contient ni `raw_points` ni `submitted_at`. Les contrôleurs lisent des `Map` via `JdbcTemplate`, pas des objets `Exercise`. Il faudrait construire un `Exercise` ou appeler une méthode statique avec tous les paramètres. Moins naturel.
- **`SubmissionController.java`** : contient déjà le calcul dans `grade()` et `get()`, mais c'est un contrôleur. Faire dépendre `GradeReport` et `CsvExport` d'un contrôleur serait une mauvaise couche.
- **`CsvExport.java`** : contient le calcul CSV, mais c'est un contrôleur d'export. Même problème de couche, avec en plus une logique de formatage CSV.
- **`StudentController.java`** et **`ExerciseController.java`** : contrôleurs, donc mauvais hôtes.
- **`KilasyApplication.java`** : classe de démarrage, aucun rôle métier.
- **`GradeReport`** reste le seul composant « service » existant, même s'il est spécialisé dans le relevé.

### 2. Peut-on réellement partager cette logique entre les trois composants ?

Oui, techniquement.

- `GradeReport` est un bean Spring.
- `SubmissionController` et `CsvExport` sont aussi des beans Spring.
- Ils peuvent recevoir `GradeReport` par injection, comme le fait déjà `StudentController`.
- Il n'y a pas de cycle de dépendance : `GradeReport` ne dépend que de `JdbcTemplate`, pas des contrôleurs.
- Les trois disposent des mêmes données nécessaires : `raw_points`, `max_points`, `deadline`, `submitted_at`.

La méthode partagée peut être pure : elle n'a pas besoin d'accéder à la base. Les requêtes existantes sélectionnent déjà les colonnes utiles.

Le seul point bloquant n'est pas le partage technique, mais **l'égalité des entrées** : la correction utilise `points` en mémoire, tandis que le relevé et le CSV relisent `raw_points` en base. Il faut corriger cela.

### 3. Existe-t-il déjà une classe utilitaire ou une méthode réutilisable ?

Non.

- Il n'existe pas de `GradeCalculator`, ni de classe `Utils`, ni de service de notation.
- `GradeReport.build()` contient un calcul, mais c'est une méthode de construction de relevé complet. Elle n'est pas paramétrée pour une seule soumission et appelle la base.
- `SubmissionController.get()` contient un calcul, mais c'est un handler HTTP.
- `CsvExport.export()` contient un calcul inline, pas une méthode réutilisable.
- `Exercise` ne contient que des getters/setters.
- Il n'existe pas de classe `Submission` côté Java : seulement la table SQL.

Conclusion : **aucune méthode existante n'est directement réutilisable**. Il faut ajouter une méthode dans un fichier existant.

### 4. Comparaison des emplacements possibles

| Emplacement | Avantages | Inconvénients | Verdict |
| --- | --- | --- | --- |
| **Méthode dans `GradeReport`** | Bean existant, déjà injecté, déjà du calcul `BigDecimal`, pas de HTTP, aucun nouveau fichier | Sémantique « relevé » plutôt que « calculateur » ; dépendance des contrôleurs vers ce composant | **Meilleur compromis** |
| **Méthode dans `Exercise`** | Modèle métier, contient `max_points` et `deadline`, méthode pure possible | Ne contient pas `raw_points`/`submitted_at` ; les appelants utilisent des `Map` ; mélange modèle/API et politique de notation | Possible, mais moins pratique |
| **Méthode dans `SubmissionController`** | Calcul déjà présent dans `grade()` et `get()` | `GradeReport` et `CsvExport` dépendraient d'un contrôleur ; mauvaise séparation des couches | À éviter |
| **Méthode dans `CsvExport`** | Calcul déjà présent dans `export()` | Les autres composants dépendraient d'un contrôleur d'export ; logique CSV mélangée au calcul | À éviter |
| **Méthode dans `StudentController` ou `ExerciseController`** | Aucun | Contrôleurs sans rapport direct avec la correction | À éviter |
| **Expression SQL dans chaque requête** | Évite d'ajouter une méthode Java ; les colonnes sont déjà dans les requêtes | Formule dupliquée dans plusieurs requêtes, ou fonction/vue SQL = changement de schéma ; arrondi SQL différent de `BigDecimal` ; la correction doit récupérer le résultat après `UPDATE` | Non recommandé |
| **Nouveau `GradeCalculator`** | Meilleure séparation des responsabilités | Interdit par les consignes | Exclu |

#### Cas particulier de la méthode existante dans `GradeReport`

`GradeReport.build()` ne peut pas être réutilisée telle quelle :

- elle construit tout le relevé d'un étudiant ;
- elle fait une requête sur tous les exercices ;
- elle ne prend pas un couple `raw_points`/`submitted_at` en paramètre.

Il faut donc **ajouter une nouvelle méthode** dans `GradeReport`, puis faire appeler cette méthode par `build()`, `SubmissionController` et `CsvExport`.

#### Cas particulier du SQL

Une fonction SQL unique serait tentante, mais :

- elle constituerait un nouvel objet de schéma, donc un changement de schéma ;
- il faudrait soit la dupliquer dans les requêtes, soit modifier les requêtes existantes ;
- la correction devrait utiliser `RETURNING` ou refaire un `SELECT` pour récupérer la note ;
- les règles d'arrondi SQL et Java ne sont pas identiques ;
- le calcul serait moins testable et moins lisible.

Les requêtes existantes suffisent déjà : elles sélectionnent `raw_points`, `max_points`, `deadline` et `submitted_at`. Il vaut mieux calculer en Java.

### 5. Comment éviter de dupliquer la formule ?

Il faut une **seule méthode de calcul**, dans `GradeReport`, et supprimer les quatre calculs inline actuels.

La méthode doit centraliser :

1. la conversion des points bruts : `note_brute = raw_points / max_points × 20` ;
2. le nombre de jours de retard ;
3. la pénalité : `min(0,10 × jours_de_retard, 0,50)` ;
4. le plancher à zéro : `max(0, note_brute × (1 − pénalité))` ;
5. l'arrondi final à une décimale, `HALF_UP`.

Points importants :

- **Clamper les jours de retard à zéro.** Si on calcule naïvement `deadline → submitted_at`, une soumission en avance donne un nombre négatif, donc une pénalité négative, donc une **prime** au lieu d'une pénalité. Il faut `jours = max(0, jours)`.
- **Ne pas arrondir la note brute avant d'appliquer la pénalité.** Le code actuel de `GradeReport` arrondit la note brute à une décimale avant de l'ajouter au total. Si on réutilise cette valeur pour appliquer la pénalité, on peut obtenir un résultat différent. Exemple : base `13,75`, 30 % de retard → `9,6` si on arrondit à la fin, mais `9,7` si on arrondit la base à `13,8` avant.
- **Utiliser `BigDecimal` partout**, y compris pour la pénalité et la note finale. Éviter `double`, `Math.floor` et les arrondis implicites.
- **Définir une précision intermédiaire** pour la division `raw_points / max_points` : avec un barème non terminateur, `BigDecimal.divide` sans scale peut lever une exception. Il faut choisir un scale ou un `MathContext` suffisant.
- **Centraliser aussi le retard** : `jours_de_retard`, `late`, et éventuellement `penalty`, pour que le drapeau `late` ne soit pas recalculé différemment dans le CSV, le relevé et la correction.
- **Supprimer la formule SQL `late` du CSV** ou la remplacer par le calcul Java partagé, pour éviter deux sources de vérité.
- **Utiliser des constantes** pour `20`, `0,10` et `0,50`, afin d'éviter les valeurs magiques dispersées.

### 6. Comment éviter que correction, relevé et CSV divergent ?

La méthode commune est nécessaire, mais pas suffisante. Il faut aussi garantir que les trois appellent la méthode avec **les mêmes entrées**.

#### a. Normaliser `raw_points`

C'est le point le plus important.

- `SubmissionController.grade()` reçoit `points` en `double` et calcule la note avec cette valeur en mémoire.
- `GradeReport` et `CsvExport` relisent `raw_points` en base, où la colonne est `NUMERIC(5,2)`.

Si le professeur saisit `15,549`, PostgreSQL stocke `15,55`. La correction peut donc afficher `15,5` alors que le relevé affiche `15,6`.

Solutions possibles :

- arrondir `points` à deux décimales avant la validation, l'`UPDATE` et le calcul, puis utiliser cette valeur normalisée partout ;
- ou relire `raw_points` après l'`UPDATE` et calculer à partir de cette valeur ;
- ou utiliser `RETURNING raw_points` dans l'`UPDATE`.

Le plus simple est de normaliser `points` à deux décimales et d'utiliser cette même valeur pour la réponse, l'e-mail et la base.

#### b. Utiliser le même arrondi

- Relevé : `BigDecimal`, 1 décimale, `HALF_UP`.
- Correction : actuellement `Math.round`, 1 décimale.
- CSV : actuellement `Math.floor`, troncature.

Il faut supprimer `Math.floor` du CSV et `Math.round` des contrôleurs, et utiliser la méthode commune en `BigDecimal`.

#### c. Utiliser le même calcul de retard

Actuellement, `late` est calculé :

- dans `SubmissionController.submit()` ;
- dans `SubmissionController.get()` ;
- dans `SubmissionController.grade()` ;
- dans `GradeReport.build()` ;
- en SQL dans `CsvExport.export()`.

Il faut une seule définition :

```text
jours_de_retard = max(0, date_remise - date_limite)
late = jours_de_retard > 0
```

Une soumission le jour de l'échéance reste à l'heure. Le premier jour de retard est le lendemain.

#### d. Inclure tous les points d'affichage

Pour que « la même note » soit réellement partout, il faut aussi mettre à jour :

- `PUT /submissions/{id}/grade` : réponse de correction ;
- `GET /submissions/{id}` : détail d'une soumission ;
- `GET /students/{id}/transcript` : relevé ;
- `GET /exports/grades.csv` : export ;
- l'e-mail envoyé dans `grade()`.

Le détail `GET /submissions/{id}` est souvent oublié, mais il contient aussi une note.

#### e. Distinguer le calcul du formatage

La note numérique doit être la même ; seul le format change :

- JSON : point décimal ;
- e-mail : point décimal ;
- CSV : virgule décimale.

Le formatage doit se faire au dernier moment, pas dans la méthode de calcul.

#### f. Définir la politique de moyenne

Le relevé calcule une moyenne à partir des notes déjà arrondies à une décimale, puis arrondit à deux décimales. Si la note finale change, la moyenne change aussi.

Il faut décider explicitement :

- moyenne des notes affichées, déjà arrondies à 1 décimale (comportement actuel) ;
- ou moyenne calculée sur les valeurs exactes, puis arrondie à 2 décimales.

Les deux peuvent donner un écart, par exemple pour une seule note de `13,75` : moyenne `13,80` avec la première méthode, `13,75` avec la seconde.

#### g. Vérifier les cas limites

Il faudra comparer la même soumission dans les quatre sorties :

- 0 jour de retard ;
- 1 jour ;
- 4 jours ;
- 5 jours, seuil du plafond ;
- 6 jours et plus ;
- soumission en avance ;
- soumission le jour de l'échéance ;
- note brute à plus de deux décimales ;
- note à arrondi `.05` ;
- soumission non corrigée ;
- étudiant sans soumission.

### Recommandation argumentée

**Héberger la logique dans `GradeReport.java`**, sous forme d'une ou plusieurs méthodes publiques :

- une méthode pour les jours de retard / le drapeau `late` ;
- une méthode pour la note finale pénalisée.

Pourquoi :

- c'est le seul composant existant qui n'est pas un contrôleur ;
- il est déjà un bean Spring ;
- il contient déjà la conversion et l'arrondi `BigDecimal` ;
- il est déjà utilisé par le relevé ;
- il peut être injecté dans `SubmissionController` et `CsvExport` sans créer de cycle ;
- cela évite un nouveau fichier, interdit par les consignes.

La méthode doit être **la seule** à contenir :

- la formule de conversion ;
- le calcul des jours de retard ;
- la pénalité ;
- le plafond ;
- le plancher à zéro ;
- l'arrondi final.

Les contrôleurs ne doivent plus calculer de note : ils doivent appeler `GradeReport`, puis formater le résultat.

### Fichiers probablement modifiés

#### Certains

- **`src/main/java/hei/school/GradeReport.java`**
  - ajouter la méthode publique de calcul ;
  - refactorer `build()` pour l'utiliser ;
  - centraliser le calcul du retard.

- **`src/main/java/hei/school/SubmissionController.java`**
  - injecter `GradeReport` ;
  - utiliser la méthode dans `grade()` et `get()` ;
  - normaliser `points` à deux décimales avant l'`UPDATE` et le calcul ;
  - utiliser le même calcul de retard ;
  - faire utiliser à l'e-mail la note retournée par la méthode.

- **`src/main/java/hei/school/CsvExport.java`**
  - injecter `GradeReport` ;
  - remplacer le calcul `double`/`Math.floor` par la méthode commune ;
  - formater avec une virgule ;
  - supprimer ou aligner le calcul SQL de `late`.

#### Probablement

- **`src/main/java/hei/school/SubmissionController.java`**, méthode `submit()` : utiliser la même méthode de calcul du retard pour le champ `late`, même si aucune note n'est encore calculée.

#### Probablement pas

- **`StudentController.java`** : il délègue déjà à `GradeReport` ; aucun changement nécessaire si `build()` est refactoré.
- **`Exercise.java`** : seulement si l'on choisit l'option « méthode dans le modèle » ; ce n'est pas la recommandation.
- **`ExerciseController.java`** : aucun changement pour C1.
- **`schema.sql` / `data.sql`** : aucun changement de schéma nécessaire ; la pénalité est dérivée.
- **`pom.xml`** : aucun changement.
- **`KilasyApplication.java`** : aucun changement.

#### Documentation

- **`JOURNAL-IA.md`** : à mettre à jour après l'implémentation, avec la décision réelle et les vérifications effectuées.
- **`README.md`** : éventuellement, pour documenter la règle de pénalité si elle devient visible dans l'API.

En résumé : **`GradeReport` comme hôte, une méthode unique en `BigDecimal`, des entrées normalisées, et tous les points d'affichage branchés dessus.** C'est le compromis qui respecte le mieux les contraintes « pas de nouveau fichier, pas de réorganisation ».

Vérification : analyse statique des fichiers existants ; aucun code modifié.

## Bilan

- Fichiers de code modifiés : aucun.
- Fichiers créés : `JOURNAL-IA.md` (explicitement demandé par les consignes).
- Documentation : analyse du code existant, parcours complet d'une note et analyse de l'emplacement du calcul partagé ajoutés à ce journal.
- C1 : implémentation à venir dans les fichiers existants.
- Vérifications prévues : Alice 16, Bob 14,4, Clara 11,2, David 8 ; même note dans la correction, le relevé et l'export CSV ; aucune note négative.
