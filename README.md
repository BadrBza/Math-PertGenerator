# Generateur PERT

## Description

Ce projet Java genere des graphes PERT aleatoires, calcule les dates au plus tot/au plus tard, determine le chemin critique, et exporte le resultat au format XML (Graph Editor).

Le coeur du projet est la classe `PertGenerator`, basee sur `JGraphT`.

## Fonctionnalites

- Generation d'un graphe PERT oriente.
- Gestion des taches reelles (duree > 0) et fictives (duree = 0).
- Calcul des dates au plus tot (`delta`) et au plus tard (`phi`).
- Identification du chemin critique.
- Generation de la table des precedences.
- Export et import XML via `GraphEditorUtils`.
- Suite de tests JUnit 5 dans `src/tests`.

## Structure du projet

- `src/pert/main.java` : point d'entree.
- `src/pert/PertGenerator.java` : generation du reseau PERT et calculs.
- `src/pert/PertNode.java` : modele de noeud PERT.
- `src/pert/PertEdge.java` : modele d'arc/tache PERT.
- `src/pert/GraphEditorUtils.java` : lecture/ecriture XML.
- `src/pert/Utils.java` : utilitaires de comptage.
- `src/tests/PertGeneratorTest.java` : tests unitaires et de robustesse.
- `graphs/` : fichiers XML generes.
- `lib/` : dependances externes.

## Prerequis

- JDK 17 (teste avec `C:\java\jdk-17`).
- VS Code + extension Java, ou Eclipse.

## Dependances

Les dependances sont incluses localement dans `lib/`:

- `lib/jgrapht-core-1.5.2.jar`
- `lib/jheaps-0.14.jar`

Le projet contient aussi:

- `.classpath` (Eclipse)
- `.vscode/settings.json` et `.vscode/launch.json` (VS Code)

## Lancer le projet (VS Code)

1. Ouvrir le dossier du projet dans VS Code.
2. Si necessaire: `Java: Clean Java Language Server Workspace`.
3. Lancer la configuration: `Run pert.main (avec JGraphT)`.

## Lancer le projet (PowerShell)

Compiler:

```powershell
& 'C:\java\jdk-17\bin\javac.exe' -cp 'lib/jgrapht-core-1.5.2.jar;lib/jheaps-0.14.jar' -d bin src\pert\*.java
```

Executer:

```powershell
& 'C:\java\jdk-17\bin\java.exe' -cp 'bin;lib/jgrapht-core-1.5.2.jar;lib/jheaps-0.14.jar' pert.main
```

## Parametres du generateur

Constructeur principal:

```java
new PertGenerator(nbNodes, nbTasks, nbFictionalTasks, maxDuration)
```

Contraintes importantes:

- `nbNodes >= 2`
- `maxDuration >= 1`
- `nbFictionalTasks >= 0`
- `nbFictionalTasks <= nbTasks`
- `nbTasks + nbFictionalTasks <= nbNodes * (nbNodes - 1) / 2`

## Sortie generee

Par defaut, `main` exporte un fichier XML dans `graphs/` (ex: `graphs/mfk4.xml`).

## Tests

Les tests sont dans `src/tests/PertGeneratorTest.java`.

Depuis VS Code:

- Ouvrir le fichier de test.
- Utiliser les actions `Run Test` / `Debug Test`.

Depuis Eclipse:

- `Run As` -> `JUnit Test` sur la classe de test.

## Notes

- Le projet n'utilise pas Maven/Gradle.
- Les JAR sont references directement via `lib/`.
