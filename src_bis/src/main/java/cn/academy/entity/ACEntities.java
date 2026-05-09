package cn.academy.entity;

import cn.academy.AcademyCraft;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/**
 * Registers all AcademyCraft entity types.
 * Called from AcademyCraft.onInitialize().
 *
 * Client-only visual entities use trackRangeBlocks(0) so the server never tracks them.
 * Synced entities use default tracking range (64 blocks).
 */
public final class ACEntities {

    // ---- Synced (server + client) ----

    public static final EntityType<EntityMdBall> MD_BALL = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("md_ball"),
            EntityType.Builder.<EntityMdBall>create(EntityMdBall::new, SpawnGroup.MISC)
                    .dimensions(0.5f, 0.5f)
                    .maxTrackingRange(64)
                    .build()
    );

    public static final EntityType<EntitySilbarn> SILBARN = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("silbarn"),
            EntityType.Builder.<EntitySilbarn>create(EntitySilbarn::new, SpawnGroup.MISC)
                    .dimensions(0.4f, 0.4f)
                    .maxTrackingRange(64)
                    .build()
    );

    public static final EntityType<EntityBlock> BLOCK_ENTITY = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("block_entity"),
            EntityType.Builder.<EntityBlock>create(EntityBlock::new, SpawnGroup.MISC)
                    .dimensions(1.0f, 1.0f)
                    .maxTrackingRange(64)
                    .build()
    );

    public static final EntityType<MagManipEntityBlock> MAG_MANIP_BLOCK = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("mag_manip_block"),
            EntityType.Builder.<MagManipEntityBlock>create(MagManipEntityBlock::new, SpawnGroup.MISC)
                    .dimensions(1.0f, 1.0f)
                    .maxTrackingRange(64)
                    .build()
    );

    public static final EntityType<EntityMagHook> MAG_HOOK = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("mag_hook"),
            EntityType.Builder.<EntityMagHook>create(EntityMagHook::new, SpawnGroup.MISC)
                    .dimensions(0.5f, 0.5f)
                    .maxTrackingRange(64)
                    .build()
    );

    public static final EntityType<EntityCoinThrowing> COIN_THROWING = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("coin_throwing"),
            EntityType.Builder.<EntityCoinThrowing>create(EntityCoinThrowing::new, SpawnGroup.MISC)
                    .dimensions(0.2f, 0.2f)
                    .maxTrackingRange(32)
                    .build()
    );

    // ---- Client-only visual entities (trackRangeBlocks(0) = never synced from server) ----

    public static final EntityType<EntityMDRay> MD_RAY = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("md_ray"),
            EntityType.Builder.<EntityMDRay>create(EntityMDRay::new, SpawnGroup.MISC)
                    .dimensions(0.1f, 0.1f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityMdRaySmall> MD_RAY_SMALL = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("md_ray_small"),
            EntityType.Builder.<EntityMdRaySmall>create(EntityMdRaySmall::new, SpawnGroup.MISC)
                    .dimensions(0.1f, 0.1f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityMdRayBarrage> MD_RAY_BARRAGE = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("md_ray_barrage"),
            EntityType.Builder.<EntityMdRayBarrage>create(EntityMdRayBarrage::new, SpawnGroup.MISC)
                    .dimensions(0.1f, 0.1f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityBarrageRayPre> BARRAGE_RAY_PRE = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("barrage_ray_pre"),
            EntityType.Builder.<EntityBarrageRayPre>create(EntityBarrageRayPre::new, SpawnGroup.MISC)
                    .dimensions(0.1f, 0.1f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityRailgunFX> RAILGUN_FX = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("railgun_fx"),
            EntityType.Builder.<EntityRailgunFX>create(EntityRailgunFX::new, SpawnGroup.MISC)
                    .dimensions(0.1f, 0.1f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityArc> ARC = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("arc"),
            EntityType.Builder.<EntityArc>create(EntityArc::new, SpawnGroup.MISC)
                    .dimensions(0.1f, 0.1f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntitySurroundArc> SURROUND_ARC = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("surround_arc"),
            EntityType.Builder.<EntitySurroundArc>create(EntitySurroundArc::new, SpawnGroup.MISC)
                    .dimensions(0.1f, 0.1f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityIntensifyEffect> INTENSIFY_EFFECT = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("intensify_effect"),
            EntityType.Builder.<EntityIntensifyEffect>create(EntityIntensifyEffect::new, SpawnGroup.MISC)
                    .dimensions(0.1f, 0.1f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityRippleMark> RIPPLE_MARK = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("ripple_mark"),
            EntityType.Builder.<EntityRippleMark>create(EntityRippleMark::new, SpawnGroup.MISC)
                    .dimensions(2.0f, 0.1f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityBloodSplash> BLOOD_SPLASH = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("blood_splash"),
            EntityType.Builder.<EntityBloodSplash>create(EntityBloodSplash::new, SpawnGroup.MISC)
                    .dimensions(1.0f, 1.0f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityDiamondShield> DIAMOND_SHIELD = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("diamond_shield"),
            EntityType.Builder.<EntityDiamondShield>create(EntityDiamondShield::new, SpawnGroup.MISC)
                    .dimensions(1.8f, 1.8f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityMdShield> MD_SHIELD = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("md_shield"),
            EntityType.Builder.<EntityMdShield>create(EntityMdShield::new, SpawnGroup.MISC)
                    .dimensions(1.8f, 1.8f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityMarker> MARKER = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("marker"),
            EntityType.Builder.<EntityMarker>create(EntityMarker::new, SpawnGroup.MISC)
                    .dimensions(0.5f, 0.5f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityTPMarking> TP_MARKING = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("tp_marking"),
            EntityType.Builder.<EntityTPMarking>create(EntityTPMarking::new, SpawnGroup.MISC)
                    .dimensions(0.5f, 1.8f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityMineRayBasic> MINE_RAY_BASIC = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("mine_ray_basic"),
            EntityType.Builder.<EntityMineRayBasic>create(EntityMineRayBasic::new, SpawnGroup.MISC)
                    .dimensions(0.1f, 0.1f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityMineRayExpert> MINE_RAY_EXPERT = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("mine_ray_expert"),
            EntityType.Builder.<EntityMineRayExpert>create(EntityMineRayExpert::new, SpawnGroup.MISC)
                    .dimensions(0.1f, 0.1f)
                    .maxTrackingRange(0)
                    .build()
    );

    public static final EntityType<EntityMineRayLuck> MINE_RAY_LUCK = Registry.register(
            Registries.ENTITY_TYPE,
            AcademyCraft.id("mine_ray_luck"),
            EntityType.Builder.<EntityMineRayLuck>create(EntityMineRayLuck::new, SpawnGroup.MISC)
                    .dimensions(0.1f, 0.1f)
                    .maxTrackingRange(0)
                    .build()
    );

    private ACEntities() {}

    /** Called from AcademyCraft.onInitialize() to trigger static init. */
    public static void register() {
        // Static fields above do the actual registration; this method triggers class loading.
    }
}
