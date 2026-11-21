# Lancer AcademyCraft (Fabric 1.21.1, port v2)

## Prérequis

| Outil | Version |
|-------|---------|
| Java | 21 (`C:\Users\willi\.jdks\ms-21.0.11`) |
| Minecraft | 1.21.1 |
| Fabric Loader | 0.16.9+ |
| Fabric API | 0.106.0+1.21.1 |

Il n'y a plus d'étape DataGen : les ressources (modèles, langues, sons, GUI XML…) sont celles de l'original,
copiées dans `src/main/resources`.

## Compiler

```powershell
powershell -File tools/compile.ps1
python -I tools/errs.py --count
```

Le log complet est dans `%TEMP%\ac_compile.log`.

## Lancer le jeu (client de développement)

```powershell
$env:JAVA_HOME = "C:\Users\willi\.jdks\ms-21.0.11"
Set-Location "C:\Users\willi\IdeaProjects\AcademyCraft\src_bis"
.\gradlew.bat runClient
```

## Tester Electromaster (jalon M1)

Dans un monde avec les commandes autorisées (cheats) :

```
/aim cat electromaster
/aim level 5
/aim learn_all
/aim fullcp
```

Puis ouvrir l'édition des presets (touche N), placer les compétences, activer les capacités (touche V) et utiliser
les touches de compétence. `/aim help` liste les sous-commandes.

Notes :
- Les mondes de test de l'ancien port (`run/saves`) contiennent des blocs v1 qui n'existent plus : créer un nouveau monde.
- `config/academy.cfg` est régénéré au premier lancement (listes de blocs/entités métalliques d'Electromaster, etc.).
