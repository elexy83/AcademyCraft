package cn.academy.entity;

import cn.academy.AcademyCraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/**
 * Entity types (the original registered @RegEntity classes with Forge's EntityRegistry, and spawned unregistered
 * effect entities on the client). 1.21 needs an EntityType for every entity:
 * <ul>
 *     <li>synced entities keep the 1.12 tracking settings (trackRange 32 blocks = 2 chunks, update freq, velocity)</li>
 *     <li>client-only effect entities are registered too but never spawned on the server</li>
 * </ul>
 */
public final class ACEntities {

    private ACEntities() {}

    // ---- Synced (@RegEntity) ----

    public static final EntityType<EntityBlock> ENTITY_BLOCK = synced("entity_block",
            EntityBlock::new, 1f, 1f, 3);

    public static final EntityType<MagManipEntityBlock> MAG_MANIP_ENTITY_BLOCK = synced("mag_manip_entity_block",
            MagManipEntityBlock::new, 1f, 1f, 10);

    public static final EntityType<EntityCoinThrowing> COIN_THROWING = synced("entity_coin_throwing",
            EntityCoinThrowing::new, 0.2f, 0.2f, 3);

    public static final EntityType<EntityMdBall> MD_BALL = synced("entity_md_ball",
            EntityMdBall::new, 0.6f, 1.8f, 3);

    public static final EntityType<EntityMagHook> MAG_HOOK = synced("entity_mag_hook",
            EntityMagHook::new, .5f, .5f, 3);

    public static final EntityType<EntitySilbarn> SILBARN = synced("entity_silbarn",
            EntitySilbarn::new, .4f, .4f, 3);

    // ---- Client side effect entities ----

    public static final EntityType<EntityArc> ARC = local("entity_arc", EntityArc::new, 0.6f, 1.8f);

    public static final EntityType<EntitySurroundArc> SURROUND_ARC = local("entity_surround_arc",
            EntitySurroundArc::new, 0.6f, 1.8f);

    public static final EntityType<EntityIntensifyEffect> INTENSIFY_EFFECT = local("entity_intensify_effect",
            EntityIntensifyEffect::new, 0.6f, 1.8f);

    public static final EntityType<EntityRailgunFX> RAILGUN_FX = local("entity_railgun_fx",
            EntityRailgunFX::new, 0.6f, 1.8f);

    public static final EntityType<EntityRippleMark> RIPPLE_MARK = local("entity_ripple_mark",
            EntityRippleMark::new, 2f, 2f);

    // Mental Out effects (not part of the original mod)
    public static final EntityType<cn.academy.ability.vanilla.mentalout.entity.EntityMindRing> MIND_RING =
            local("entity_mind_ring", cn.academy.ability.vanilla.mentalout.entity.EntityMindRing::new, 0.5f, 0.5f);
    public static final EntityType<cn.academy.ability.vanilla.mentalout.entity.EntityMindField> MIND_FIELD =
            local("entity_mind_field", cn.academy.ability.vanilla.mentalout.entity.EntityMindField::new, 1f, 1f);

    // Hydro Hand (not part of the original mod): the thrown sphere and the typhoon are real entities, the serpents
    // and the short effects are client only
    public static final EntityType<cn.academy.ability.vanilla.hydrohand.entity.EntityHydroSphere> HYDRO_SPHERE =
            EntityType.Builder.<cn.academy.ability.vanilla.hydrohand.entity.EntityHydroSphere>create(cn.academy.ability.vanilla.hydrohand.entity.EntityHydroSphere::new, SpawnGroup.MISC)
                    .dimensions(0.8f, 0.8f).maxTrackingRange(4).trackingTickInterval(10).disableSaving()
                    .build("entity_hydro_sphere");
    public static final EntityType<cn.academy.ability.vanilla.hydrohand.entity.EntityTyphoon> TYPHOON =
            EntityType.Builder.<cn.academy.ability.vanilla.hydrohand.entity.EntityTyphoon>create(cn.academy.ability.vanilla.hydrohand.entity.EntityTyphoon::new, SpawnGroup.MISC)
                    .dimensions(2f, 4f).maxTrackingRange(6).trackingTickInterval(20).disableSaving().disableSummon()
                    .build("entity_typhoon");
    public static final EntityType<cn.academy.ability.vanilla.hydrohand.entity.EntitySerpents> SERPENTS =
            local("entity_serpents", cn.academy.ability.vanilla.hydrohand.entity.EntitySerpents::new, 1f, 2f);
    public static final EntityType<cn.academy.ability.vanilla.hydrohand.entity.EntityHydroFx> HYDRO_FX =
            local("entity_hydro_fx", cn.academy.ability.vanilla.hydrohand.entity.EntityHydroFx::new, 0.5f, 0.5f);

    // Meltdowner (1.12 default entity size, except the shields: setSize(1.8, 1.8))
    public static final EntityType<EntityMdRaySmall> MD_RAY_SMALL = local("entity_md_ray_small", EntityMdRaySmall::new, 0.6f, 1.8f);
    public static final EntityType<EntityMDRay> MD_RAY = local("entity_md_ray", EntityMDRay::new, 0.6f, 1.8f);
    public static final EntityType<EntityBarrageRayPre> BARRAGE_RAY_PRE = local("entity_barrage_ray_pre", EntityBarrageRayPre::new, 0.6f, 1.8f);
    public static final EntityType<EntityMdRayBarrage> MD_RAY_BARRAGE = local("entity_md_ray_barrage", EntityMdRayBarrage::new, 0.6f, 1.8f);
    public static final EntityType<EntityMineRayBasic> MINE_RAY_BASIC = local("entity_mine_ray_basic", EntityMineRayBasic::new, 0.6f, 1.8f);
    public static final EntityType<EntityMineRayExpert> MINE_RAY_EXPERT = local("entity_mine_ray_expert", EntityMineRayExpert::new, 0.6f, 1.8f);
    public static final EntityType<EntityMineRayLuck> MINE_RAY_LUCK = local("entity_mine_ray_luck", EntityMineRayLuck::new, 0.6f, 1.8f);
    public static final EntityType<EntityMdShield> MD_SHIELD = local("entity_md_shield", EntityMdShield::new, 1.8f, 1.8f);
    public static final EntityType<EntityDiamondShield> DIAMOND_SHIELD = local("entity_diamond_shield", EntityDiamondShield::new, 1.8f, 1.8f);

    // Teleporter (1.12 default entity size)
    public static final EntityType<EntityTPMarking> TP_MARKING = local("entity_tp_marking", EntityTPMarking::new, 0.6f, 1.8f);
    public static final EntityType<EntityMarker> MARKER = local("entity_marker", EntityMarker::new, 0.6f, 1.8f);
    public static final EntityType<EntityBloodSplash> BLOOD_SPLASH = local("entity_blood_splash", EntityBloodSplash::new, 0.6f, 1.8f);

    // Vector manipulation (and the generic BloodSprayEffect)
    public static final EntityType<cn.academy.ability.vanilla.generic.client.effect.BloodSprayEffect> BLOOD_SPRAY =
            local("blood_spray_effect", cn.academy.ability.vanilla.generic.client.effect.BloodSprayEffect::new, 1.5f, 2.2f);
    public static final EntityType<cn.academy.ability.vanilla.generic.client.effect.SmokeEffect> SMOKE_EFFECT =
            local("smoke_effect", cn.academy.ability.vanilla.generic.client.effect.SmokeEffect::new, 1f, 1f);
    public static final EntityType<cn.academy.ability.vanilla.vecmanip.client.effect.ParabolaEffect> PARABOLA_EFFECT =
            local("parabola_effect", cn.academy.ability.vanilla.vecmanip.client.effect.ParabolaEffect::new, 0.6f, 1.8f);
    public static final EntityType<cn.academy.ability.vanilla.vecmanip.client.effect.WaveEffect> WAVE_EFFECT =
            local("wave_effect", cn.academy.ability.vanilla.vecmanip.client.effect.WaveEffect::new, 0.6f, 1.8f);
    public static final EntityType<cn.academy.ability.vanilla.vecmanip.client.effect.StormWingEffect> STORM_WING_EFFECT =
            local("storm_wing_effect", cn.academy.ability.vanilla.vecmanip.client.effect.StormWingEffect::new, 0.6f, 1.8f);
    public static final EntityType<cn.academy.ability.vanilla.vecmanip.skill.Tornado> PLASMA_TORNADO =
            local("plasma_tornado", cn.academy.ability.vanilla.vecmanip.skill.Tornado::new, 0.6f, 1.8f);
    public static final EntityType<cn.academy.ability.vanilla.vecmanip.client.effect.PlasmaBodyEffect> PLASMA_BODY_EFFECT =
            local("plasma_body_effect", cn.academy.ability.vanilla.vecmanip.client.effect.PlasmaBodyEffect::new, 10f, 10f);

    /** MineDetect's HandlerEntity (1.12 default entity size). */
    public static final EntityType<cn.academy.ability.vanilla.electromaster.skill.HandlerEntity> MINE_DETECT_HANDLER =
            local("mine_detect_handler", cn.academy.ability.vanilla.electromaster.skill.HandlerEntity::new, 0.6f, 1.8f);

    private static <T extends Entity> EntityType<T> synced(String id, EntityType.EntityFactory<T> factory,
                                                         float w, float h, int freq) {
        return EntityType.Builder.create(factory, SpawnGroup.MISC)
                .dimensions(w, h)
                .maxTrackingRange(2) // 32 blocks
                .trackingTickInterval(freq)
                .alwaysUpdateVelocity(true)
                .build(id);
    }

    private static <T extends Entity> EntityType<T> local(String id, EntityType.EntityFactory<T> factory,
                                                        float w, float h) {
        return EntityType.Builder.create(factory, SpawnGroup.MISC)
                .dimensions(w, h)
                .disableSaving()
                .disableSummon()
                .maxTrackingRange(0)
                .build(id);
    }

    private static void reg(String id, EntityType<?> type) {
        Registry.register(Registries.ENTITY_TYPE, AcademyCraft.id(id), type);
    }

    /** RegEntityImpl of the original. */
    public static void register() {
        reg("entity_block", ENTITY_BLOCK);
        reg("mag_manip_entity_block", MAG_MANIP_ENTITY_BLOCK);
        reg("entity_coin_throwing", COIN_THROWING);
        reg("entity_md_ball", MD_BALL);
        reg("entity_mag_hook", MAG_HOOK);
        reg("entity_silbarn", SILBARN);

        reg("entity_arc", ARC);
        reg("entity_surround_arc", SURROUND_ARC);
        reg("entity_intensify_effect", INTENSIFY_EFFECT);
        reg("entity_railgun_fx", RAILGUN_FX);
        reg("entity_ripple_mark", RIPPLE_MARK);
        reg("entity_mind_ring", MIND_RING);
        reg("entity_mind_field", MIND_FIELD);
        reg("entity_hydro_sphere", HYDRO_SPHERE);
        reg("entity_typhoon", TYPHOON);
        reg("entity_serpents", SERPENTS);
        reg("entity_hydro_fx", HYDRO_FX);
        reg("mine_detect_handler", MINE_DETECT_HANDLER);
        reg("entity_md_ray_small", MD_RAY_SMALL);
        reg("entity_md_ray", MD_RAY);
        reg("entity_barrage_ray_pre", BARRAGE_RAY_PRE);
        reg("entity_md_ray_barrage", MD_RAY_BARRAGE);
        reg("entity_mine_ray_basic", MINE_RAY_BASIC);
        reg("entity_mine_ray_expert", MINE_RAY_EXPERT);
        reg("entity_mine_ray_luck", MINE_RAY_LUCK);
        reg("entity_md_shield", MD_SHIELD);
        reg("entity_diamond_shield", DIAMOND_SHIELD);
        reg("entity_tp_marking", TP_MARKING);
        reg("entity_marker", MARKER);
        reg("entity_blood_splash", BLOOD_SPLASH);
        reg("blood_spray_effect", BLOOD_SPRAY);
        reg("smoke_effect", SMOKE_EFFECT);
        reg("parabola_effect", PARABOLA_EFFECT);
        reg("wave_effect", WAVE_EFFECT);
        reg("storm_wing_effect", STORM_WING_EFFECT);
        reg("plasma_tornado", PLASMA_TORNADO);
        reg("plasma_body_effect", PLASMA_BODY_EFFECT);
    }
}
