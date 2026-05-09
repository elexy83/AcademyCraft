# Lancer AcademyCraft (Fabric 1.21.1)

## Prérequis

| Outil | Version requise |
|-------|----------------|
| Java | 21 (JBR d'IntelliJ — **pas** le JDK système) |
| Minecraft | 1.21.1 |
| Fabric Loader | 0.16.9+ |
| Fabric API | 0.106.0+1.21.1 |

---

## 1. Configurer JAVA_HOME (obligatoire)

Le JDK système (`C:\Program Files\Java\jdk1.8.0_131`) est trop vieux pour Gradle 8.8.
Il faut utiliser le JBR bundlé avec IntelliJ IDEA :

**PowerShell (à faire avant chaque commande gradle) :**
```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.2.5\jbr"
```

Pour rendre ça permanent dans la session, ajoute cette ligne à ton profil PowerShell
(`$PROFILE`) ou configure JAVA_HOME dans les variables d'environnement Windows.

---

## 2. Compiler le mod

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.2.5\jbr"
Set-Location "C:\Users\willi\IdeaProjects\AcademyCraft\src_bis"
.\gradlew.bat classes
```

Résultat attendu : `BUILD SUCCESSFUL`

---

## 3. Lancer Minecraft avec le mod (client)

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.2.5\jbr"
Set-Location "C:\Users\willi\IdeaProjects\AcademyCraft\src_bis"
.\gradlew.bat runClient
```

Lance une instance Minecraft 1.21.1 + Fabric avec le mod chargé automatiquement.
Le jeu s'ouvre dans une fenêtre normale.

---

## 4. Lancer un serveur dédié (serveur de test)

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.2.5\jbr"
Set-Location "C:\Users\willi\IdeaProjects\AcademyCraft\src_bis"
.\gradlew.bat runServer
```

Accepte l'EULA automatiquement la première fois en créant
`run/eula.txt` avec le contenu `eula=true` avant de relancer.

---

## 5. Depuis IntelliJ IDEA

1. Ouvre le projet `src_bis/` comme projet Gradle séparé
   (File → Open → sélectionne `src_bis/build.gradle`)
2. Laisse Gradle synchroniser (peut prendre quelques minutes la première fois)
3. Dans le panneau Gradle (à droite) :
   - `Tasks → fabric → runClient` pour lancer le client
   - `Tasks → fabric → runServer` pour le serveur
   - `Tasks → build → classes` pour compiler seulement

> **Note :** Si IntelliJ affiche des erreurs rouges mais que `gradlew classes`
> réussit, fais File → Invalidate Caches → Invalidate and Restart.

---

## 6. Construire le fichier JAR final

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.2.5\jbr"
Set-Location "C:\Users\willi\IdeaProjects\AcademyCraft\src_bis"
.\gradlew.bat build
```

Le JAR remappé se trouve dans :
`src_bis/build/libs/AcademyCraft-Fabric-1.1.3-fabric.jar`

Copie ce JAR dans le dossier `mods/` de ton profil Fabric 1.21.1.

---

## 7. Installer manuellement dans un profil Fabric existant

1. Installe [Fabric Loader 0.16.9+](https://fabricmc.net/use/) pour Minecraft 1.21.1
2. Télécharge [Fabric API 0.106.0+1.21.1](https://modrinth.com/mod/fabric-api)
3. Place les deux JARs dans `.minecraft/mods/`
4. Lance via le launcher Minecraft avec le profil Fabric 1.21.1

---

## Dépannage

| Problème | Solution |
|----------|----------|
| `Could not find tools.jar` | JAVA_HOME pointe vers un JRE, pas un JDK — utilise le JBR d'IntelliJ |
| `SSL peer shut down incorrectly` | Même cause : JDK 8 avec vieux certificats SSL — utilise le JBR |
| `BUILD FAILED: Compilation failed` | Lance `.\gradlew.bat classes` pour voir les erreurs Java |
| `eula.txt` manquant | Crée `src_bis/run/eula.txt` avec `eula=true` |
| Crash au démarrage `ClassNotFoundException` | Le JAR est peut-être l'intermédiaire non-remappé — utilise `build` pas `jar` |
