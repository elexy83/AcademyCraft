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

    // Cyborg parts (not part of the original mod): the wave of the blade of water, client only
    public static final EntityType<cn.academy.cyborg.EntityWaterSlash> WATER_SLASH =
            local("water_slash", cn.academy.cyborg.EntityWaterSlash::new, 0.5f, 0.5f);

    // Dark Matter (not part of the original mod): the sphere, the white beetle and its balls are real entities, the
    // wings and the short effects are client only
    public static final EntityType<cn.academy.ability.vanilla.darkmatter.entity.EntityMatterSphere> MATTER_SPHERE =
            EntityType.Builder.<cn.academy.ability.vanilla.darkmatter.entity.EntityMatterSphere>create(cn.academy.ability.vanilla.darkmatter.entity.EntityMatterSphere::new, SpawnGroup.MISC)
                    .dimensions(0.8f, 0.8f).maxTrackingRange(4).trackingTickInterval(10).disableSaving()
                    .build("entity_matter_sphere");
    public static final EntityType<cn.academy.ability.vanilla.darkmatter.entity.EntityAntimatterBall> ANTIMATTER_BALL =
            EntityType.Builder.<cn.academy.ability.vanilla.darkmatter.entity.EntityAntimatterBall>create(cn.academy.ability.vanilla.darkmatter.entity.EntityAntimatterBall::new, SpawnGroup.MISC)
                    .dimensions(0.4f, 0.4f).maxTrackingRange(4).trackingTickInterval(10).disableSaving()
                    .build("entity_antimatter_ball");
    public static final EntityType<cn.academy.ability.vanilla.darkmatter.entity.EntityWhiteBeetle> WHITE_BEETLE =
            EntityType.Builder.<cn.academy.ability.vanilla.darkmatter.entity.EntityWhiteBeetle>create(cn.academy.ability.vanilla.darkmatter.entity.EntityWhiteBeetle::new, SpawnGroup.CREATURE)
                    .dimensions(1.0f, 0.8f).maxTrackingRange(10).build("white_beetle");
    public static final EntityType<cn.academy.ability.vanilla.darkmatter.entity.EntityWings> WINGS =
            local("entity_wings", cn.academy.ability.vanilla.darkmatter.entity.EntityWings::new, 1f, 2f);
    public static final EntityType<cn.academy.ability.vanilla.darkmatter.entity.EntityDMFx> DM_FX =
            local("entity_dm_fx", cn.academy.ability.vanilla.darkmatter.entity.EntityDMFx::new, 0.5f, 0.5f);

    // Liquid Shadow (not part of the original mod): the javelin, the disc and the clones are real entities, the shapes
    // held by the players and the short effects are client only
    public static final EntityType<cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidJavelin> LIQUID_JAVELIN =
            EntityType.Builder.<cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidJavelin>create(cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidJavelin::new, SpawnGroup.MISC)
                    .dimensions(0.4f, 0.4f).maxTrackingRange(4).trackingTickInterval(5).disableSaving()
                    .build("entity_liquid_javelin");
    public static final EntityType<cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidDisc> LIQUID_DISC =
            EntityType.Builder.<cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidDisc>create(cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidDisc::new, SpawnGroup.MISC)
                    .dimensions(0.6f, 0.25f).maxTrackingRange(4).trackingTickInterval(2).alwaysUpdateVelocity(true)
                    .disableSaving().build("entity_liquid_disc");
    public static final EntityType<cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidClone> LIQUID_CLONE =
            EntityType.Builder.<cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidClone>create(cn.academy.ability.vanilla.liquidshadow.entity.EntityLiquidClone::new, SpawnGroup.MISC)
                    .dimensions(0.6f, 1.8f).maxTrackingRange(10).build("liquid_clone");
    public static final EntityType<cn.academy.ability.vanilla.liquidshadow.entity.EntityLSAttach> LS_ATTACH =
            local("entity_ls_attach", cn.academy.ability.vanilla.liquidshadow.entity.EntityLSAttach::new, 1f, 2f);
    public static final EntityType<cn.academy.ability.vanilla.liquidshadow.entity.EntityLSFx> LS_FX =
            local("entity_ls_fx", cn.academy.ability.vanilla.liquidshadow.entity.EntityLSFx::new, 0.5f, 0.5f);

    // Security robots (not part of the original mod): the robot and its net are real entities, the net wrapped
    // around a catch is client only
    public static final EntityType<cn.academy.robot.EntitySecurityRobot> SECURITY_ROBOT =
            EntityType.Builder.<cn.academy.robot.EntitySecurityRobot>create(cn.academy.robot.EntitySecurityRobot::new, SpawnGroup.MISC)
                    .dimensions(0.6f, 1.2f).eyeHeight(0.8f).makeFireImmune().maxTrackingRange(10)
                    .build("security_robot");
    public static final EntityType<cn.academy.robot.EntityRobotNet> ROBOT_NET =
            EntityType.Builder.<cn.academy.robot.EntityRobotNet>create(cn.academy.robot.EntityRobotNet::new, SpawnGroup.MISC)
                    .dimensions(0.5f, 0.5f).maxTrackingRange(4).trackingTickInterval(5).disableSaving()
                    .build("entity_robot_net");
    public static final EntityType<cn.academy.robot.EntityCleaningRobot> CLEANING_ROBOT =
            EntityType.Builder.<cn.academy.robot.EntityCleaningRobot>create(cn.academy.robot.EntityCleaningRobot::new, SpawnGroup.MISC)
                    .dimensions(0.48f, 0.86f).eyeHeight(0.62f).makeFireImmune().maxTrackingRange(10)
                    .build("cleaning_robot");
    public static final EntityType<cn.academy.robot.EntityNetWrap> NET_WRAP =
            local("entity_net_wrap", cn.academy.robot.EntityNetWrap::new, 1f, 1f);

    // Enemies (not part of the original mod): the HsPS-15 powered suits and the shells of their shotgun
    public static final EntityType<cn.academy.enemy.EntityPoweredSuit> POWERED_SUIT =
            EntityType.Builder.<cn.academy.enemy.EntityPoweredSuit>create(cn.academy.enemy.EntityPoweredSuit::new, SpawnGroup.MONSTER)
                    .dimensions(1.2f, 2.5f).eyeHeight(2.15f).maxTrackingRange(10).build("hsps15");
    public static final EntityType<cn.academy.enemy.EntitySuitShell> SUIT_SHELL =
            EntityType.Builder.<cn.academy.enemy.EntitySuitShell>create(cn.academy.enemy.EntitySuitShell::new, SpawnGroup.MISC)
                    .dimensions(0.25f, 0.25f).maxTrackingRange(4).trackingTickInterval(5).disableSaving()
                    .build("entity_suit_shell");

    // Baba Yoshio (not part of the original mod): his robot dogs, his Mantis and its missiles, himself
    public static final EntityType<cn.academy.enemy.baba.EntityGreatDane> GREAT_DANE =
            EntityType.Builder.<cn.academy.enemy.baba.EntityGreatDane>create(cn.academy.enemy.baba.EntityGreatDane::new, SpawnGroup.MONSTER)
                    .dimensions(0.9f, 1.3f).eyeHeight(1.25f).maxTrackingRange(10).build("great_dane");
    public static final EntityType<cn.academy.enemy.baba.EntityMantis> MANTIS =
            EntityType.Builder.<cn.academy.enemy.baba.EntityMantis>create(cn.academy.enemy.baba.EntityMantis::new, SpawnGroup.MONSTER)
                    .dimensions(3.0f, 3.4f).eyeHeight(3.1f).makeFireImmune().maxTrackingRange(12).build("type_mantis");
    public static final EntityType<cn.academy.enemy.baba.EntityBaba> BABA =
            EntityType.Builder.<cn.academy.enemy.baba.EntityBaba>create(cn.academy.enemy.baba.EntityBaba::new, SpawnGroup.MISC)
                    .dimensions(0.6f, 1.8f).eyeHeight(1.62f).maxTrackingRange(10).build("baba_yoshio");
    // Sogiita Gunha (not part of the original mod), the seventh Level 5
    public static final EntityType<cn.academy.enemy.sogiita.EntitySogiita> SOGIITA =
            EntityType.Builder.<cn.academy.enemy.sogiita.EntitySogiita>create(cn.academy.enemy.sogiita.EntitySogiita::new, SpawnGroup.MISC)
                    .dimensions(0.6f, 1.8f).eyeHeight(1.62f).makeFireImmune().maxTrackingRange(12).build("sogiita_gunha");
    // Kuroyoru Umidori (not part of the original mod), the lances of compressed nitrogen of Bomber Lance
    public static final EntityType<cn.academy.enemy.kuroyoru.EntityKuroyoru> KUROYORU =
            EntityType.Builder.<cn.academy.enemy.kuroyoru.EntityKuroyoru>create(cn.academy.enemy.kuroyoru.EntityKuroyoru::new, SpawnGroup.MISC)
                    .dimensions(0.55f, 1.5f).eyeHeight(1.28f).maxTrackingRange(12).build("kuroyoru_umidori");
    public static final EntityType<cn.academy.enemy.kuroyoru.EntityBomberLance> BOMBER_LANCE =
            EntityType.Builder.<cn.academy.enemy.kuroyoru.EntityBomberLance>create(cn.academy.enemy.kuroyoru.EntityBomberLance::new, SpawnGroup.MISC)
                    .dimensions(0.3f, 0.3f).maxTrackingRange(8).trackingTickInterval(1).disableSaving()
                    .build("bomber_lance");
    // Rogue espers (not part of the original mod): the delinquent espers, their fireballs, their walls of flames, the
    // blocks they lift
    public static final EntityType<cn.academy.enemy.esper.EntityRogueEsper> ROGUE_ESPER =
            EntityType.Builder.<cn.academy.enemy.esper.EntityRogueEsper>create(cn.academy.enemy.esper.EntityRogueEsper::new, SpawnGroup.MONSTER)
                    .dimensions(0.6f, 1.8f).eyeHeight(1.62f).maxTrackingRange(10).build("rogue_esper");
    public static final EntityType<cn.academy.enemy.esper.EntityEsperFireball> ESPER_FIREBALL =
            EntityType.Builder.<cn.academy.enemy.esper.EntityEsperFireball>create(cn.academy.enemy.esper.EntityEsperFireball::new, SpawnGroup.MISC)
                    .dimensions(0.4f, 0.4f).maxTrackingRange(8).trackingTickInterval(1).disableSaving()
                    .build("esper_fireball");
    public static final EntityType<cn.academy.enemy.esper.EntityFlameWall> FLAME_WALL =
            EntityType.Builder.<cn.academy.enemy.esper.EntityFlameWall>create(cn.academy.enemy.esper.EntityFlameWall::new, SpawnGroup.MISC)
                    .dimensions(0.5f, 0.5f).makeFireImmune().maxTrackingRange(8).trackingTickInterval(20).disableSaving()
                    .build("flame_wall");
    public static final EntityType<cn.academy.enemy.esper.EntityLiftedBlock> LIFTED_BLOCK =
            EntityType.Builder.<cn.academy.enemy.esper.EntityLiftedBlock>create(cn.academy.enemy.esper.EntityLiftedBlock::new, SpawnGroup.MISC)
                    .dimensions(0.98f, 0.98f).makeFireImmune().maxTrackingRange(8).trackingTickInterval(10)
                    .build("lifted_block");
    public static final EntityType<cn.academy.enemy.baba.EntityMantisMissile> MANTIS_MISSILE =
            EntityType.Builder.<cn.academy.enemy.baba.EntityMantisMissile>create(cn.academy.enemy.baba.EntityMantisMissile::new, SpawnGroup.MISC)
                    .dimensions(0.3f, 0.3f).maxTrackingRange(6).trackingTickInterval(2).disableSaving()
                    .build("entity_mantis_missile");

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
        reg("water_slash", WATER_SLASH);
        reg("entity_matter_sphere", MATTER_SPHERE);
        reg("entity_antimatter_ball", ANTIMATTER_BALL);
        reg("white_beetle", WHITE_BEETLE);
        reg("entity_wings", WINGS);
        reg("entity_dm_fx", DM_FX);
        reg("entity_liquid_javelin", LIQUID_JAVELIN);
        reg("entity_liquid_disc", LIQUID_DISC);
        reg("liquid_clone", LIQUID_CLONE);
        reg("entity_ls_attach", LS_ATTACH);
        reg("entity_ls_fx", LS_FX);
        reg("security_robot", SECURITY_ROBOT);
        reg("entity_robot_net", ROBOT_NET);
        reg("entity_net_wrap", NET_WRAP);
        reg("cleaning_robot", CLEANING_ROBOT);
        reg("hsps15", POWERED_SUIT);
        reg("entity_suit_shell", SUIT_SHELL);
        reg("great_dane", GREAT_DANE);
        reg("type_mantis", MANTIS);
        reg("baba_yoshio", BABA);
        reg("entity_mantis_missile", MANTIS_MISSILE);
        reg("sogiita_gunha", SOGIITA);
        reg("kuroyoru_umidori", KUROYORU);
        reg("bomber_lance", BOMBER_LANCE);
        reg("rogue_esper", ROGUE_ESPER);
        reg("esper_fireball", ESPER_FIREBALL);
        reg("flame_wall", FLAME_WALL);
        reg("lifted_block", LIFTED_BLOCK);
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
