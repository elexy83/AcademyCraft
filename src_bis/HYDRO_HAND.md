# Hydro Hand — catégorie ajoutée (contenu original, absent d'AcademyCraft 1.12)

**Validée en jeu par l'utilisateur le 2026-11-21** (« tout est bon »), après ses ajustements.

Pouvoir de **Wannai Kinuho** (Toaru Kagaku no Railgun) : la manipulation de l'eau. Demandée par l'utilisateur le
2026-11-21. Noms anglais proposés dans le style de Toaru, avec leur traduction française (`fr_fr`) ;
renommables.

- Id de catégorie `hydrohand` = **5** (les catégories ajoutées passent après les originales, dans l'ordre où elles
  ont été ajoutées : Mental Out garde l'id 4, voir `Category#addedOrder`). Couleur : bleu eau.
- Facteur d'induction `factor_hydrohand` (méta 5), obtenu comme les autres.

## Règle de base : les serpents d'eau

- Le sort 1 fait apparaître des **serpents d'eau** qui orbitent autour du joueur, à des hauteurs réparties du
  bassin jusqu'au-dessus de la tête (demande de l'utilisateur).
- Nombre de serpents : `1 + 5 × %` du sort 1, soit 1 (0 %), 2 (20 %), 3 (40 %), 4 (60 %), 5 (80 %), 6 (100 %).
- Les sorts **mobilisent** des serpents disponibles (ceux qui ne sont pas déjà utilisés). **Sans serpent
  disponible, aucun sort ne se lance**, sauf Rain Barrage.
- Tant que les serpents existent, le joueur **perd du CP petit à petit** (entretien, la régénération de CP est
  bloquée ; pas de surcharge ajoutée). L'entretien est suspendu quand le mode capacité est désactivé.
- **Fin des serpents** :
  - seau vide en main + touche du sort 1 → les serpents rentrent dans le seau (seau d'eau rendu) ;
  - CP épuisé, mort, changement de catégorie, ou tous les serpents perdus → l'eau est **perdue**.
- Les serpents sont sauvegardés avec le joueur (déconnexion / reconnexion) ; les sorts en cours s'arrêtent.
- HUD : sous le viseur, une goutte par serpent (pleine = disponible, pâle = mobilisé).

## Compétences

Les valeurs vont de 0 % à 100 % de la compétence (interpolation linéaire). Contrôles : *appui*, *maintien*
(la touche est tenue), *bascule* (appui = activer / désactiver).

### Niveau 1

1. **Water Serpents** / Serpents d'eau (`water_serpents`) — *appui*.
   - Seau d'eau en main (principale ou secondaire) : fait apparaître les serpents (le seau devient vide).
     CP 150 → 100, surcharge 40 → 25.
   - Seau vide en main, serpents présents : les serpents rentrent, le seau se remplit (gratuit).
   - Seau d'eau en main, serpents présents mais pas tous là (perdus) : les complète au maximum avec ce seau.
     CP 80 → 50, surcharge 20 → 12.
   - Entretien : (5 → 3) + 0,5 par serpent, en CP par seconde.
2. **Serpent Strike** / Frappe du serpent (`serpent_strike`, requiert Water Serpents) — *appui* : un serpent s'élance sur l'entité
   visée, la frappe puis revient. Portée 10 → 16, dégâts 5 → 10, CP 60 → 40, surcharge 14 → 9,
   recharge 0,8 → 0,3 s.

### Niveau 2

3. **Hydro Sphere** / Sphère d'eau (`hydro_sphere`, requiert Water Serpents 20 % et Serpent Strike 20 %) — *maintien* : tous les
   serpents disponibles fusionnent en une boule devant le joueur (0,6 s) ; relâcher la lance. Dégâts 5 → 8 par
   serpent au point d'impact, éclaboussure de rayon 2 → 3,5 (dégâts dégressifs) avec recul. Ensuite les serpents
   reviennent, **un est perdu**. Relâcher trop tôt annule (rien n'est dépensé). CP (140 → 90) + (20 → 12) par
   serpent, surcharge 40 → 25, recharge 3 → 1,5 s.
4. **Hydra Rush** / Assaut de l'hydre (`hydra_rush`, requiert Serpent Strike 80 % et Hydro Sphere 40 %) — *appui* : tous les serpents
   disponibles frappent l'entité visée l'un après l'autre (toutes les 0,1 s), puis reviennent. Portée 10 → 16,
   dégâts 4 → 8 par serpent, CP 45 → 30 et surcharge 10 → 6 par serpent, recharge 3 → 1,5 s.

### Niveau 3

5. **Aqua Armor** / Armure aquatique (`aqua_armor`, requiert Hydro Sphere 80 %) — *bascule* : un serpent devient une armure d'eau
   autour du joueur : **+0,5 à +5 icônes** d'armure (+1 à +10 points). Activation CP 100 → 60, surcharge
   25 → 15 ; entretien 6 → 3 CP/s. Le serpent revient à la désactivation.
6. **Serpent Vortex** / Vortex des serpents (`serpent_vortex`, requiert Hydra Rush 50 %) — *bascule* (d'abord un
   maintien, changé à la demande de l'utilisateur) : 3 serpents tournent très vite autour du joueur (il en faut 3
   disponibles) et blessent ce qu'ils touchent (rayon ~2,4) : dégâts 3 → 7 toutes les 0,5 s par entité, recul.
   Entretien 24 → 14 CP/s (sans surcharge, comme Aqua Armor), surcharge 35 → 22 à l'activation, recharge 2 → 1 s
   après l'arrêt.

### Niveau 4

7. **Cooling Flow** / Flux rafraîchissant (`cooling_flow`, requiert Aqua Armor 65 %) — *passif* : les serpents rafraîchissent le
   joueur : chaque serpent disponible réduit tous les coûts en CP de 2 % → 6 % (jusqu'à −36 % avec 6 serpents).
   Progresse tant que des serpents sont disponibles.
8. **Typhoon** / Typhon (`typhoon`, requiert Serpent Vortex 80 %) — *appui* : il faut 3 serpents disponibles, **perdus
   définitivement** ; crée un typhon à l'endroit visé pendant **30 s** (demande de l'utilisateur) : il attire les
   entités vers son centre et les blesse. Portée 20 → 40, rayon 3 → 7 (hauteur 2,5 × rayon), dégâts 2 → 5 par
   seconde, CP 450 → 320, surcharge 90 → 65, recharge 40 → 20 s.
9. **Hydro Drill** / Foreuse hydraulique (`hydro_drill`, requiert Typhoon 50 %) — *maintien* : un serpent devient une foreuse d'eau qui
   mine le bloc visé (comme les rayons miniers de Meltdowner : tout bloc qu'une pioche en diamant récolte ; le
   bloc donne ses objets). Portée 5 → 9, vitesse 0,2 → 0,9 de dureté par tick (pierre : 0,4 → 0,1 s ;
   obsidienne : 12,5 → 2,8 s), CP 18 → 10 par seconde, surcharge 30 → 18 au début, recharge 1 → 0,4 s.

### Niveau 5

10. **Rain Barrage** / Mitraille de pluie (`rain_barrage`, requiert Typhoon 100 %) — *maintien*, **seulement sous la pluie**, sans
    serpent : les gouttes de pluie environnantes mitraillent la cible visée. Portée 18 → 32, 5 → 10 gouttes par
    seconde, dégâts 1,5 → 3 par goutte, CP 14 → 9 et surcharge 3 → 2 par goutte, recharge 1,5 → 0,75 s.

## Arbre (terminal / développeur)

Liaisons = prérequis (toutes affichées, aucune ne traverse une icône, vérifié par script) :
Water Serpents → Serpent Strike → Hydra Rush → Serpent Vortex → Typhoon → Hydro Drill / Rain Barrage ;
Water Serpents + Serpent Strike → Hydro Sphere → Hydra Rush / Aqua Armor → Cooling Flow.

## Effets et sons

- Effets dans le style d'AC (pas de particules vanilla) : serpents = tubes d'eau translucides texturés et animés,
  effilés jusqu'à une pointe au bout de la queue, l'ondulation allant de la tête vers la queue ; boule ondulante,
  coque d'eau pour l'armure, entonnoir de bandes d'eau tournantes pour le typhon, traînées de gouttes pour Rain
  Barrage, anneaux d'éclaboussure aux impacts.
- Serpent Strike / Hydra Rush : le serpent entier quitte son orbite, traverse la cible de côté en la frappant au
  passage (à mi-effet, quand le serveur inflige les dégâts) et revient en boucle (demande de l'utilisateur : pas de
  grand tentacule partant du joueur).
- Hydro Drill : seulement un bout de foreuse en eau au bloc visé (cône aux arêtes en spirale qui tournent, embruns),
  sans rayon depuis le joueur (demande de l'utilisateur).
- Sons : sons d'eau de Minecraft pour commencer (seau, éclaboussures, bulles, tourbillon) ; des sons originaux
  pourront venir ensuite.

## Fichiers

- Code : `src/main/java/cn/academy/ability/vanilla/hydrohand/**` ; `CPData#consumeUpkeep` (consommation
  d'entretien sans surcharge) ; `Category#addedOrder` + `CategoryManager#bake`.
- Ressources : `textures/abilities/hydrohand/**`, `textures/guis/icons/icon_hydrohand.png`,
  `textures/items/factor_hydrohand.png`, `textures/effects/hydro_*.png`, traductions `en_us` / `fr_fr`, section
  `hydrohand` de `config/default.conf`.
