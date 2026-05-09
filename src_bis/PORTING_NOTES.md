# AcademyCraft — Fabric 1.21.1 Port Notes

**Original mod**: AcademyCraft (Lambda Innovation, 2013-2018)  
**Original stack**: Forge 1.12.2 + LambdaLib2 + Scala  
**Port stack**: Fabric 1.21.1, Fabric API 0.106.1, Java 21, Yarn 1.21.1+build.3  
**Port location**: `src_bis/` directory alongside original source  
**Language change**: All Scala converted to pure Java  

---

## Key Architecture Changes (LambdaLib2 → Fabric)

| Original (LambdaLib2/Forge) | Fabric 1.21.1 replacement |
|-----------------------------|--------------------------|
| `@RegistryMod` / `@StateEventCallback` | `ModInitializer.onInitialize()` |
| `@SideOnly(Side.CLIENT)` | `@Environment(EnvType.CLIENT)` + client sourceSet |
| `SimpleNetworkWrapper` / `@Listener` | `CustomPayload` + `PayloadTypeRegistry` + `ServerPlayNetworking` |
| `DataPart` / `EntityData` capability | `AttachmentType` (Fabric Data Attachments API) |
| Forge event bus (`@SubscribeEvent`) | Fabric event callbacks (`EventFactory.createArrayBacked`) |
| `WorldSavedData` | `PersistentState` |
| `BlockOre` | `ExperienceDroppingBlock` |
| `PropertyBool` / `PropertyInteger` | `BooleanProperty` / `IntProperty` |
| `@RegTileEntity` + `GameRegistry.register` | `BlockEntityType.Builder.create(...).build(null)` |
| `CreativeTabs` | `FabricItemGroup` + `ItemGroupEvents` |
| Forge OreDictionary | `TagKey<Block>` / `TagKey<Item>` (vanilla tags) |
| `ResourceLocation` | `Identifier.of(namespace, path)` |
| Scala companion object `$MODULE$` | Java `static final INSTANCE = new X()` singleton |
| Reflection `@Listener(channel=...)` system | Explicit `listen(channel, handler)` in `initListeners()` |
| LambdaLib2 `App` framework (Terminal) | TODO — no replacement yet |

---

## Files Created

### Build System
- `settings.gradle` — Fabric plugin management
- `gradle.properties` — versions: MC 1.21.1, Yarn 1.21.1+build.3, loader 0.16.9, Fabric API 0.106.1+1.21.1
- `build.gradle` — Fabric Loom 1.7, Java 21, split client sourceSet

### Resources
- `src/main/resources/fabric.mod.json` — entrypoints: `cn.academy.AcademyCraft` + `cn.academy.AcademyCraftClient`
- `src/main/resources/academy.mixins.json` + `academy.client.mixins.json` — empty mixin configs

### Core
- `cn/academy/AcademyCraft.java` — ModInitializer, registration order
- `cn/academy/AcademyCraftClient.java` — ClientModInitializer, key bindings, client network receivers

### Ability Framework (`cn/academy/ability/`)
- `Controllable.java` — base class with `activate(ClientRuntime, int keyID)`
- `Category.java` — RGBA color style, skill list, icon Identifiers
- `CategoryManager.java` — singleton, explicit `register()`, `finalizeRegistration()`
- `Skill.java` — `activateSingleKey()`, `setParent()`, `addSkillDep()`, `setPosition()`, `SingleKeyDelegate` inner class
- `context/Context.java` — `listen(channel, handler)`, `sendToSelf/Server/Client()`, `MSG_*` constants
- `context/ContextManager.java` — manages active contexts, routes messages via NetworkManager
- `context/ClientRuntime.java` — keyID → KeyDelegate map
- `ctrl/KeyDelegateHelper.java` — 5 slots + activate key, ClientTickEvents poll

### Player Data (`cn/academy/datapart/`)
- `ACDataAttachments.java` — registers `AttachmentType<AbilityData>` etc.
- `AbilityData.java` — `getAttachedOrCreate()`, NBT via `toNbt()`/`fromNbt()`, **CODEC IS PLACEHOLDER** (see Known Issues)
- `CPData.java` — CP/overload tracking, tick(), syncToClient()
- `CooldownData.java` — per-skill cooldown map
- `PresetData.java` — 3 presets × 5 ctrlID slots

### Events (`cn/academy/event/ability/`)
- All Fabric `Event<Callback>` via `EventFactory.createArrayBacked()`, with `dispatch()` helpers

### Energy System (`cn/academy/energy/`)
- `api/block/` — interfaces: IWirelessTile, IWirelessNode, IWirelessMatrix, IWirelessUser, IWirelessGenerator, IWirelessReceiver, ImagEnergyItem
- `impl/WirelessNet.java` — round-robin energy distribution
- `impl/WiWorldData.java` — extends PersistentState, keyed `"academy_wireless"`
- `impl/WirelessSystem.java` — server-tick handler

### Blocks (`cn/academy/block/block/`)
- `BlockGenericOre.java` — extends ExperienceDroppingBlock
- `ACBlockContainer.java` — Block + BlockEntityProvider, right-click → NamedScreenHandlerFactory
- `BlockNode.java` — BooleanProperty CONNECTED, IntProperty ENERGY, NodeType enum, getTicker()
- All others: thin stubs with `createBlockEntity()` + `getTicker()`

### Block Entities (`cn/academy/block/tileentity/`)
- `TileNode.java` — full NBT, IWirelessNode, BlockEntityUpdateS2CPacket, slot inventory, state sync
- `TileGeneratorBase.java` — abstract, pushes to WirelessHelper
- `TileSolarGen.java` — sky check + celestial angle
- `TileAbilityInterferer.java` / `TileCatEngine.java` — CPData.addInterf()

### Registration
- `ACBlocks.java` — 21 blocks via `Registry.register(Registries.BLOCK, ...)`
- `ACItems.java` — 28+ items, FabricItemGroup creative tab
- `ACBlockEntities.java` — 10 BlockEntityType registrations

### Networking (`cn/academy/network/NetworkManager.java`)
- 6 CustomPayload types: ContextActivate (C→S), ContextActivated (S→C), ContextMessage (both),
  ContextTerminate (S→C), CPDataSync (S→C), AbilityActivate (C→S)
- `PayloadTypeRegistry.playC2S/S2C().register()` + `ServerPlayNetworking.registerGlobalReceiver()`

### Vanilla Abilities — Electromaster (`cn/academy/ability/vanilla/electromaster/`)
- `CatElectromaster.java` — full category with 9 skills + deps + metal block/entity helpers
- Skills (all with Context inner class using `listen()` pattern):
  - `ArcGen.java` (lv1), `CurrentCharging.java` (lv1), `BodyIntensify.java` (lv2),
  - `MagMovement.java` (lv2), `MagManip.java` (lv3), `MineDetect.java` (lv4),
  - `ThunderBolt.java` (lv3), `Railgun.java` (lv5 — full port with RailgunDelegate + chargeTicks),
  - `ThunderClap.java` (lv5)

### Vanilla Abilities — Meltdowner (`cn/academy/ability/vanilla/meltdowner/`)
- `CatMeltdowner.java` — full category with 11 skills + deps
- Skills:
  - `ElectronBomb.java` (lv1), `RadiationIntensify.java` (lv1 passive),
  - `ScatterBomb.java` (lv2), `LightShield.java` (lv2),
  - `Meltdowner.java` (lv3 — charge/fire logic stubbed), `MineRayBasic.java` (lv3),
  - `RayBarrage.java` (lv4), `JetEngine.java` (lv4 — mark+dash stubbed), `MineRayExpert.java` (lv4),
  - `MineRayLuck.java` (lv5), `ElectronMissile.java` (lv5 — orbiting balls stubbed)

### Vanilla Abilities — Teleporter (`cn/academy/ability/vanilla/teleporter/`)
- `CatTeleporter.java` — full category with 9 skills + deps
- Skills:
  - `ThreateningTeleport.java` (lv1), `DimFoldingTheorem.java` (lv1 passive),
  - `PenetrateTeleport.java` (lv2), `MarkTeleport.java` (lv2 — set-mark/teleport-to-mark stubbed),
  - `FleshRipping.java` (lv3), `LocationTeleport.java` (lv3),
  - `ShiftTeleport.java` (lv4), `SpaceFluctuation.java` (lv4 passive),
  - `Flashing.java` (lv5)

### Vanilla Abilities — VecManip (`cn/academy/ability/vanilla/vecmanip/`)
- `CatVecManip.java` — full category with 9 skills + deps
- Skills:
  - `DirectedShock.java` (lv1), `Groundshock.java` (lv1),
  - `VecAccel.java` (lv2), `VecDeviation.java` (lv2),
  - `DirectedBlastwave.java` (lv3), `StormWing.java` (lv3),
  - `BloodRetrograde.java` (lv4), `VecReflection.java` (lv4),
  - `PlasmaCannon.java` (lv5)

### WorldGen
- `ACWorldGen.java` — stub, TODO: replace with Fabric datagen

---

## Known Issues / TODOs

### Critical (blocks compilation or runtime)

1. **`AbilityData.CODEC` is broken placeholder**  
   Current: `Codec.unit(AbilityData::new)` ignores NBT data entirely.  
   Fix: `NbtCompound.CODEC.xmap(AbilityData::fromNbt, AbilityData::toNbt)`  
   File: `cn/academy/datapart/AbilityData.java`

2. **VecManip dependency weights all 0.5f**  
   Original `CatVecManip.java` calls `setParent(skill)` with no exp requirement (defaults to 0).  
   Current port uses 0.5f as placeholder. Check original carefully — most calls pass no weight.  
   File: `cn/academy/ability/vanilla/vecmanip/CatVecManip.java`

3. **`Context.java` List method vestige**  
   Check for any stray method at end of Context.java that may not compile.  
   File: `cn/academy/ability/context/Context.java`

### High Priority (features not yet implemented)

4. **All skill `performServer()` / `serverTick()` bodies are TODO stubs**  
   Every skill has the correct Context structure but no actual game logic.  
   Order of priority:
   - Electromaster: ArcGen, CurrentCharging (static damage), ThunderBolt (RangedRayDamage)
   - Meltdowner: Meltdowner (RangedRayDamage.Reflectible), JetEngine (setPosition teleport)
   - Teleporter: ThreateningTeleport, LocationTeleport (raycast), MarkTeleport

5. **Entity classes not yet ported**  
   Many skills spawn entities: EntityRailgunFX, EntityMDRay, EntityMdBall, EntityMdRaySmall,
   EntityArc, EntitySurroundArc, EntityCoinThrowing, EntityMagHook, EntityMdShield,
   EntityMarker, EntityTPMarking, EntityBlock, EntityDiamondShield, EntityRippleMark.  
   These are referenced in skill logic TODOs.

6. **RangedRayDamage utility not ported**  
   Used by: Railgun, ThunderBolt, Meltdowner, MineRay skills.  
   Original: `cn.academy.util.RangedRayDamage` + `RangedRayDamage.Reflectible`  
   Fabric equivalent: use `ProjectileUtil.raycast()` / `ServerWorld.getOtherEntities()`

7. **AbilityContext / AbilityPipeline not ported**  
   Original: `cn.academy.ability.AbilityContext`, `AbilityPipeline`  
   Used by skills for CP consumption calculations and damage scaling.

8. **SkillDamageSource not ported**  
   Custom `DamageSource` subclass. Fabric 1.21 uses `DamageType` registry + `DamageSource` record.

9. **CalcEvent system not ported**  
   Original: `cn.academy.misc.event.CalcEvent` — events for modifying CP, overload, damage.  
   Critical for CPData.perform() correct behavior.

10. **Container / ScreenHandler not ported**  
    All machine GUIs (Node, Matrix, MetalFormer, ImagFusor, Developer, AbilityInterferer) need:
    `ScreenHandler`, `HandledScreen`, `ScreenHandlerType` registration.

11. **WorldGen uses runtime registration (deprecated)**  
    `ACWorldGen.java` stub uses TODO. Use Fabric datagen (`FabricDataGenerator` + JSON files in
    `data/academy/worldgen/`) for configured/placed features.

### Medium Priority (polish / content)

12. **Lang files not created**  
    `assets/academy/lang/en_us.json` — copy from original with key renames  
    (original uses `ac.ability.electromaster.arcgen.name` etc.)

13. **Model JSONs not created**  
    `assets/academy/models/item/*.json` — all items  
    `assets/academy/models/block/*.json` — all blocks  
    `assets/academy/blockstates/*.json`  

14. **Loot tables not created**  
    `data/academy/loot_tables/blocks/*.json` — ore drops, container drops

15. **Recipes not converted**  
    Original uses LambdaLib2's `.recipe` format. Convert to standard JSON shaped/shapeless recipes
    at `data/academy/recipe/*.json`.

16. **Item model predicates (multi-model items)**  
    `ItemInductionFactor` (4 variants) and `ItemMatrixCore` (3 variants) use NBT-based variant.
    Need custom `ItemPropertyFunction` + model JSON predicates.

17. **Terminal / App framework**  
    Original: LambdaLib2 `App`, `AppRegistry`, `Terminal` item + GUI.  
    Fabric has no equivalent; must rewrite using vanilla `ScreenHandler` or a custom GUI library.

18. **Client rendering**  
    GLSL shaders need updating to OpenGL 3.2+ core profile (Fabric/LWJGL3).  
    Entity renderers, particle factories, and HUD overlays need porting.

19. **SpaceFluctuation (passive dodge)**  
    Needs `LivingEntityDamageEvents` (Fabric API) to intercept incoming damage.

20. **Generic cross-category skills**  
    `GenericSkills.java` in `cn/academy/ability/vanilla/generic/` — brain/mind course skills.
    Check `GenericSkills.java` in port — currently a stub.

### Low Priority

21. **Config system**  
    Original: Forge configuration (`Skill.getOptionalFloat` backed by `AcademyCraft.config`).  
    Port: all return hardcoded defaults. Wire to `cloth-config` or simple TOML loader later.

22. **Forge Biome dict → Fabric BiomeModifications**  
    Ore biome placement: original used `BiomeDictionary`. Port should use Fabric
    `BiomeModifications` API + tag conditions.

23. **`EntityAffection` VecManip skill**  
    Present in original Scala (`EntityAffection.scala`) but not in Java source.  
    Omitted from port for now; add when implementing VecManip logic.

---

## Session History

| Session | Work Done |
|---------|-----------|
| Session 1 | Build system, fabric.mod.json, AcademyCraft.java, core ability framework, player data attachments, events, energy system |
| Session 2 | Blocks, block entities, items, registration classes, networking (CustomPayload), Electromaster category + 9 skills |
| Session 3 | Meltdowner category + 11 skills, Teleporter category + 9 skills, VecManip category + 9 skills, VanillaCategories.register() fix, this PORTING_NOTES.md |
| Session 4 | Fixed: AbilityData.CODEC (NbtCompound.xmap), Context.java stray method, VecManip dep weights (0.5→0.0). Created: AbilityContext.java, SkillDamageSource.java, ACEntities.java, LocalEntity.java, EntityRayBase.java, EntityMDRay.java, EntityArc.java, EntityRailgunFX.java, EntityMdBall.java, EntitySurroundArc.java, EntityRippleMark.java, RangedRayDamage.java (+ Reflectible). Implemented full game logic for: ArcGen (raycast+fire+ignite), CurrentCharging (energy block/item charger), ThunderBolt (primary+AoE+slowness), ThreateningTeleport, LocationTeleport, Flashing. |

---

## How to Resume Work

1. Read this file first for context.
2. Run `gradlew classes` from `src_bis/` to check compile errors.
3. Fix `AbilityData.CODEC` (issue #1 above) — it's the most critical data-loss bug.
4. Pick the next set of TODO stubs to implement:
   - Recommend starting with entity classes (EntityMDRay, EntityArc) since many skills depend on them.
   - Then implement RangedRayDamage utility.
   - Then fill in skill logic for Electromaster (simplest — ArcGen, CurrentCharging).
5. When porting skill logic from original Scala, key mappings:
   - `ctx.consume(overload, cp)` → call `CPData.perform(overload, cp)` on server
   - `ctx.getSkillExp` → `AbilityData.getSkillExp(skill)`
   - `ctx.addSkillExp(x)` → `AbilityData.addSkillExp(skill, x)`
   - `ctx.setCooldown(n)` → `CooldownData.setCooldown(skill, n)`
   - `sendToClient(MSG_X, args)` → `NetworkManager.sendContextMessage(MSG_X, args)` to all tracking players
   - `Raytrace.traceLiving(player, range)` → `ProjectileUtil.raycast(player, range, ...)` or custom raytrace
   - `RayTraceResult` → `HitResult` (with `BlockHitResult` / `EntityHitResult` subtypes in 1.21)
   - `player.world` → `player.getWorld()`
   - `player.posX/Y/Z` → `player.getX()/getY()/getZ()`
   - `entity.setDead()` → `entity.discard()`
   - `world.spawnEntity(e)` → `world.spawnEntity(e)`  *(same method name in 1.21)*
