# Port Fabric 1.21.1 — v2 (refonte fidèle)

Refonte démarrée le 2026-11-09. L'ancien port (approximatif) est sauvegardé dans
`C:\Users\willi\IdeaProjects\AcademyCraft_port_v1_backup` (copie complète de src_bis, sans build/run).

Sources de référence :
- Original AcademyCraft (Forge 1.12.2 + Scala) : `../src/main/{java,scala,resources}`
- LambdaLib2 v0.2.0 (la version exacte utilisée par l'original) : `C:\Users\willi\IdeaProjects\LambdaLib2-ref`

## Principe

Chaque fichier original est reporté presque ligne à ligne, au même chemin de package, en Java.
Pour que ce soit possible, on a d'abord porté une couche `cn.lambdalib2.*` qui reproduit l'API de
LambdaLib2 (et quelques API Forge) sur Fabric 1.21.1.

Tout le code est dans `src/main/java` (comme l'original : commun et client côte à côte).
Les classes qui touchent `MinecraftClient` sont isolées (classes `*Client`) quand elles sont chargées côté serveur.

## Outils (src_bis/tools)

- `python -I tools/port112.py [--force] [--ll2] <chemins relatifs>` : 1re passe mécanique 1.12→1.21
  (imports Forge→compat, EntityPlayer→PlayerEntity, NBT, posX→getX()...). Sans `--force`, n'écrase jamais.
  `--ll2` = source LambdaLib2-ref. Toujours relire / compiler ensuite.
- `powershell -File tools/compile.ps1` : compile, log non tronqué dans `%TEMP%\ac_compile.log`.
- `python -I tools/errs.py [filtre] [--count]` : résumé des erreurs javac.
- `tools/annotation_registered_classes.txt` : les 148 classes que l'original enregistrait par annotation
  (@RegEventHandler, @StateEventCallback, @RegDataPart, @RegEntity...). Sans scan de classpath, chacune doit être
  appelée explicitement (AcademyCraft / AcademyCraftClient). Les marqueurs `/* @StateEventCallback */` et
  `/* @RegEventHandler */` dans le code converti signalent ce qu'il faut câbler.
- Convention `// TODO(port): ...` pour toute dépendance vers un sous-système pas encore porté (grep pour les retrouver).
- `deferred/` : fichiers convertis mis de côté car ils dépendent d'items/énergie pas encore portés.

## Couche cn.lambdalib2 (portée, compile)

| Original | Port |
|---|---|
| `s11n.network.NetworkMessage` (+`@Listener`, `IMessageDelegate`, `staticCaller`) | identique, transport = un payload Fabric `lambdalib2:msg` |
| `s11n.network.NetworkS11n` | identique ; types inconnus envoyés par nom de classe ; dimensions = Identifier |
| `TargetPoints` / Forge `TargetPoint` | `TargetPoint(Identifier dim, x, y, z, range)` |
| `Future`, `NBTS11n`, `SerializationHelper`, `CopyHelper`, `DOMS11n` | portés tels quels (le test `ls instanceof Element` du désérialiseur Color est d'origine : avec Xerces un élément est sa propre NodeList, donc même comportement) |
| `datapart.*` | identique ; capability → `mixin.EntityMixin` (NBT `LL_EntityData`) ; `RegDataPart.Impl.register` puis `EntityData.bake()` |
| Forge EventBus | `cn.lambdalib2.event.*` (`MinecraftForge.EVENT_BUS`, `@SubscribeEvent`, `@Cancelable`, priorités) |
| Événements vanilla | `event.forge.*` postés par mixins (LivingHurt/Attack/Death/Update, PlayerTick, WakeUp(ZZ)) et callbacks Fabric |
| Forge `Configuration` | `cn.lambdalib2.config` (format .cfg, listes, doubles) |
| `util.*` | portés ; `Side` ; `RayTraceResult` forme 1.12 ; `Compat112` (expand directionnel 1.12, calculateIntercept) |
| `org.lwjgl.util.Color` | `cn.lambdalib2.util.Color` ; vecteurs LWJGL2 → JOML |
| `input.KeyManager` | GLFW (souris = -100+bouton) ; noms de touches style LWJGL2 |
| `ControlOverrider` | `mixin.client.KeyBindingMixin` bloque les touches surchargées |
| `auxgui` | `AuxGuiHandler` dessiné via `HudRenderCallback` |
| **OpenGL 1.1** | `render.legacy.GL11/GL13/GL20/GlStateManager` : émulation (pile de matrices = MatrixStack du contexte, glBegin/glEnd → Tessellator, couleurs, textures par unité, display lists) |
| Shaders GLSL 1.20 | `LegacyShaderProgram` : vrai programme GL, source traduite en GLSL 150 au chargement (attributs ac_Position/ac_UV0/ac_Color, uniforms ModelViewMat/ProjMat) |
| `render.font` | `TrueTypeFont` AWT (police système « Microsoft YaHei » comme l'original) |
| `render.obj` | OBJ parser + rendu via l'émulation |
| `cgui.*` | portés ; `CGuiScreen` → Screen, `CGuiScreenContainer` → HandledScreen ; `CGUIDocument` lit les XML d'origine |
| `vis.*` | courbes / animations portées |
| `registry.mc.gui.RegAuxGui` | `RegAuxGui.Impl.register(...)` |

**Contexte GL** : sous Fabric, rien de GL pendant `onInitializeClient` → tout passe par
`AcademyCraftClient.onClientStarted()` (ClientLifecycleEvents.CLIENT_STARTED).

## AcademyCraft (cn.academy) — état

- [x] ACConfig (Typesafe Config inclus en jar-in-jar), Resources
- [x] ability core : Controllable, Skill, Category, CategoryManager, AbilityContext, AbilityPipeline, SkillDamageSource (damage_type `academy:ac_skill`)
- [x] contexts : Context, ContextManager (local/server/client, keepalive), ClientContext, RegClientContext, ClientRuntime, KeyDelegate(s), ClientHandler
- [x] datapart : AbilityData, CPData, CooldownData, PresetData (persistance NBT corrigée)
- [x] events (ability + BlockDestroyEvent + ConfigModifyEvent) ; develop (conditions, LearningHelper, DevelopData…)
- [x] HUD : ACHud, CPBar (shaders), KeyHintUI, BackgroundMask, CurrentChargingHUD, PresetEditUI (XML)
- [x] Electromaster complet : CatElectromaster, ArcGen, MagManip, EMDamageHelper, les 7 compétences Scala traduites en
  Java (même package, un fichier par classe/objet Scala : `Railgun.INSTANCE`, `IntensifyContext`, `IntensifyContextC`…)
  + AbilityAPIExt ; compétences génériques (BrainCourse…)
- [x] entités Electromaster + rendus (EntityBlock, MagManipEntityBlock, EntityCoinThrowing, arcs, ripple, railgun FX,
  MineDetect HandlerEntity) ; pièce (item 3D via BakedModelForTEISR) ; render hooks (RailgunHandEffect)
- [x] advancements (triggers = critères 1.21 ; JSON convertis dans `deferred/resources` tant que leurs icônes n'existent pas)
- [x] commandes /aim, /aimp, /acach (Brigadier, arguments découpés comme le CommandHandler 1.12, permission 4)
- [x] sons (ACSounds, FollowEntitySound, PositionedSound, TileEntitySound)
- [x] lang : les 6 .lang convertis en .json (clés d'origine ; `%d`/`%.2f` → `%s` comme le chargeur 1.12)
- [ ] items / blocs / tile entities / énergie sans fil (deferred) ; autres catégories
- [ ] GUI machines, développeur, arbre de compétences, terminal + apps, tutoriel, worldgen
- [ ] support JEI (→ REI/EMI ?) : à décider

## Jalon M1 en cours : « Electromaster jouable »

Tout le code Java original est converti (1re passe). Pour obtenir vite une version jouable, seuls les fichiers
nécessaires à Electromaster sont dans `src/` ; le reste (blocs, tiles, containers, GUI machines, terminal, tutoriel,
worldgen, autres catégories, autres entités/rendus) attend dans `deferred/` (même arborescence) et sera remis
paquet par paquet. `ACBlocks`/`ACItems` complets (réécrits pour Fabric) : `deferred/cn/academy/ACBlocks.java` /
`ACItems.java` ; les versions de `src/` sont réduites (coin + logo).

Convention : `// TODO(port M1): ...` marque le code commenté en attendant un sous-système de `deferred/`
(catégories Meltdowner/Teleporter/VecManip, Metal Former, items de DispatcherAch, EntityMagHook…).

Décisions 1.21 :
- métadonnées d'items → composant `academy:meta` (`ItemMeta`) ; NBT d'items → `CUSTOM_DATA` via
  `StackUtils.loadTag` (copie !) + `StackUtils.saveTag`.
- entités client-only (arcs, rayons…) → EntityType enregistré quand même (obligatoire en 1.21).
- pool de particules supprimé (entités non réutilisables en 1.21), rendu identique.
- rendu des tiles/entités (`LegacyEntityRender` / `LegacyTileRender`) : doRender reçoit le même x,y,z qu'en 1.12,
  relatif à la *position de rendu* = pieds interpolés de l'entité caméra (`RenderManagerCompat.renderPosX`…), pas à la
  caméra 1.21 (sinon « x = z = 0 pour le joueur local » serait faux en 3e personne) ; playerViewX/Y comme 1.12.
- état GL 1.12 recréé autour de chaque rendu legacy (`GL11.beginLegacyRender(pass)` / `endLegacyRender`) : depth test
  LEQUAL, culling, pas de blending (passe 0) ; 1.21 laisse le depth test désactivé entre ses render layers.
- passes Forge : une entité qui implémente `IRenderPass` peut rendre en passe 1 (arcs, rayons, particules, ripple,
  render hooks, MineDetect…) : rendu différé après le terrain translucide (WorldRenderEvents.AFTER_TRANSLUCENT), avec
  blending SRC_ALPHA/ONE_MINUS_SRC_ALPHA et sans écriture de profondeur, comme le second renderEntities de 1.12.
- items TEISR (pièce, plus tard développeur portable, MagHook, Silbarn) : modèle `builtin/entity` sans transformations
  + `BakedModelForTEISR` (DynamicItemRenderer) qui applique les matrices TransformChain d'origine à l'endroit où Forge
  les appliquait (avant le translate(-0.5)) et l'état GL de RenderItem.
- textures : arborescence d'origine (`textures/items`, `textures/blocks`) ; `assets/minecraft/atlases/blocks.json`
  ajoute ces dossiers à l'atlas des blocs, donc les modèles JSON d'origine marchent tels quels (`academy:items/logo`).
- clés de traduction d'items 1.12 : `LegacyTranslationKey.set(item, "ac_coin")` (ItemMixin) → clé `item.ac_coin`, nom
  traduit depuis `item.ac_coin.name` comme getItemStackDisplayName. (À faire pour les blocs : `tile.xxx.name`.)
- `IRay.getWidth()` renommé `getRayWidth()` (conflit avec `Entity#getWidth()` final en 1.21).
- entités chargées depuis la sauvegarde que 1.12 tuait dans readFromNBT (EntityBlock, pièce) : retirées au 1er tick.
- `NetworkMessage.sendToServer` appelé côté serveur : ignoré (en 1.12 le message n'avait aucun listener serveur).
- `SideUtils.isClient()` pendant l'init des mods : Fabric les initialise dans le constructeur de MinecraftClient, avant
  que celui-ci mémorise son thread ; le test utilise donc `RenderSystem.isOnRenderThread()` (sinon « serveur » côté
  client à l'init : le rendu de la pièce n'était jamais enregistré).
- champ Forge `player.eyeHeight` (1.12) = `PlayerEntity.DEFAULT_EYE_HEIGHT` (1.62, pas la hauteur accroupie) ;
  `getEyeHeight()` (méthode) = `getStandingEyeHeight()`. À appliquer aux fichiers de deferred qui l'utilisent
  (ElectronBomb, PenetrateTeleport, EntityMagHook, EntityMineRayBasic, EntitySilbarn).
- Java 21 : `ReflectionUtils.getAccessibleMethods` utilise `trySetAccessible` (Java 8 acceptait setAccessible sur
  `Object#finalize`, Java 21 lève InaccessibleObjectException et cassait tous les NetworkMessage).
- annotations sans scan de classpath : `RegCategory.Impl.register(VanillaCategories.class)`,
  `RegClientContext.Impl.register(...)` (AcademyCraftClient), `RegDataPart.Impl.register(...)`.
- bugs d'origine conservés volontairement (ex. Railgun `hitEntity` jamais remis à faux, dernier lingot consommé sans
  tir via setHeldItem(null), BodyIntensify `Random.shuffle` sans effet, CurrentCharging qui lève une NPE en visant une
  entité, ThunderClap `hitX = mo.z`). Ils sont commentés dans le code. Confirmés par l'utilisateur après test en jeu
  (2026-11-10) : CurrentCharging qui plante en visant une créature ; Arc Gen dont l'arc fait toujours la portée
  complète alors que les dégâts suivent le rayon de l'œil ; MagManip qui ne teste qu'un coin du bloc (Rigidbody
  accurateCollision) avec des boîtes de mobs élargies d'un seul côté (`expand` directionnel 1.12), donc un bloc lancé
  droit sur un mob le traverse.
- éclairage / brouillard : l'émulation GL rend tout en pleine lumière et sans fog (les modèles vanilla dessinés via
  VertexConsumerProvider, ex. EntityBlock, ont la vraie lumière). À faire : lightmap et GL_FOG dans l'émulation.

## Jalon M2 en cours : « progression normale » (choisi le 2026-11-10)

But : obtenir et faire évoluer une capacité sans `/aim` (développeur, énergie, arbre de compétences). Ordre (dépendances) :
1. Registres complets : `ACItems` / `ACBlocks` (ids, propriétés, clés de traduction 1.12 `item.xxx.name` /
   `tile.xxx.name`, onglet créatif), modèles/blockstates de l'original convertis. Les items des systèmes de M3
   (terminal, tutoriel, media) sont enregistrés mais leur comportement attend (`TODO(port M3)`).
2. Énergie : implémentation sans fil (WirelessSystem, WiWorldData, WirelessNet, NodeConn, VBlocks, WirelessHelper),
   `TechUI.scala` (base des GUI de machines) et `EnergyUIHelper`, nœuds (BlockNode/TileNode/ContainerNode/GuiNode),
   matrice (multibloc + RenderMatrix + GuiMatrix), générateurs (solaire, phase, éolienne multibloc + GUI + rendus).
3. Développeur : BlockDeveloper (multibloc normal/avancé) + TileDeveloper + rendus OBJ, ItemDeveloper portable
   (TEISR), PortableDevData, actions (DevelopActionLevel/Reset…), page développeur de TechUI, `SkillTree.scala`.
4. Machines de craft et recettes : Metal Former, Imag Fusor (+ MetalFormerRecipes, ImagFusorRecipes, MFIFRecipes),
   liquide de phase (ACFluids, BlockImagPhase, rendu), matter unit, recettes JSON de l'original, Cat Engine,
   Ability Interferer.
5. Worldgen : minerais (crystal, imagsil, reso, constraint metal) + lacs de liquide de phase (features 1.21 +
   BiomeModifications).
6. Advancements : remettre les JSON de `deferred/resources` et les lignes `TODO(port M1)` de DispatcherAch.
7. Test en jeu de la progression complète.

M3 (après) : terminal + apps, tutoriel (Misaka Cloud), media player, autres catégories, MagHook/Silbarn.

### Avancement M2 (2026-11-10) — **validé en jeu par l'utilisateur** (« tout est nickel »)
Corrigés pendant le test : lacs de phase hors région (déconnexion / monde bloqué à 100 %), recettes d'unités
d'énergie x2 / x4 refusées, `PortableDevData` non enregistré (plantage du développeur portable), barres des GUI
vides (`HudUtils.rawRect` forçait GL_TEXTURE_2D, l'original ne le touche pas ; les dessins CGUI / HUD repartent
texture activée), `ObjParser` sensible à la locale.
Fait :
- GUI machines : `GuiHandlerBase` (ExtendedScreenHandlerType + BlockPos), `TechUI.scala` → `core/client/ui/TechUI.java`
  (+ `InventoryPage`, `WirelessPage`, `WirelessNetDelegate`, `WirelessData`), GUI Scala des machines → Java
  (`energy/client/ui`, `crafting/client/ui`). Les `object` Scala à `@Listener` sont des singletons `INSTANCE`
  enregistrés par `NetworkS11n.addDirectInstance` dans l'init (`*.init()`).
- Énergie : nœuds, matrice, générateurs solaire / éolien (multibloc) / phase, Cat Engine (blocs, tiles, containers,
  rendus ; `RenderBlockMulti` étend `LegacyTileRender`). Items : énergie, facteurs, cœur de matrice, bobine, unité de
  matière. Prédicats d'items client (`ItemModelPredicates` : `academy:meta`, `energy`, `frame`).
- Liquide de phase : `ACFluids` (FlowableFluid : niveau -3/bloc = quanta 3, tick 30, pas de source infinie, lumière 8,
  tag fluide `minecraft:water` = Material.WATER ; seau vanilla → seau d'eau comme en 1.12), `BlockImagPhase`
  (FluidBlock), rendu en passe 1 (`LegacyTileRender` gère les passes Forge via `IRenderPass`). Réservoir :
  `cn.lambdalib2.fluids.FluidTank/FluidStack` (règles et clés NBT de Forge, mB).
- Craft : Metal Former, Imag Fusor (+ son FRAME / lumière posés côté client après la synchro : hook `onSync()` de
  `TileReceiverBase`), Ability Interferer (Scala → Java, liste blanche sans effet comme l'original). Recettes : le script
  LambdaLib2 `default.recipe` → 50 JSON `data/academy/recipe` (script scratchpad `convert_recipes.py` ; `name#n` =
  ingrédient `fabric:components` sur `academy:meta`, `plateIron` → tag `c:plates/iron`, `bed` → `#minecraft:beds`).
  Recettes du Metal Former : fixes à l'init, celles du dictionnaire de minerais (`c:ores/*`, `c:ingots/*`) reconstruites
  au démarrage du serveur / rechargement des données ; une recette passe sur le réseau par son contenu.
- Développeur : bloc multibloc + tile (sélection de bloc masquée), développeur portable (OBJ en main, icône plate
  `developer_portable_gui` en inventaire, sans overrides comme l'original), actions, `SkillTree.scala` → `Common`,
  `DeveloperUI`, `SkillTreeAppUI`, `SkillPosEditorUI` (debug, alt droit), `SkillTreeNetDelegate`.
  `IDeveloper.getType()` → `getDeveloperType()` (conflit avec `BlockEntity#getType`).
- Monde : minerais en données (`worldgen/{configured,placed}_feature`, y 0–59, pierre + variantes), lacs de phase =
  feature `academy:phase_liquid_lake` (30 % des chunks, algorithme de WorldGenPhaseLiq). Config genOres/genPhaseLiquid.
- Données : tables de loot des blocs (auto-drop ; les minerais en code), tags `mineable/pickaxe`, `needs_stone_tool`
  (niveau 1), `needs_iron_tool` (niveau 2), advancements de l'original remis, déclencheurs (matter unit, craft de
  nœud / matrice / générateur de phase / développeur, ramassage de facteur). Loot de coffres : seule la pool « music »
  (media) est ajoutée, l'original écrasait la pool des facteurs (gardé).
- Ressources : blockstates Forge → vanilla, modèles de blocs/items (script scratchpad `convert_models.py`).
Décisions :
- `onItemRightClick` SUCCESS de 1.12 ne balance pas la main → `TypedActionResult.consume`.
- `Item#rayTrace` 1.12 (portée 5, liquides = sources seulement) recopié dans `ItemMatterUnit`.
- Material.ROCK → `requiresTool()` + tag `mineable/pickaxe`.
- Écart volontaire : `ObjParser` lit les nombres en `Locale.ROOT` (l'original utilisait la locale du système et plantait
  sur une machine en français).
- Code client appelé depuis du code commun : passer par une classe client (`DeveloperUI.display`, `MachineSounds`)
  pour ne pas lier de classes client dans les tiles.
- Lacs de phase : l'origine 1.12 « chunk + 8 » (zone de population) devient « dans le chunk » (sans +8) comme le
  LakeFeature vanilla : en 1.21 une feature ne doit lire / écrire que les 3x3 chunks autour du chunk décoré (sinon
  « Requested chunk unavailable during world generation », vu en test : déconnexion puis monde bloqué à 100 %).
- Recettes dont le résultat dépasse la pile max (unité d'énergie x2 / x4, acceptées en 1.12) : type
  `academy:crafting_shaped_oversized` (recette vanilla + `result_count`).
Mis en attente (M3, dans `deferred/`) : terminal + apps, tutoriel, media, MagHook / Silbarn (entités + rendus),
NotifyUI. Leurs items sont enregistrés avec leurs propriétés 1.12 mais sans comportement (`TODO(port M3)`).
Pas encore vérifié en jeu : chargement des données dans un monde (recettes, loot, advancements, worldgen), GUI.
Connu : test alpha non émulé (masque des compétences de l'arbre un peu plus large), pas d'éclairage dans l'émulation GL.

## Lancer
```
powershell -File tools/compile.ps1   puis   python -I tools/errs.py
$env:JAVA_HOME="C:\Users\willi\.jdks\ms-21.0.11"; .\gradlew.bat runClient
```

## Jalon M3 en cours (choisi le 2026-11-10) : terminal et apps d'abord

Fait — **testé en jeu par l'utilisateur (« tout me semble bien »)** ; corrigé pendant le test : la valeur
`minecraft:<null>` (« pas de texture » de l'éditeur CGUI) des XML est lue comme `null` par `DOMS11n` (la 1.21 refuse
cet identifiant : composants non chargés, ex. barre de l'installation du terminal, réglages) :
- Terminal : `TerminalData` (DataPart, synchro client, NBT), `App` / `AppEnvironment` / `AppRegistry`, `RegApp.Impl`
  (liste explicite, tri par priorité, ordre du scan d'origine à priorité égale : media, freq, arbre, [tutoriel],
  réglages, à propos), `TerminalUI` (touche alt gauche, panneau 3D en perspective, souris détournée),
  `TerminalInstallEffect`, `DonatorList` (requête HTTP de l'original vers ac.li-dev.cn/donators, gardée).
- Items : installateur de terminal, items d'apps (comportement d'origine).
- Apps : arbre de compétences, transmetteur de fréquence (`FreqTransmitterUI`), réglages (`SettingsUI` + propriétés,
  dont les touches de `ClientHandler` / `ACKeyManager`), à propos (`AboutUI`). App media : enregistrée (installable,
  listée) mais sans écran (`TODO(port M3)` avec les médias). L'app tutoriel viendra avec le tutoriel.
- LambdaLib2 : `MouseHelper` (Minecraft#mouseHelper de 1.12, mixin `MouseMixin` sur Mouse#updateMouse),
  `InputEvent` (InputEvent.KeyInputEvent / MouseInputEvent de Forge, mixins `KeyboardMixin` / `MouseMixin`, données de
  l'événement portées par l'objet), projection dans l'émulation GL (`glMatrixMode(GL_PROJECTION)`, `GLU.gluPerspective` ;
  `glLoadIdentity` en modelview annule aussi la modelview de RenderSystem).
- Outil : `tools/compile.ps1` compile dans `build/classes-check` (`-PacCheckOnly`) pour ne pas casser un jeu lancé par
  runClient (un jeu en cours a planté sur une classe disparue pendant une compilation).

### Tutoriel Misaka Cloud (2026-11-12) — **validé en jeu par l'utilisateur** (« tout fonctionne nickel »)
- LambdaLib2 : `MarkdownParser` / `MarkdownRenderer` / `GLMarkdownRenderer` (Scala → Java ; la table des tailles de
  titre est indexée par le niveau comme dans l'original), `VanillaRenderCompat` : RenderItem#renderItemIntoGUI de 1.12
  dans la matrice émulée, RenderHelper#enable/disableStandardItemLighting (les deux lumières transformées par la
  modelview courante, comme en GL fixe), BlockRendererDispatcher#renderBlock (quads du modèle + ombrage de face de
  Forge) ; vrai `glCullFace` dans l'émulation GL.
- Tutoriel : `ACTutorial`, `TutorialRegistry`, `Condition(s)` (le ramassage ne déclenche que sur un ramassage partiel,
  comme l'original), `TutorialData` (DataPart, donne l'objet Misaka Cloud au premier spawn), `TutorialInit`
  (postInit), `ViewGroups` + `ViewGroupsImpl` (client), `RecipeHandler`, `ACMarkdownRenderer`, `GuiTutorial`,
  `NotifyUI` (élément du HUD), `AppTutorial` (entre l'arbre et les réglages), `ItemTutorial` (ouvre le tutoriel ;
  déclencheur `open_misaka_cloud` envoyé à un écouteur statique : l'original reconstruisait l'item à la réception).
- Écarts imposés par la 1.21 :
  - recettes (artisanat, cuisson) lues dans le gestionnaire de recettes du monde client à l'ouverture d'un tutoriel
    (l'original les lisait au postInit), triées par id : même ordre que le script d'origine (nom, nom_2, nom_3) ;
  - aperçu 3D des blocs dessiné seul : 1.12 prenait le culling des faces et l'occlusion ambiante du monde autour de
    l'origine (0,0,0), sous terre en 1.21 (toutes les faces auraient disparu près du spawn).
- Particularités de l'original gardées :
  - l'entrée des recettes de cuisson du mod s'affiche avec le modèle manquant (méta joker 32767, sans modèle en 1.12) ;
  - les objets 3D des grilles de recettes sont éclairés par l'éclairage « standard » (par en dessous), pas celui des GUI ;
  - le texte du tutoriel n'est pas découpé au défilement si le test de profondeur est coupé (les DrawTexture
    dessinés avant le désactivent, comme dans l'original) ;
  - NotifyUI : fondu d'entrée presque invisible (secondes divisées par 300) ;
  - « première ouverture » (animation du logo) : drapeau dans les données du joueur client (getEntityData de Forge
    côté client), donc rejouée après une reconnexion ou une mort.

### Médias (2026-11-12) — **validé en jeu par l'utilisateur** (« le lecteur fonctionne »)
- `Media`, `MediaManager`, `MediaManagerInit` (copie des 3 musiques internes et du README dans `acmedia/` du dossier du
  jeu ; musiques externes `acmedia/source/*.ogg`, pochettes `acmedia/cover/*.png`), `MediaAcquireData` (DataPart :
  musiques acquises), `MediaBackend` (DataPart client), `MediaGui` (écran de l'app), `MediaAuxGui` (élément du HUD),
  `MediaApp` (ouvre le lecteur), `MediaItem` (clic droit : acquiert la musique si l'app est installée ; nom et
  description de la musique), butin « music » (borne = nombre de musiques internes, lue à la génération).
- Son : l'original pilotait par réflexion la bibliothèque paulscode de la 1.12 (une source en streaming hors du
  SoundManager). `MediaSoundSystem` reproduit ce sous-ensemble sur le contexte OpenAL de la 1.21 : source relative non
  atténuée, 3 tampons de 128 Kio remplis par un fil dédié, volume = réglage × volume principal ; la musique continue
  pendant la pause du jeu et après avoir quitté le monde, comme l'original. Longueur des ogg lue par stb_vorbis
  (1.12 : JOrbis). La musique de fond de Minecraft est coupée pendant la lecture (`MusicTrackerAccessor`).
- Écarts imposés par la 1.21 :
  - pochettes des musiques externes enregistrées au démarrage du client (pas de gestionnaire de textures à l'init) ;
  - identifiant de pochette : caractères refusés par la 1.21 remplacés par « _ » (la 1.12 acceptait tout, en minuscules) ;
  - après un rechargement des ressources (F3+T), la lecture en cours s'arrête puis le lecteur refonctionne ; l'original
    restait muet jusqu'au redémarrage du jeu (il gardait l'ancien système de son).
- Gardé de l'original : la pause est oubliée ¼ s plus tard (la synchro toutes les 5 ticks teste `playing()`, faux en
  pause) : le lecteur n'affiche plus rien et « lecture » relance la dernière musique depuis le début.

### MagHook / Silbarn (2026-11-12) — **validé en jeu par l'utilisateur** (« tout fonctionne »)
- `EntityMagHook` (lancé par l'objet ; s'accroche au bloc touché, modèle ouvert ; redevient un objet si le bloc
  disparaît ou si un joueur le frappe ; 4 dégâts à l'entité touchée), `RendererMagHook`, `EntitySilbarn` (se brise au
  premier choc : son léger ou lourd, éclats en particules, disparaît 10 ticks plus tard), `RenderSibarn`, objets
  `ItemMagHook` / `ItemSilbarn` (lancer au clic droit, son d'œuf) avec le rendu d'origine : modèle OBJ en main et au
  sol (matrices de l'original), icône 2D dans l'inventaire (`mag_hook_gui` / `silbarn_gui`).
- Entités synchronisées avec les réglages @RegEntity (32 blocs, toutes les 3 ticks, vitesse envoyée), enregistrées
  `academy:entity_mag_hook` / `academy:entity_silbarn` (1.12 : `academy:EntityMagHook`..., majuscules refusées en
  1.21). Le crochet est de nouveau dans les entités métalliques par défaut de l'Electromaster (et dans le
  `run/config/academy.cfg` de test, écrit avant par le port sans lui).
- 1.21 : setSize(1, 1) du crochet accroché = dimensions renvoyées par l'entité ; readEntityFromNBT du silbarn (qui le
  tuait) : retiré à son premier tick.
- Gardé : le son `maghook_land` n'existe pas dans les sons de l'original (silence, avertissement dans le journal) ;
  les éclats du silbarn partent de sa position (le point d'impact calculé n'est pas utilisé).

### Catégorie Meltdowner (2026-11-12) — **validée en jeu par l'utilisateur** (Electron Missile vérifié près de mobs,
clignotement de Ray Barrage corrigé, marqueur du Jet Engine tourné vers la caméra à sa demande, validé le 2026-11-13)
- Marqueur du Jet Engine : dans le code 1.12, RippleMarkRender dessine toujours des anneaux horizontaux qui montent
  (même rendu que Thunder Clap). **Écart demandé par l'utilisateur** (2026-11-13) : pour le Jet Engine, les anneaux
  sont tournés vers la caméra et avancent vers elle (une cible) : `EntityRippleMark.faceViewer`. Thunder Clap inchangé.
- Remarques du test : (1) Electron Missile « ne tire pas » : il vise seul les êtres vivants à 5 blocs (13 à exp 1) toutes
  les 8 ticks, rien au relâchement ; sans cible il ne fait que les boules ; (2) le marqueur du Jet Engine est le même
  EntityRippleMark que Thunder Clap, en vert (51, 255, 51) dans l'original ; (3) les rayons divisés de Ray Barrage
  « clignotent » : interpolation de l'original (yaw changé sans prevYaw) ; **corrigé à la demande de l'utilisateur**
  (l'orientation précédente de chaque sous-rayon est décalée aussi : éventail stable). (1) et (2) gardés.
- `CatMeltdowner` (catégorie n° 1, enregistrée après Electromaster comme dans l'original : identifiants inchangés),
  compétences : Electron Bomb, Radiation Intensify (passive), Scatter Bomb, Light Shield, Meltdowner, Mine Ray
  (Basic / Expert / Luck, base `MineRaysBase`), Ray Barrage, Jet Engine, Electron Missile ; `MDDamageHelper`
  (marque de radiation : dégâts multipliés, particules), `SBNetDelegate`, `ElectronBomb.EffectDelegate`.
- Les compétences Scala sont traduites en Java avec les conventions d'Electromaster (objet → `INSTANCE`, contexte
  serveur + contexte client `@RegClientContext`).
- Entités : `EntityMdBall` (synchronisée, `academy:entity_md_ball`), effets client : `EntityMdRaySmall`, `EntityMDRay`,
  `EntityBarrageRayPre`, `EntityMdRayBarrage`, `EntityMineRayBasic/Expert/Luck`, `EntityMdShield`,
  `EntityDiamondShield` ; rendus `RenderMdShield`, `RenderDiamondShield`, rendus de rayons (`RendererRayComposite`) ;
  `MdParticleFactory`.
- LambdaLib2 / compat : `ForgeEntityData` = Entity#getEntityData de Forge (NBT « ForgeData » sauvegardé avec
  l'entité, ajouté au mixin d'entité) ; `ForgeHooks.getHarvestLevel` (niveau de récolte de Forge d'après les tags
  « needs_*_tool », partagé avec MineDetect).
- 1.21 : les rayons de minage cassent avec `dropBlockAsItemWithChance` reproduit (pas d'expérience ; la fortune 3 de
  Mine Ray Luck passe par un bâton enchanté Fortune III donné au butin, la 1.21 lisant la fortune sur l'outil).
- Bizarreries gardées : Electron Missile a toujours 700 de recharge (clampi(700, 400, exp)) ; la boucle de particules
  de charge de Meltdowner ne tourne jamais (plage vide) ; la longueur du rayon réfléchi compare une distance au carré
  à 30 ; Ray Barrage passe des angles en degrés à des rotations en radians et calcule le tangage avec dz² + dz² ;
  Light Shield protège n'importe quel joueur attaqué tant qu'un bouclier existe ; les boules sont dessinées 1,6 bloc
  plus haut, relativement au joueur local (correctif de rendu de l'original) ; les sons de casse des rayons de minage
  ne jouent pas (appel côté serveur).

### Catégorie Teleporter (2026-11-13) — **validée en jeu par l'utilisateur** (« tout est au top »)
- `CatTeleporter` (catégorie n° 2, après Meltdowner), compétences : Threatening Teleport, Dim Folding Theorem et
  Space Fluctuation (passives, coups critiques via `TPSkillHelper`), Penetrate Teleport (distance à la molette),
  Mark Teleport, Flesh Ripping, Location Teleport (écran des lieux `loctele_new`, `LocTeleportData`, `LTNetDelegate`),
  Shift Teleport (pose le bloc tenu), Flashing ; `GravityCancellor`, `CriticalHitEffect`.
- Entités d'effets client : `EntityTPMarking` (+ `MarkRender`, silhouette bipède), `EntityMarker` (+ `RenderMarker`),
  `EntityBloodSplash` ; particules `TPParticleFactory`, `FormulaParticleFactory`.
- LambdaLib2 / compat : `LegacyRenderIcon` (RenderIcon de LambdaLib2 tel quel, sur le rendu legacy) ;
  `SimpleModelBiped` : la géométrie du ModelBiped 1.12 (mêmes boîtes et UV 64x32, données du modèle bipède 1.21)
  dessinée par l'émulation GL ; événement molette : `InputEvent.MouseInputEvent.dwheel` (Mouse.getEventDWheel, 120
  par cran), posté par `MouseMixin` au défilement ; les marqueurs gardent les champs width / height que les compétences
  modifiaient.
- 1.21 : numéros de dimension de la 1.12 gardés pour les lieux (0 / -1 / 1, empreinte de l'identifiant pour les
  autres) ; pour changer de dimension, les entités vont directement à destination (le changeDimension de la 1.12
  passait par le placement de portail : portail possible, et les autres entités y restaient) ; la pose de bloc de
  Shift Teleport reproduit ItemBlock#placeBlockAt de Forge ; Block#canCollideCheck(state, false) = ni air ni liquide.
- Gardé : le nom de dimension affiché est son numéro (« 0 (#0) ») ; la molette fait aussi défiler la barre d'objets
  (l'original ne la bloquait pas).

### Catégorie VecManip (2026-11-13) — **validée en jeu par l'utilisateur** (« tout fonctionne »)
- `CatVecManip` (catégorie n° 3, après Teleporter), compétences : Directed Shock, Groundshock, Vec Accel
  (+ `ParabolaEffect`), Vec Deviation, Directed Blastwave, Storm Wing (+ `StormWingEffect`, `TornadoEffect`), Blood
  Retrograde, Vec Reflection, Plasma Cannon (+ `Tornado`, `PlasmaBodyEffect`) ; `WaveEffect`, `WaveEffectUI` ;
  `VMSkillHelper` (accesseur `PersistentProjectileEntityAccessor`), `EntityAffection`, accesseur
  `FireballEntityAccessor` (explosionPower). Effets génériques : `BloodSprayEffect`, `SmokeEffect` ; `CameraPosition`
  (seul getVec3d, toujours nul, sert).
- Rendu de la main remplacé (coups de Directed Shock / Blastwave) : `HandRenderOverrideData` (donnée client),
  `IHandRenderer`, `VanillaHandRenderer` ; le RenderHandEvent de la 1.12 = `HeldItemRendererMixin` (début de
  HeldItemRenderer#renderItem) ; la main repart de la matrice de base de GameRenderer#renderHand (`GameRendererMixin`,
  sans l'inclinaison de dégâts ni le balancement déjà appliqués), puis la transformation, puis le balancement
  (`GameRendererInvoker` bobView).
- `EntityAffection` : noms 1.12 renommés depuis (ex. « xp_bottle », exclu par la config) traduits, noms en minuscules ;
  gardé : seule la 1re entrée valide de « difficulties » compte.
- `WaveEffectUI` : l'original passait par la nouvelle API de rendu de LambdaLib2 (RenderPass, vm_wave.glsl instancié) ;
  ici le même shader (`vm_wave_port.vert/.frag`) en programme legacy, un dessin par onde, mêmes réglages (profondeur
  toujours, sans écriture, mélange alpha) et sa propre copie de glow_circle (bilinéaire, bords bloqués).
- Événement `RenderGameOverlayEvent` (Pre / Post CROSSHAIRS seulement) posté par `InGameHudMixin` autour du viseur ;
  comme en 1.12 un abonné à la classe de base reçoit les deux (les ondes sont dessinées deux fois par image).
- Émulation GL : glColor borne les composantes à [0, 1] comme OpenGL (une alpha négative, ex. fin de la tornade de
  Plasma Cannon, réapparaissait en passant en octet).
- 1.13 : variantes de pierre (granite, diorite, andésite…) = « Blocks.STONE » de la 1.12 pour Groundshock ; herbe =
  GRASS_BLOCK ; airs de caverne / vide = air. Particules BLOCK_CRACK / BLOCK_DUST = BlockDustParticle (vitesse exacte
  pour Storm Wing). dropBlockAsItemWithChance(1, 0) = Block.dropStacks ; setBlockToAir = bloc d'air.
- 1.21 : les boules de feu ne gardent plus l'accélération donnée à leur création (elles accélèrent dans le sens de leur
  vitesse) : une boule renvoyée par Vec Reflection va droit vers le point visé ; explosion d'une boule arrêtée par Vec
  Deviation = MOB si mobGriefing, sinon NONE ; l'explosion de Plasma Cannon est construite à la main comme en 1.12
  (destruction avec chance 1/taille) et le serveur joue son son (affectWorld de la 1.21 ne le joue que côté client).
- Gardé : Vec Reflection n'inflige jamais de dégâts renvoyés (le drapeau _isAttacking est mis avant d'être testé) ;
  Vec Deviation n'affiche jamais l'onde des entités arrêtées côté client (la marque est une donnée serveur) ; les
  réductions de dégâts prennent le premier contexte trouvé ; Groundshock : décalages latéraux dans l'axe du regard,
  casse au point du traceur, son d'enclume muet (méthode client), résultat d'apparition de fumée affiché sur la sortie
  standard ; Directed Shock : le recul en z utilise la composante y ; Directed Blastwave : la poussée remplace le
  recul, à l'expérience max les blocs (air compris) sont donnés en objet ; Storm Wing : à l'expérience max la poussée
  touche aussi le joueur, sons de casse muets ; Plasma Cannon : pas de vérification serveur de la charge, double
  explosion possible, l'explosion touche aussi le joueur, les boules du plasma ne bougent presque pas (minuteur remis
  à zéro chaque image) ; une grosse boule de feu sans tireur fait échouer Vec Reflection (NullPointerException).
- Test : `/aim cat vecmanip`, `/aim learn_all`, `/aim maxout` (expérience max).
- Succès de montée de niveau : `DispatcherAch.rgLevelChange` couvre à nouveau les quatre catégories (comme l'original).
- Les copies de première passe remplacées par ces portages sont rangées dans `deferred/replaced_v2/`.

**M3 terminé le 2026-11-13.**

### Ce qui reste hors jalons (2026-11-13)
- `deferred/` ne contient plus que : `analytic/` (envoi de statistiques à ac.li-dev.cn, site disparu ; aussi
  `AnalyticDataListener` de l'original), `support/BlockConverterBase` (convertisseurs d'énergie IC2 / RF ; le reste de
  `support/` de l'original : JEI, MineTweaker, Bukkit, non converti), et des classes que l'original n'utilisait pas
  (`DebugConsole`, `CustomizeUI`, `IronSandParticles`) ou remplacées (`RendererList`).
- Émulation GL : tout est rendu en pleine lumière et sans brouillard (lightmap et GL_FOG à émuler).
- Support JEI (→ REI / EMI / JEI Fabric ?) : à décider.
- Le jalon suivant (M4) est à choisir par l'utilisateur. → choisi le 2026-11-16 : lumière et brouillard (ci-dessous).

## Jalon M4 : lumière et brouillard (choisi le 2026-11-16) — **validé en jeu par l'utilisateur** (« tout est bon »)
- Émulation GL : `LegacyFixedShader` (shader core `lambdalib2:legacy_fixed`, enregistré par
  CoreShaderRegistrationCallback) pour les dessins sans programme : GL_LIGHTING (lumières standard de RenderHelper :
  ambiant 0,4 + 2 × 0,6, normales de glNormal), lightmap de l'unité de texture 1 (échantillonnée en (coord + 8) / 256
  comme la 1.12, coordonnées d'OpenGlHelper.setLightmapTextureCoords = `GL11.setLightmapTextureCoords`) et GL_FOG
  (brouillard courant du monde 1.21). Les programmes GLSL de l'original (ShaderSimple…) restent sans lumière ni
  brouillard, comme en 1.12. Mêmes rejets alpha que les shaders vanilla utilisés jusqu'ici.
- État 1.12 par contexte : entités / tiles (`GL11.beginWorldRender`) : éclairage standard (directions du monde),
  lightmap à la lumière de l'entité (pleine si elle brûle) ou du tile, brouillard ; items TEISR : éclairage GUI
  (lumières tournées de -30° autour de Y puis 165° autour de X) dans l'inventaire, ailleurs standard + lightmap du
  porteur (+ brouillard hors première personne) ; GUI / HUD : rien.
- Rétablis : 240 / 240 de SimpleMaterial (ignoreLight), RenderIcon (sans hasLight), EntityMdBall, RendererRayBaseGlow,
  RenderMarker, RenderImagPhaseLiquid (+ RenderHelper disable / enable) ; `VanillaRenderCompat.enable /
  disableStandardItemLighting` pilotent aussi l'émulation ; glLoadIdentity garde une matrice des normales cohérente.
- Écarts : une géométrie dessinée sans aucune normale n'est pas ombrée (la normale courante de la 1.12 était celle
  laissée par le dessin précédent, indéfinie) ; normales normalisées (la 1.12 n'activait pas GL_NORMALIZE : les
  tornades aux normales non unitaires y étaient parfois plus claires) ; brouillard = distances et forme de la 1.21 ;
  état remis à zéro à chaque rendu (pas de fuite d'un rendu à l'autre comme en 1.12) ; alpha test toujours non émulé.
- Reste dans l'émulation GL : l'alpha test (GL_ALPHA_TEST / glAlphaFunc). Les dessins texturés rejettent toujours
  alpha < 0,1 (même là où l'original coupait l'alpha test, ex. tornades de Storm Wing / Plasma Cannon, fumée) et les
  dessins sans texture ne rejettent que alpha = 0 (la 1.12 coupait < 0,1 par défaut). → jalon M5 ci-dessous.

## Jalon M5 : alpha test (choisi le 2026-11-16) — **validé en jeu par l'utilisateur** (« tout est bon »)
- Émulation GL : état GL_ALPHA_TEST / glAlphaFunc (enregistré dans les display lists, `glGetInteger(GL_ALPHA_TEST_FUNC)`
  / `glGetFloat(GL_ALPHA_TEST_REF)`) ; chaque contexte de premier niveau (rendu d'entité / tile / item, image du HUD ou
  d'un écran) repart de l'état de Minecraft : activé, GL_GREATER 0,1. Tous les dessins sans programme passent par
  `LegacyFixedShader` (test alpha exact à la place des rejets des shaders vanilla) ; les programmes GLSL d'origine sont
  enveloppés (`LegacyShaderProgram.upgradeSource` : leur main, puis le test, comme l'opération par fragment d'OpenGL).
- Rétablis (perdus au portage) : alpha test coupé pendant le HUD (`AuxGuiHandler`), sauvegarde / coupure / restauration
  de `TrueTypeFont`, coupure dans `HudUtils.drawGradientRect` ; `WaveEffectUI` reprend le réglage de RenderStates de
  l'original (test activé, GL_ALWAYS).
- L'émulation GL couvre maintenant l'éclairage, la lightmap, le brouillard et l'alpha test de la 1.12. Restent hors
  jalons : support JEI / REI / EMI, convertisseurs d'énergie (IC2 / RF), statistiques vers ac.li-dev.cn (déconseillé).

## Jalon M6 : support JEI (choisi le 2026-11-16) — **validé en jeu par l'utilisateur** (« tout fonctionne nickel »)
- JEI 19.21.0.247 pour Fabric 1.21.1 (dernière version de 2024, compatible avec Fabric API 0.106 et Loom 1.7 ; les
  versions 19.70+ exigent Fabric API ≥ 0.116.5 et sont compilées avec Loom 1.18, que Loom 1.7 refuse) depuis
  maven.blamejared.com : `modCompileOnly` du jar d'API Fabric (qui apporte l'API commune en noms intermédiaires),
  `modLocalRuntime` du mod complet (sans dépendances transitives : il embarque ses modules). Dépendance optionnelle comme
  dans l'original ; plugin déclaré par l'entrypoint `jei_mod_plugin` de fabric.mod.json.
- `cn.academy.support.jei` porté de JEI 4 à JEI 19 : `SubModule` (plugin), `IACRecipeCategory` (générique sur l'objet
  de recette), `FusorRecipeCategory` (Imag Fusor : entrée (5, 36), sortie (93, 36), fond nei_fusor 115 × 66) et
  `MetalFormerRecipeCategory` (Metal Former : entrée (5, 23), sortie (71, 23), fond nei_metalformer 94 × 57), titres
  `tile.ac_*.name`, catalyseur = le bloc de la machine, identifiants `academy:tile.ac_*` (clés de traduction 1.12).
  JEI 4 dessinait l'objet d'un emplacement 1 pixel à l'intérieur : les emplacements JEI 19 sont placés sur l'objet ;
  le fond est dessiné par draw() (getBackground déprécié). Comme l'original : ni liquide, ni mode, ni barre de
  progression (code commenté gardé).
- Piège rencontré : quand l'API commune en noms Mojang et sa variante intermédiaire étaient toutes deux dépendances,
  Loom les a remappées ensemble et la variante a hérité des noms Mojang ; vider
  `.gradle/loom-cache/remapped_mods/.../mezz/jei` règle le problème.
- Sous-types (ajouté à la demande de l'utilisateur après validation) : JEI 4 distinguait seul les variantes de
  métadonnée, toujours dans la liste d'objets (UidMode.FULL) et pour les recettes seulement si l'objet avait des
  sous-types (hasSubtypes : cœur de matrice, unité de matière, média ; pas l'Induction Factor). JEI 19 ne connaît pas
  le composant `academy:meta` : `SubModule.registerItemSubtypes` déclare un ISubtypeInterpreter sur `ItemMeta` pour ces
  quatre objets (contexte Recipe ignoré pour l'Induction Factor). Les variantes qui ne diffèrent que par leur NBT
  (énergie de l'unité d'énergie et du développeur portable) restent fusionnées, comme avec JEI 4.
  **Validé en jeu** (l'avertissement de JEI ne cite plus que ces deux objets à énergie).

## Jalon M7 : compatibilité énergie (choisi le 2026-11-16) — **validé en jeu par l'utilisateur** (« tout est bon »)
- Cible : Team Reborn Energy 4.1.0 (`teamreborn:energy`, maven de Fabric ; API d'énergie des mods techniques Fabric,
  unité E ≈ EU d'IC2), optionnelle comme IC2 / RF dans l'original : tout n'existe que si `team_reborn_energy` est
  chargé (en dev : `modLocalRuntime`).
- Choix de l'utilisateur : la paire EU seulement (RF et EU devenant la même unité, les deux paires feraient une boucle
  d'énergie ×4), au taux d'IC2 (1 IF = 1 E), fabriquée avec les recettes de la paire RF (objets d'AcademyCraft ; celles
  d'IC2 demandaient son câble en cuivre et sa BatBox), avec la prise en charge des objets à énergie (comme IC2).
- Porté dans `cn.academy.support.ic2` (mêmes noms que l'original) : `IC2Support` (enregistrement : blocs
  `academy:eu_input` / `eu_output`, clés `ac_eu_*`, onglet créatif, tiles ; recherches d'API `EnergyStorage.SIDED`),
  `BlockEUInput` / `BlockEUOutput` sur `BlockConverterBase` (pioche, dureté 2,5, clic droit = page de liaison sans fil
  via `support.client.ConverterGui`), `TileEUInput` (générateur sans fil, tampon 2000, bande 100, accepte l'énergie de
  tous les côtés), `TileEUOutput` (récepteur sans fil qui donne son énergie chaque tick aux stockages voisins — IC2
  avait un réseau d'énergie qui la prenait — et qu'on peut vider par tous les côtés), `EUSinkManager` /
  `EUSourceManager` (blocs chargés / vidés par les capacités, ex. Current Charging), `IC2EnergyItemManager` (objets à
  énergie dans les emplacements de batterie et chargés par les capacités ; la pile est modifiée sur place comme avec
  IC2). Transactions de la Fabric Transfer API (SnapshotParticipant sur les tampons).
- Données : recettes (2 + 2 d'échange) et loot tables avec la condition `fabric:all_mods_loaded team_reborn_energy`,
  entrées optionnelles du tag mineable/pickaxe, modèles et blockstates de l'original (textures déjà présentes).
- Écarts : niveaux de tension / tiers d'IC2 et limite de transfert ignorée (ignoreTransferLimit) sans équivalent chez
  Team Reborn ; IC2SkillHelper (arcs autour des câbles IC2 à l'activation d'une capacité) non porté (pas de câbles dans
  l'API) ; le tutoriel « energy_bridge » restait propre à la paire RF de l'original.
- Reste : l'envoi de statistiques de l'original (`analytic/`, site disparu, déconseillé) ; aucun test sur serveur
  dédié n'a encore été fait (le portage a toujours tourné en solo, serveur intégré).

## Jalon M8 : serveur dédié (choisi le 2026-11-16) — **validé en jeu par l'utilisateur** (« tout est bon »)
- `runServer` dans `run/server` (build.gradle : loom.runs.server.runDir), réglé hors ligne pour le client de
  développement (`online-mode=false`, `enforce-secure-profile=false`) ; l'EULA est à accepter par l'utilisateur.
- Corrigé : `SBNetDelegate` (le joueur client via `SideUtils.getThePlayer()` : affecter `MinecraftClient.player`
  (ClientPlayerEntity) à un PlayerEntity fait charger la classe client par le vérificateur du serveur).
- L'initialisation du mod passe sur le serveur dédié (arrêt normal sur l'EULA).
- EULA acceptée par l'utilisateur ; serveur lancé dans un onglet du Terminal (console utilisable) ; client connecté à
  localhost et testé en multijoueur sans erreur côté serveur ni client.
- Opérateur : `run/server/ops.json` (le serveur ne le relit qu'au démarrage ; le pseudo du client de développement,
  « PlayerNNN », change à chaque lancement, l'UUID hors ligne en dépend — prendre celui de `usercache.json`).
- Classes communes repérées avec des références client (à surveiller si un plantage serveur apparaît plus tard) : la
  liste vient de `grep` hors des paquets client ; la plupart ne sont chargées que côté client (applis du terminal,
  médias, saisie, HUD, JEI). Motif dangereux : une valeur de type client (ClientPlayerEntity, ClientWorld, un écran)
  affectée ou passée là où un type commun / parent est attendu, dans une classe chargée par le serveur.

**Tous les jalons M1 à M8 sont validés (2026-11-16).** Non porté volontairement : l'envoi de statistiques (`analytic/`).

## Contenu ajouté : catégorie Mental Out (2026-11-17) — **validée en jeu par l'utilisateur** (« tout est bon »)

Puis, toujours le 2026-11-17, validés en jeu (« tout est bon ») : ids de catégorie, marqueur doré des entités
contrôlées, marchand ambulant qui ne part plus, libération différée d'un garde, et les retours de l'utilisateur
(couleurs des facteurs d'induction, arbre recentré avec toutes les liaisons, zone d'Exterior / Ennemi commun en
sphère, boss insensibles : Ender Dragon, Wither, Warden, Gardien ancien, balise `c:bosses`).

Premier contenu **original** (absent d'AcademyCraft 1.12), demandé par l'utilisateur une fois le portage terminé :
la catégorie Mental Out (Shokuhou Misaki), ses 9 compétences et l'objet Télécommande. Spécification complète (noms,
valeurs, contrôles, fichiers) : [`MENTAL_OUT.md`](MENTAL_OUT.md).
- Code : paquet `cn.academy.ability.vanilla.mentalout` (catégorie, `MentalOutHelper`, `MentalOutData`, IA dans `ai/`,
  compétences dans `skill/`), `cn.academy.item.ItemRemoteControl`, `cn.academy.ability.AbilityPipelineAccess`,
  mixins `MobEntityMixin`, `MobEntityAccessor`, `BrainMixin`, `VillagerEntityMixin`, `FoxEntityInvoker`,
  `OcelotEntityInvoker`.
- Ids de catégorie : l'original les attribue par ordre alphabétique (`CategoryManager#bake`) et ils sont sauvegardés
  (`AbilityData#catID`, métadonnée du facteur d'induction). « mentalout » aurait décalé Teleporter et VecManip :
  les catégories ajoutées (`Category#addedContent`) passent après celles d'origine → Mental Out = id 4, les ids
  d'origine (0 à 3) ne changent pas.
- Effets visuels refaits dans le style AC (demande de l'utilisateur : plus de particules vanilla ni de barre
  d'incantation), validés en jeu le 2026-11-17 (« tout est bon ») : `MOEffects` (serveur → joueurs proches) et
  `mentalout/client` (particules LambdaLib2, `EntityMindRing` / `EntityMindField`, HUD `MOIncantationHUD`, main
  `RemoteHand`, contextes client). Détail dans MENTAL_OUT.md.
- Équilibrage validé en jeu le 2026-11-17 (« tout est bon ») : Exterior jusqu'à 200 blocs ; durées max 10 min (Crash
  mental, Exterior, Mode berserk), 1 min (Brouillage mental, Ennemi commun), Effacement de mémoire inchangé ;
  Levée du limiteur renommée **Berserk Mode** (`berserk_mode`, même place dans l'arbre) avec Vitesse et Saut
  amélioré en plus ; gel / oubli / cible forcée sauvegardés avec le mob.
- Bug du portage corrigé au passage : 1.21 borne les prédicats de modèle d'objet à [0, 1], donc les variantes 2+
  (facteurs Teleporter/VecManip/Mental Out, noyau de matrice 2, 3e média, images 2-3 du liquide de phase)
  prenaient le modèle « 1 ». `ItemModelPredicates` enregistre `academy:meta` et `frame` sans borne.
- Icônes générées par script (scratchpad `mo_icons.py`), remplaçables aux mêmes chemins ; traductions `en_us` +
  nouveau `fr_fr.json` (Mental Out seulement, le reste retombe sur l'anglais).
- **Cuve d'Exterior (2026-11-19) — validée en jeu par l'utilisateur** (« tout est bon nickel ») après ses
  ajustements (5×5×8 au lieu de 3×3×6, liquide ambré plus orange que jaune, une seule cuve par joueur, verre dessiné
  en passe 1 pour ne plus laisser passer les machines AC situées derrière) : multibloc posé d'un objet, lié au
  joueur qui le pose (s'il n'en a pas déjà une) ;
  20 IF/t pendant 30 min pour développer le cerveau, puis réservoir de 400 000 IF qui doit être plein pour lancer
  Exterior (le lancement le vide). Paquet `mentalout/vat`, rendu `RenderExteriorVat` (GL11 émulé). Détail dans
  MENTAL_OUT.md.

## Contenu ajouté : catégorie Hydro Hand (2026-11-21) — **validée en jeu par l'utilisateur** (« tout est bon »)

Après ses retours (même jour) : queues des serpents effilées et ondulation de la tête vers la queue, frappe « en
passant » pour Serpent Strike / Hydra Rush, foreuse réduite à un bout de foreuse au bloc visé, Serpent Vortex en
bascule.

Deuxième catégorie originale, demandée par l'utilisateur : le pouvoir de Wannai Kinuho (manipulation de l'eau), 10
compétences autour de serpents d'eau invoqués avec un seau d'eau. Spécification complète : [`HYDRO_HAND.md`](HYDRO_HAND.md).
- Code : paquet `cn.academy.ability.vanilla.hydrohand` (`CatHydroHand`, `HydroData` = serpents synchronisés et
  sauvegardés, `HydroEffects`, compétences dans `skill/`, entités dans `entity/`, rendu dans `client/`).
- Id de catégorie 5 : les catégories ajoutées sont maintenant triées par ordre d'ajout (`Category#addedOrder`) et non
  par nom, sinon « hydrohand » aurait pris l'id 4 de Mental Out (sauvegardes décalées).
- `CPData#consumeUpkeep` : consommation d'entretien sans surcharge (perform() retarde la récupération de la
  surcharge même pour 0 : un joueur gardant ses serpents serait resté bloqué en surcharge).
- Sons : sons d'eau vanilla pour l'instant ; icônes et textures générées par script (scratchpad `hh_textures.py`).

## Où reprendre (session du 2026-11-12)

État : **M1 et M2 validés en jeu ; M3 « terminal + apps » porté et testé** (installation, terminal alt gauche, apps
arbre / transmetteur / réglages / à propos) ; **tutoriel Misaka Cloud porté et validé en jeu** ; **médias portés et validés en jeu** ; **MagHook / Silbarn portés et validés en jeu** ; **Meltdowner porté et validé en jeu** ; **Teleporter porté et validé en jeu**. Rien n'est commité. Le site des donateurs (ac.li-dev.cn) n'existe plus :
l'app « à propos » garde une liste vide (comportement de l'original en cas d'échec).

Suite de M3, dans l'ordre :
1. (fait) Tutoriel Misaka Cloud, validé en jeu le 2026-11-12.
2. (fait) Médias, validés en jeu le 2026-11-12.
3. (fait) MagHook / Silbarn, validés en jeu le 2026-11-12.
4. (fait) Meltdowner, validé en jeu le 2026-11-13.
5. (fait) Teleporter, validé en jeu le 2026-11-13.
6. (fait) VecManip, validé en jeu le 2026-11-13. **M3 terminé**, puis M4 (lumière et brouillard), M5 (alpha test), M6 (JEI),
   M7 (énergie) et M8 (serveur dédié) validés le 2026-11-16 (voir leurs sections).
Rappels : `tools/compile.ps1` compile à part (`build/classes-check`) ; ne jamais lancer `compileJava` normal pendant
que l'utilisateur joue (le jeu lit `build/classes/java/main`).
