# Principes de conception appliqués à Kilasy

Travail réalisé avec l'IA (Claude Code), à partir des leçons du chapitre 2 : dépendances, cohésion, couplage, Déméter, SOLID et composition.

## 1. Méthode

1. **Filet de sécurité.** Enregistrer le comportement de l'application avant de modifier le code.
2. **Diagnostic.** Passer le code à la grille de conception.
3. **Correction.** Corriger seulement les problèmes constatés, pas ceux qu'on imagine.
4. **Vérification.** Comparer le comportement avant et après.

## 2. Combien d'acteurs peuvent demander de modifier la notation ?

| Acteur | Ce qu'il peut demander | Classe concernée |
| --- | --- | --- |
| Enseignants | Règles de notation et de pénalité | `GradingService`, `GradeRules` |
| Scolarité | Format de l'export | `GradeExport` |
| Communication | Contenu et canal des notifications | `EmailGradeNotifier`, `SmsGradeNotifier` |

La notification était déjà séparée. La notation était encore dans `SubmissionController`, avec le HTTP et le SQL.

## 3. La grille de conception

| Question | Avant | Maintenant |
| --- | --- | --- |
| **Cohésion** : une seule raison de changer ? | `SubmissionController` notait, lisait la base et répondait en HTTP | `GradingService` ne s'occupe que de la notation |
| **Couplage** : combien de classes modifier ? | Une colonne renommée dans `submission` touchait le contrôleur, le relevé et l'export | Seulement `JdbcSubmissionRepository` |
| **Déméter** : traverse-t-on la structure interne d'autres objets ? | Le retard et la note étaient recalculés à partir de lignes SQL | On demande `submission.isLate()` et `submission.grade()` |
| **Ouvert/fermé** : ajouter une variante oblige-t-il à modifier du code qui marche ? | Déjà respecté pour les canaux | Un nouveau canal implémente `GradeNotifier` : `GradingService` ne change pas |
| **Substitution** : un sous-type remplace-t-il son parent sans surprise ? | Déjà respecté | Pas de `TimedExercise` qui hérite d'`Exercise` : on utilise la composition (partie 5) |
| **Interfaces** : un client dépend-il de méthodes inutilisées ? | Le relevé et l'export recevaient tout `JdbcTemplate` | Le relevé ne voit que `StudentSubmissions`, l'export que `ExportedSubmissions` |
| **Dépendances** : le métier dépend-il de détails techniques ? | La notation dépendait de `JdbcTemplate` | `GradingService` ne connaît que des abstractions |
| **Proportion** : besoin réel ou imaginé ? | – | Voir la partie 7 |

## 4. L'inversion des dépendances

```
Avant :      SubmissionController (notation)  -->  JdbcTemplate

Maintenant : GradingService  -->  SubmissionRepository (interface)
                                        ^
                                        |  implémente
                                 JdbcSubmissionRepository  -->  JdbcTemplate
```

Le métier définit l'interface, dans `application`. Le détail technique s'y conforme, dans `infrastructure`. La flèche remonte vers le métier.

Pour la notification, c'est le métier qui parle, avec son vocabulaire : `gradePublished(Student student, Grade grade)`. `GradingService` ne sait pas combien de canaux existent ni lesquels : `GradeNotifications` implémente aussi `GradeNotifier` et transmet à chacun.

Ce n'est pas la même chose que l'injection : Spring injectait déjà `JdbcTemplate`, mais la notation en dépendait quand même.

**Bénéfice concret :** `GradingServiceTest` teste la notation sans base de données ni serveur mail, avec un `RecordingNotifier` qui enregistre les appels, comme dans le cours.

## 5. La composition appliquée au changement 3

| Élément | Rôle |
| --- | --- |
| `SubmissionWindow` | Interface : `isLate(submittedAt)` |
| `FixedDeadline` | En retard après le jour de l'échéance |
| `TimeLimit` | En retard quand la durée est dépassée depuis le démarrage |

Un exercice a des fenêtres, au lieu d'être une sorte particulière d'exercice. Il peut donc être à la fois minuté et soumis à une échéance :

- dépasser l'échéance donne une pénalité ;
- dépasser la durée fait refuser la soumission.

Chaque fenêtre se teste seule, avec de simples dates (`SubmissionWindowTest`).

**Un détail change :** une soumission envoyée pendant la première minute après minuit, le lendemain de l'échéance, est maintenant en retard. Avant, le calcul en minutes ne la comptait pas. La formule est celle du cours : `submittedAt.toLocalDate().isAfter(deadline)`.

## 6. Pourquoi le SQL a changé

**Les requêtes Java** ont été déplacées dans `infrastructure` à cause du principe D : changer de base de données ne doit pas obliger à modifier la notation, le relevé ou l'export.

En les déplaçant, `SELECT max(id)` a été remplacé par `INSERT ... RETURNING id`. Ce point ne vient pas des leçons : il corrige un bug, car deux soumissions simultanées pouvaient échanger leurs identifiants.

**Le fichier `schema.sql`** n'a pas été modifié pendant ce travail. Ses changements viennent du changement 3 (exercices minutés) : échéance facultative, colonne `duration_minutes` et table `exercise_start`. Une base créée avant le changement 3 doit être recréée.

## 7. Proportion : ce qui n'a pas été fait

- **Export PDF :** non prévu. Le besoin n'est pas constaté.
- **`StudentController` :** il garde une requête simple pour lister les étudiants, car elle ne contient aucune règle métier.
- **Soumission et création d'exercice :** leurs vérifications restent dans les contrôleurs. C'est une limite de ce travail.

`StudentRepository` n'est pas nommé dans le cours : c'est le principe D appliqué aux étudiants.

## 8. Fichiers

| Action | Fichiers |
| --- | --- |
| Créés | `GradingService`, `SubmissionRepository`, `StudentSubmissions`, `ExportedSubmissions`, `StudentRepository`, `Submission`, `Student`, `Grade`, `FixedDeadline`, `TimeLimit`, `JdbcSubmissionRepository`, `JdbcStudentRepository`, `GradingServiceTest` |
| Modifiés | `SubmissionController`, `ExerciseController`, `Exercise`, `GradeReport`, `SubmissionWindow`, `GradeRules`, `GradeNotifier`, `GradeNotifications`, `EmailGradeNotifier`, `JdbcExerciseRepository` |
| Tests adaptés | `SubmissionWindowTest`, `GradeRulesTest`, `GradeNotificationsTest` |
| Renommés | `CsvExport` devient `GradeExport`, `SmsLogGradeNotifier` devient `SmsGradeNotifier` |
| Supprimé | `GradePublished`, remplacé par `Student` et `Grade` |

## 9. Vérification

- 83 réponses HTTP comparées avant et après : même contenu, ainsi que les emails et les SMS.
- Les 15 tests passent, dont 2 nouveaux pour la notation.

## 10. Est-ce que ces choix réduisent le coût du prochain changement ?

| Prochain changement | Ce qu'il faut toucher |
| --- | --- |
| Ajouter WhatsApp | Une nouvelle classe |
| Changer le texte de l'email | `EmailGradeNotifier` |
| Changer la pénalité | `GradeRules` |
| Ajouter un créneau d'examen | Une nouvelle classe qui implémente `SubmissionWindow`, puis son utilisation dans `Exercise` |
| Changer le format de l'export | `GradeExport` |
| Changer la lecture des soumissions en base | `JdbcSubmissionRepository` |
