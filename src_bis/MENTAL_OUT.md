# Mental Out — nouvelle catégorie (Shokuhou Misaki)

Contenu original ajouté au portage (n'existe pas dans AcademyCraft 1.12). Identifiant de catégorie : `mentalout`,
paquet `cn.academy.ability.vanilla.mentalout`.

## Règles communes

- **Télécommande obligatoire** : chaque compétence ne se lance que si le joueur tient l'objet *Télécommande*
  (`academy:remote_control`) dans la main principale **ou** secondaire. Sans elle : message dans la barre d'action, rien
  n'est consommé. Une incantation est annulée si la télécommande quitte la main.
- Les effets déjà posés (suiveurs, gardes, gel…) restent actifs sans la télécommande.
- `%` = expérience de la compétence (0 → 100 %). Toutes les valeurs évoluent linéairement de 0 % à 100 %.
- **Visée** : les compétences à cible visent l'entité sous le réticule (bloquée par les murs).
- **Incantation** (Ennemi commun, Mode berserk, Exterior) : maintenir la touche ; durée 3 s à 0 % → 1 s à 100 %.
  Relâcher avant la fin = annulé (rien n'est consommé). Une fois prête (barre d'action « Prêt »), relâcher la touche
  lance le sort. Tenir plus de 10 s après la fin annule.
- **Durées** (demande de l'utilisateur) : 10 minutes à 100 % pour Crash mental, Mode berserk et Exterior ; 1 minute
  pour Brouillage mental et Ennemi commun ; Effacement de mémoire garde 5 → 15 s. Le gel,
  l'oubli et la cible forcée sont sauvegardés avec le mob : ils continuent après un déchargement de zone ou un
  redémarrage du monde.
- **Joueurs** : ne sont touchés que si l'option `attackPlayer` de la config AcademyCraft est activée (comme les
  autres catégories).
- **Boss** (Ender Dragon, Wither, Warden, Gardien ancien, et les boss des autres mods via la balise `c:bosses`) :
  insensibles à toutes les compétences — impossible de les contrôler, brouiller, rallier ou geler.
- Contrôle (Laisse mentale, Garde de la Reine) : **indéfini**, sauvegardé avec le monde, jusqu'à relancer le sort sur
  l'entité ou sa mort. Les entités contrôlées ne despawnent plus, n'attaquent jamais leur maître ni ses autres
  entités contrôlées, et se téléportent près du maître quand il s'éloigne de plus de 12 blocs (comme un chien).

## Effets visuels (style AcademyCraft, aucune particule vanilla)

- **Signal reçu** (cible touchée) : anneaux lumineux face à la caméra (texture `ripple` d'AC) + gerbe d'étoiles et de
  lueurs (particules LambdaLib2 `mo_star` / `mo_particle`). Doré par défaut, rose pour Implant d'affection, rouge pour
  Brouillage mental / l'ennemi commun, gris quand un esprit résiste ou est libéré.
- **Gel** (Crash mental, Exterior) : auréole dorée au-dessus de la tête avec trois étoiles en orbite, pendant toute la
  durée du gel.
- **Zone** (Ennemi commun, Exterior) : sphère de champ dorée (grille, bord lumineux) qui s'étend jusqu'au rayon de la
  zone puis s'estompe ; elle traverse le décor.
- **Entités contrôlées** : petites étoiles qui montent au-dessus de la tête toutes les ~4 s.
- **Mode berserk** : anneaux au sol et lueurs qui montent autour du corps.
- **Incantation** : à la place de la barre, un HUD comme celui de Body Intensify (Electromaster) : voile doré sur les
  bords de l'écran qui s'intensifie et anneau autour du viseur qui se remplit ; une fois prêt, quatre étoiles tournent
  autour. Lancer fait éclater l'anneau, annuler le fait disparaître. Les joueurs autour voient des lueurs monter en
  spirale autour du lanceur.
- **Main** (1re personne) : la main lève et pointe la télécommande, puis appuie (sorts instantanés : à l'appui de la
  touche ; incantations : tenue pendant l'incantation, appui au lancement).

## Sons

Sons originaux synthétisés (script `mo_sounds.py`, encodés en Ogg Vorbis avec VLC), sur les motifs de Misaki dans
l'anime : le « pi » de sa télécommande, les scintillements d'étoile, l'onde mentale. Aucun extrait de l'anime (droits
d'auteur). Deuxième version (demande de l'utilisateur : moins « arcade », plus dans l'ambiance de Toaru) :
clic de télécommande discret, accords cristallins (mi majeur 9), nappes synthétiques filtrées, basses profondes et
réverbération. Troisième version (en cours) : calquée sur l'analyse des extraits de référence de l'utilisateur
(spectre, enveloppe, fréquences dominantes ; aucun échantillon repris) : télécommande « A » (clic métallique + « pin! »),
signal = rafale papillotante puis sifflement métallique aigu (~4,26 kHz), Exterior = explosion, grondement grave,
paillettes cristallines et tons aigus tenus ; les autres sons suivent la même palette. Fichiers : `assets/academy/sounds/mentalout/*.ogg`, déclarés dans `sounds.json` (avec sous-titres).

| Son | Quand |
|---|---|
| `remote` | chaque lancement (clic + bip de la télécommande) |
| `signal` | une cible est touchée (plus aigu en rose, plus grave en rouge) |
| `kira` | un esprit est gagné : suiveur, animal apprivoisé, réduction, garde |
| `incant` (boucle) / `ready` / `cancel` | incantation en cours / prête / annulée ou ratée |
| `crash` | Crash mental |
| `exterior` | Exterior (et Ennemi commun, plus aigu) |
| `berserk` | Mode berserk |
| `resist` / `release` | un animal résiste / un suiveur ou un garde est libéré |

Remplaçables par d'autres fichiers .ogg (mono pour que le son soit positionné) aux mêmes chemins.

Piège d'encodage : Minecraft 1.21 décode les .ogg avec **JOrbis**, qui échoue sur le paquet vide que VLC écrit en fin
de fichier (le son est alors ignoré **sans aucun message**). `mo_sounds.py` rembourre chaque son avant VLC (qui coupe
les ~100 dernières ms), puis `fix_ogg_eos.py` retire la page vide et fixe la longueur exacte dans la dernière page.
Un .ogg de remplacement doit donc être vérifié (il doit se décoder avec JOrbis, comme les sons d'origine du mod).

## Télécommande

Recette (établi) : `" C "`, `"BMB"`, `" P "` — C = cristal (faible), B = bouton en pierre, M = composant cérébral,
P = plaque de fer renforcée. Pile max : 1.

## Arbre de compétences

| Niv. | Compétence (EN / FR) | Prérequis |
|---|---|---|
| 1 | Memory Wipe / Effacement de mémoire | — |
| 1 | Mind Leash / Laisse mentale | Memory Wipe 30 % |
| 2 | Affection Implant / Implant d'affection | Mind Leash 65 % |
| 2 | Mind Scramble / Brouillage mental | Memory Wipe 75 % |
| 3 | Common Enemy / Ennemi commun | Affection Implant 45 % + Mind Scramble 55 % |
| 3 | Mental Crash / Crash mental | Memory Wipe 100 % |
| 4 | Berserk Mode / Mode berserk | Mental Crash 30 % |
| 4 | Queen's Guard / Garde de la Reine | Common Enemy 80 % |
| 5 | Exterior / Exterior | Mental Crash 100 % |

(+ les 3 compétences génériques communes à toutes les catégories.) Dans l'arbre du terminal / développeur, toutes
les liaisons sont tracées, y compris le 2e prérequis d'Ennemi commun (Brouillage mental) — ajout limité aux
catégories ajoutées, l'affichage des catégories d'origine ne change pas.

## Détail des compétences

Coûts notés `CP / surcharge`, recharge en secondes.

1. **Memory Wipe** — vise un mob : il perd sa cible, sa colère et sa rancune (il « oublie »). Pendant une courte
   fenêtre il ne peut pas re-cibler le lanceur, ensuite il peut re-agro normalement.
   Portée 10 → 20 · oubli 5 → 15 s · 90→60 CP / 16→10 · recharge 2 → 0,75 s.
2. **Mind Leash** — vise un mob passif : il suit le joueur. Relancer sur un de ses suiveurs le libère. Accroupi en
   visant le vide : libère tous ses suiveurs dans un rayon de 64 blocs. Nombre de suiveurs illimité.
   Paliers : 0 % poule · 10 % mouton, lapin · 20 % cochon · 30 % vache, champimeuh · 40 % chèvre, tortue, grenouille,
   tatou · 50 % chat, ocelot, renard, perroquet, loup · 60 % cheval, âne, mule, lama, lama marchand, dromadaire ·
   70 % panda, ours polaire, abeille, renifleur, arpenteur · 80 % axolotl, dauphin, poulpes, poissons, têtard, chauve-
   souris (et tout autre animal non listé, ex. mods) · 90 % golem de neige, golem de fer, allay · 100 % villageois,
   marchand ambulant.
   Portée 8 → 16 · 120→80 CP / 20→12 · recharge 2 → 1 s.
3. **Affection Implant** — vise un animal apprivoisable (loup, chat, perroquet, chevaux/ânes/mules/lamas/dromadaire,
   renard, ocelot) : chance d'apprivoiser = % de la compétence (minimum 10 %). Vise un villageois : réduction
   garantie de % sur ses échanges (minimum 5 %), non cumulative (relancer remplace la réduction), durée 2 → 10 min.
   Portée 8 → 14 · 200→140 CP / 40→25 · recharge 5 → 2 s.
4. **Mind Scramble** — vise un mob agressif : il attaque un autre mob agressif proche ; s'il n'y en a pas, un PNJ
   (villageois, marchand) ; enfin un autre joueur (si la config l'autorise). Si sa victime meurt avant la fin, il en
   choisit une autre. Rayon de recherche 8 → 16 · durée 10 s → 1 min · 180→130 CP / 35→22 · recharge 5 → 2,5 s.
5. **Common Enemy** — incantation, puis l'entité visée au relâchement devient l'ennemi commun : tous les mobs capables
   d'attaquer dans la zone autour du joueur la ciblent. Zone sphérique (visible : sphère de particules) 12 → 32 blocs · durée 15 s → 1 min · portée de visée 24 ·
   400→300 CP / 80→50 · recharge 15 → 7,5 s.
6. **Mental Crash** — vise une entité : elle est gelée et ne peut plus rien faire (ni bouger, ni attaquer).
   Joueur (si config) : lenteur, fatigue et faiblesse extrêmes. Durée 2 s → 10 min · portée 10 → 20 ·
   260→180 CP / 50→35 · recharge 10 → 4 s.
7. **Berserk Mode** (anciennement Limiter Release, renommé à la demande de l'utilisateur) — incantation : Force,
   Célérité (haste), Vitesse et Saut amélioré sur soi. Niveau I (0 %), II (50 %), III (100 %) ·
   durée 15 s → 10 min · 500→350 CP / 100→60 · recharge 45 → 35 s.
8. **Queen's Guard** — vise un mob capable d'attaquer : il devient un garde du corps (suit le joueur comme un chien,
   attaque ce que le joueur attaque — y compris avec ses compétences — et ce qui attaque le joueur). Gardes
   simultanés : 1, +1 tous les 20 % (6 à 100 %). Relancer sur un garde le libère ; sur un de ses suiveurs le
   transforme en garde. Accroupi en visant le vide : libère tous ses gardes.
   Portée 10 → 18 · 300→220 CP / 60→40 · recharge 10 → 5 s.
9. **Exterior** — incantation : gèle tous les mobs hostiles (et ceux qui ciblent le joueur) dans une grande sphère
   autour de lui (au-dessus et en dessous aussi ; visible : sphère de particules qui s'étend).
   Rayon 20 → 200 · durée 5 s → 10 min · 1200→900 CP / 250→180 · recharge 90 → 50 s.
   **Exige la cuve d'Exterior du joueur** (ci-dessous), cerveau développé et réservoir plein : chaque lancement
   la vide entièrement. Sinon l'incantation s'arrête dès le début avec la raison (pas de cuve, cerveau à X %,
   énergie X / 400 000 IF).

## Cuve d'Exterior (2026-11-19, demande de l'utilisateur : « la machine cuve avec un gros cerveau comme dans l'anime ») — validée en jeu (« tout est bon nickel »)

- **Machine multibloc 5×5×8** (2026-11-19, d'abord 3×3×6) posée d'un seul objet (`academy:exterior_vat`,
  `ItemBlockMulti`) : centrée sur le bloc visé, il faut que les 200 emplacements soient libres. Casser n'importe
  quel bloc la retire en entier et rend l'objet (le développement et l'énergie sont perdus). Recette :
  `CRC / GBG / FFF` (C plaque de contrainte, R composant de résonance, G verre, B composant cérébral, F cadre de
  machine).
- **Liaison automatique à la pose** : le joueur qui la pose en devient le propriétaire et y est lié (sauvegardé dans
  `MentalOutData`). **Une seule cuve par joueur** : s'il en pose une autre alors que la sienne existe encore, il
  garde l'ancienne et la nouvelle n'appartient à personne (message avec la position de la sienne). La casser délie
  son propriétaire ; un lien vers une cuve disparue (cassée pendant qu'il était déconnecté) ne compte pas.
- **Énergie** (réseau sans fil d'AC, à lier à un nœud depuis l'onglet sans fil de son interface) : réservoir
  400 000 IF, bande passante 200 IF/t.
  1. **Développement du cerveau** : 20 IF/t pendant 30 min (720 000 IF). Sans assez d'énergie il ralentit / se met
     en pause ; il n'est jamais perdu.
  2. **Charge** : une fois le cerveau développé, le réservoir doit être plein pour lancer Exterior, qui le vide.
- Comme toute machine, elle ne se développe / charge que si son chunk est chargé ; Exterior la retrouve même si
  son chunk ne l'est pas (même dimension ou non).
- **Interface** (clic droit) : histogramme d'énergie, développement du cerveau (%), propriétaire, état
  (« En croissance », « Pas d'énergie », « En charge », « Prête ») et page sans fil.
- **Rendu** : socle et chapeau métalliques octogonaux, cuve en verre remplie d'un liquide nutritif lumineux ambré,
  plus orange que jaune (préférence de l'utilisateur ; d'abord bleu), qui s'illumine avec la charge, cerveau
  flottant (pulsation, léger balancement) qui grandit d'environ 13 % à sa taille finale (≈ 3 × 2,5 × 3,7 blocs)
  avec le développement, tenu par quatre câbles, bulles montantes. Bandeaux lumineux : rouge = pas d'énergie, bleu
  = croissance, cyan = charge, doré = prête. Le verre, le liquide et les bulles sont dessinés en passe 1 (après le
  terrain translucide) : sinon les tile entities dessinées après la cuve (machines AC, coffres…) passaient
  par-dessus le verre, qui n'écrit pas la profondeur. Seul le bloc d'origine appelle le rendu
  (`isInRenderDistance`), distance d'affichage 96 blocs.
- **Triche de test** : `/aim vat` (état de sa cuve liée), `/aim vat develop` (cerveau à 100 %), `/aim vat fill`
  (réservoir plein), `/aim vat reset` (tout à zéro) ; `/aimp <joueur> vat ...` pour un autre joueur.

## Fichiers

- Code : `src/main/java/cn/academy/ability/vanilla/mentalout/**`, `cn/academy/item/ItemRemoteControl.java`,
  mixins `cn/academy/mixin/{MobEntityMixin,MobEntityAccessor,BrainMixin,VillagerEntityMixin,FoxEntityInvoker,
  OcelotEntityInvoker}.java`.
- Cuve d'Exterior : `cn/academy/ability/vanilla/mentalout/vat/` (`BlockExteriorVat`, `TileExteriorVat`,
  `ContainerExteriorVat`, `MentalOutContent` = enregistrements, `client/GuiExteriorVat`, `client/RenderExteriorVat`) ;
  liaison dans `MentalOutData` / `MentalOutHelper#linkedVat` ; contrôle au début de l'incantation par
  `IncantationContext#serverCanStart`.
- Ressources : `assets/academy/textures/abilities/mentalout/**`, `textures/guis/icons/icon_mentalout.png`,
  `textures/items/{remote_control,factor_mentalout,exterior_vat}.png`,
  `textures/blocks/{exterior_vat_metal,exterior_vat_glass,exterior_vat_liquid,exterior_brain}.png`, modèles,
  recettes, table de butin de la cuve, traductions `en_us` / `fr_fr`, section `mentalout` de `config/default.conf`.
- Icônes générées par script (style des icônes du mod), remplaçables par de vrais dessins aux mêmes chemins.
