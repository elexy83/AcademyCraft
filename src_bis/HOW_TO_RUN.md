# Lancer AcademyCraft (Fabric 1.21.1)

## Prérequis

| Outil | Version requise |
|-------|----------------|
| Java | 21 (JBR d'IntelliJ — **obligatoire**) |
| Minecraft | 1.21.1 |
| Fabric Loader | 0.16.9+ |
| Fabric API | 0.106.0+1.21.1 |

---

## 1. Configurer JAVA_HOME (Indispensable)

Gradle et Fabric 1.21.1 nécessitent **Java 21**. Le JDK système par défaut est souvent trop ancien.
Utilise le chemin vers le JBR (JetBrains Runtime) inclus avec IntelliJ IDEA.

**PowerShell (à exécuter au début de chaque session) :**
```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.2.5\jbr"
```

---

## 2. Générer les ressources (DataGen)

**Cette étape est cruciale** pour générer les fichiers JSON (modèles 3D, textures, recettes, langues) à partir du code Java. Si vous ne le faites pas, les blocs/items seront invisibles ou en "damier rose/noir".

```powershell
Set-Location "C:\Users\willi\IdeaProjects\AcademyCraft\src_bis"
.\gradlew.bat runDatagen
```

Les fichiers générés apparaîtront dans `src_bis/src/main/generated`.

---

## 3. Compiler le mod

Pour vérifier que tout le code est correct sans lancer le jeu :

```powershell
.\gradlew.bat classes
```

---

## 4. Lancer Minecraft avec le mod (Client)

C'est la commande principale pour tester le portage en direct :

```powershell
.\gradlew.bat runClient
```

---

## 5. Guide de démarrage rapide en jeu (Progression)

Pour tester la boucle de gameplay **Electromaster** implémentée :

1.  **Craft** : Fabrique un `Machine Frame` puis un `Solar Generator` et un `Ability Developer`.
2.  **Énergie** : Place le `Solar Generator` sous le soleil. Mets une batterie (`Energy Unit`) dedans pour la charger.
3.  **Éveil (Awaken)** : Place l' `Ability Developer`. Mets la batterie chargée dedans. Clique sur le bouton **"AWAKEN"** dans l'interface.
4.  **Esper** : Tu es maintenant un **Electromaster** de Niveau 1 !
5.  **Terminal** : Appuie sur **ALT GAUCHE** pour ouvrir ton Terminal (Smartphone). 
    *   *Note* : Si tu ne l'as pas, donne-toi l'item `Terminal Installer` et fais un clic droit.
6.  **Capacités** : Utilise les touches **1, 2, 3, 4, 5** (au dessus d'AZERTY) pour activer tes pouvoirs d'éclair.

---

## 6. Depuis IntelliJ IDEA

1.  Ouvre le dossier `src_bis/` comme un projet Gradle.
2.  Dans l'onglet **Gradle** (à droite), sous `academy > fabric` :
    *   Double-clique sur `runClient` pour lancer le jeu.
    *   Double-clique sur `runDatagen` si tu as modifié des recettes ou des blocs.

---

## Dépannage

| Problème | Solution |
|----------|----------|
| Blocs/Items invisibles | Relance `.\gradlew.bat runDatagen` |
| `JAVA_HOME` error | Vérifie que le chemin vers le JBR d'IntelliJ est correct dans ton PowerShell. |
| Touche Alt ne marche pas | Vérifie tes contrôles dans Options > Controls > Keybinds (Catégorie AcademyCraft). |
