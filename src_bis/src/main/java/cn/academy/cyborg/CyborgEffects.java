package cn.academy.cyborg;

import cn.academy.ACItems;
import cn.academy.AcademyCraft;
import cn.academy.Resources;
import cn.academy.ability.vanilla.electromaster.skill.Railgun;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.vecmanip.skill.VecReflection;
import cn.academy.datapart.CPData;
import cn.academy.enemy.esper.EntityFlameWall;
import cn.academy.enemy.kuroyoru.EntityBomberLance;
import cn.academy.enemy.sogiita.GunhaParticles;
import cn.academy.event.ability.CalcEvent;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.LivingAttackEvent;
import cn.lambdalib2.event.forge.LivingHurtEvent;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.Blocks;
import cn.academy.robot.EntityCleaningRobot;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributeModifier.Operation;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** What the cyborg parts do on the server (not part of the original mod, see CYBORG.md). */
public final class CyborgEffects {

    private CyborgEffects() {}

    public static final RegistryKey<DamageType> WATER = damage("water_cutter"), BLADE = damage("ultrasonic_blade"),
            RAILGUN = damage("railgun_arm"), STRAIN = damage("quick_iris");

    /** A short circuit (ticks); how long the heart keeps him frozen, until it can do it again (10 minutes). */
    public static final int SHORT = 100, FREEZE = 80, HEART = 12000;
    /** The extra arm: it aims, then fires; its rest. Its lance is fired once the blow's invulnerability is over. */
    public static final int AIM = 8, LANCE_REST = 30;
    /** The railgun arm: its charge, its rest with its own capacitor. */
    public static final int CHARGE = 20, RAIL_REST = 200;
    public static final double RAIL_RANGE = 45;
    /** The nitrogen cutter: the arm is drawn back, the blade of nitrogen turns (see WaterSlash); its rest. */
    public static final int WATER_READY = 3, WATER_TURN = 4, WATER_REST = 120;
    /** The blade: it unfolds, then cuts; its reach, its rest. */
    public static final int SLASH = 6, SLASH_REST = 80;
    public static final double SLASH_RANGE = 3.8;
    public static final int ECHO_REST = 240;
    public static final double ECHO_RANGE = 24;

    private static RegistryKey<DamageType> damage(String id) {
        return RegistryKey.of(RegistryKeys.DAMAGE_TYPE, AcademyCraft.id(id));
    }

    // ---- What they add to his attributes

    private record Bonus(RegistryEntry<EntityAttribute> attribute, double value, Operation op) {}

    private static final Map<CyborgPart, Bonus[]> BONUSES = new EnumMap<>(Map.of(
            CyborgPart.SPRINT_LEGS, new Bonus[] {
                    new Bonus(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.30, Operation.ADD_MULTIPLIED_BASE),
                    new Bonus(EntityAttributes.GENERIC_JUMP_STRENGTH, 0.16, Operation.ADD_VALUE),
                    new Bonus(EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, 4, Operation.ADD_VALUE),
                    new Bonus(EntityAttributes.GENERIC_FALL_DAMAGE_MULTIPLIER, -0.5, Operation.ADD_MULTIPLIED_TOTAL),
                    new Bonus(EntityAttributes.GENERIC_STEP_HEIGHT, 0.45, Operation.ADD_VALUE) },
            CyborgPart.ARMORED_TORSO, new Bonus[] {
                    new Bonus(EntityAttributes.GENERIC_ARMOR, 8, Operation.ADD_VALUE),
                    new Bonus(EntityAttributes.GENERIC_ARMOR_TOUGHNESS, 4, Operation.ADD_VALUE),
                    new Bonus(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.4, Operation.ADD_VALUE) },
            CyborgPart.MICROMANIPULATOR, new Bonus[] {
                    new Bonus(EntityAttributes.PLAYER_BLOCK_BREAK_SPEED, 0.6, Operation.ADD_MULTIPLIED_BASE) }));
    private static final Map<CyborgPart, Identifier> IDS = new EnumMap<>(CyborgPart.class);
    private static final Identifier HELD = AcademyCraft.id("cyborg/held"), SHORTED = AcademyCraft.id("cyborg/shorted");

    static {
        for (CyborgPart part : BONUSES.keySet()) {
            IDS.put(part, AcademyCraft.id("cyborg/" + part.id));
        }
    }

    private static void apply(ServerPlayerEntity p, RegistryEntry<EntityAttribute> attribute, Identifier id, double value,
                              Operation op, boolean on) {
        EntityAttributeInstance a = p.getAttributeInstance(attribute);
        if (a != null && a.hasModifier(id) != on) {
            if (on) {
                a.addTemporaryModifier(new EntityAttributeModifier(id, value, op));
            } else {
                a.removeModifier(id);
            }
        }
    }

    private static void attributes(ServerPlayerEntity p, CyborgData d) {
        BONUSES.forEach((part, list) -> {
            boolean on = d.usable(part);
            for (Bonus b : list) {
                apply(p, b.attribute, IDS.get(part), b.value, b.op, on);
            }
        });
        boolean held = still(d);
        apply(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, HELD, -1, Operation.ADD_MULTIPLIED_TOTAL, held);
        apply(p, EntityAttributes.GENERIC_JUMP_STRENGTH, HELD, -1, Operation.ADD_MULTIPLIED_TOTAL, held);
        apply(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, SHORTED, -0.35, Operation.ADD_MULTIPLIED_TOTAL,
                d.shorted > 0 && d.has(CyborgPart.SPRINT_LEGS));
    }

    /** Frozen, or held by the Cyborg Therapy Unit: he doesn't move, his hands and his ability do nothing. */
    private static boolean still(CyborgData d) {
        return d.frozen > 0 || d.held > 0;
    }

    static boolean isStill(PlayerEntity p) {
        CyborgData d = CyborgData.find(p);
        return d != null && still(d);
    }

    static void interfere(ServerPlayerEntity p, CyborgData d) {
        CPData.get(p).addInterf("cyborg", () -> still(d));
    }

    // ---- Every tick

    static void tick(ServerPlayerEntity p, CyborgData d) {
        if (!d.any() && !d.refresh && d.held == 0 && d.frozen == 0) {
            return;
        }
        if (d.held > 0 && --d.held == 0) {
            d.refresh = true;
            d.sync();
        }
        if (d.refresh || p.age % 10 == 0) {
            d.refresh = false;
            attributes(p, d);
            nightVision(p, d);
        }
        for (int i = 0; i < d.cooldown.length; ++i) {
            d.cooldown[i] = Math.max(0, d.cooldown[i] - 1);
        }
        if (d.wasShorted && d.shorted == 0) {
            d.wasShorted = false;
            attributes(p, d);
        }
        freezing(p, d);
        if (!p.isAlive() || p.isSpectator()) {
            d.lanceIn = d.charging = d.water = d.slashIn = 0;
            return;
        }
        if (d.lanceIn > 0 && --d.lanceIn == 0) {
            lance(p, d);
        }
        if (d.charging > 0 && --d.charging == 0) {
            shoot(p, d);
        }
        if (d.water > 0) {
            --d.water;
            water(p, d);
        }
        if (d.slashIn > 0 && --d.slashIn == 0) {
            slash(p);
        }
        camouflage(p, d);
        if (d.shorted > 0 && p.age % 6 == 0 && p.getWorld() instanceof ServerWorld w) {
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getBodyY(0.55), p.getZ(), 5, 0.3, 0.5, 0.3, 0.3);
        }
        if (d.heart == 1 && d.has(CyborgPart.CRYOGENIC_HEART)) {
            tell(p, "heart_ready", Formatting.AQUA);
        }
    }

    // ---- The keys

    /** The player uses the part of a slot. */
    static void use(ServerPlayerEntity p, CyborgData d, CyborgSlot slot) {
        CyborgPart part = d.get(slot);
        if (part == null || !p.isAlive() || p.isSpectator() || d.held > 0 || d.frozen > 0) {
            return;
        }
        if (d.shorted > 0) {
            tell(p, "fail.short", Formatting.RED);
            return;
        }
        if (d.cooldown[part.ordinal()] > 0) {
            return;
        }
        switch (part) {
            case RAILGUN_ARM -> charge(p, d);
            case WATER_CUTTER -> {
                d.water = WATER_READY + WATER_TURN;
                d.cool(part, WATER_REST);
                d.act(CyborgData.Act.WATER, 0);
                sound(p, SoundEvents.ITEM_BUCKET_FILL, 0.6f, 1.8f);
                reveal(d);
            }
            case ULTRASONIC_BLADE -> {
                d.slashIn = SLASH;
                d.cool(part, SLASH_REST);
                d.act(CyborgData.Act.SLASH, 0);
                sound(p, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE.value(), 0.9f, 1.5f);
                sound(p, SoundEvents.BLOCK_BEACON_AMBIENT, 0.6f, 2f);
                reveal(d);
            }
            case NIGHT_VISION_EYE -> {
                d.night = !d.night;
                d.cool(part, 5);
                d.act(CyborgData.Act.NIGHT, d.night ? 1 : 0);
                d.sync();
                nightVision(p, d);
                sound(p, d.night ? SoundEvents.BLOCK_COPPER_BULB_TURN_ON : SoundEvents.BLOCK_COPPER_BULB_TURN_OFF, 0.7f, 1.6f);
            }
            case ECHO_FILTER_EYE -> {
                d.cool(part, ECHO_REST);
                d.act(CyborgData.Act.ECHO, 0);
                sound(p, Resources.sound("em.minedetect"), 0.5f, 1.4f);
            }
            default -> {}
        }
    }

    private static void sound(ServerPlayerEntity p, SoundEvent s, float volume, float pitch) {
        p.getWorld().playSound(null, p.getX(), p.getY() + 1, p.getZ(), s, SoundCategory.PLAYERS, volume, pitch);
    }

    private static void tell(ServerPlayerEntity p, String key, Formatting color) {
        p.sendMessage(Text.translatable("ac.cyborg." + key).formatted(color), true);
    }

    private static DamageSource source(ServerPlayerEntity p, RegistryKey<DamageType> type) {
        return p.getDamageSources().create(type, p);
    }

    // ---- The railgun arm

    private static ItemStack coin(ServerPlayerEntity p) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); ++i) {
            if (inv.getStack(i).isOf(ACItems.coin)) {
                return inv.getStack(i);
            }
        }
        return ItemStack.EMPTY;
    }

    private static void charge(ServerPlayerEntity p, CyborgData d) {
        if (d.charging > 0) {
            return;
        }
        if (!p.isCreative() && coin(p).isEmpty()) {
            tell(p, "fail.no_coin", Formatting.RED);
            return;
        }
        d.charging = CHARGE;
        d.act(CyborgData.Act.CHARGE, 0);
        sound(p, SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.7f, 1.7f);
        sound(p, Resources.sound("em.arc_weak"), 0.4f, 1.2f);
        reveal(d);
    }

    /** With the power of an Electromaster who knows the Railgun, or else with its own capacitor. */
    private static void shoot(ServerPlayerEntity p, CyborgData d) {
        if (!p.isCreative()) {
            ItemStack coin = coin(p);
            if (coin.isEmpty()) {
                return;
            }
            coin.decrement(1);
        }
        if (Railgun.INSTANCE.canFireFromArm(p)) {
            d.cool(CyborgPart.RAILGUN_ARM, Railgun.INSTANCE.fireFromArm(p));
            d.act(CyborgData.Act.SHOT, 0);
            return;
        }
        Vec3d eye = p.getEyePos(), look = p.getRotationVec(1);
        double length = eye.distanceTo(wall(p, eye, eye.add(look.multiply(RAIL_RANGE))));
        for (Entity e : along(p, eye, look, length, 0.6)) {
            e.damage(source(p, RAILGUN), 35);
            if (VecReflection.reflects(e)) {   // it goes no further
                length = eye.distanceTo(e.getPos());
                break;
            }
        }
        d.cool(CyborgPart.RAILGUN_ARM, RAIL_REST);
        d.act(CyborgData.Act.SHOT, Math.max(1, (int) (length * 10)));
        if (p.getWorld() instanceof ServerWorld w) {
            Vec3d end = eye.add(look.multiply(length));
            GunhaParticles.sparks(w, end, 14, 0.5, 0xFFB45A);
            w.spawnParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 1, 0, 0, 0, 0);
        }
    }

    // ---- Rays

    private static Vec3d wall(ServerPlayerEntity p, Vec3d from, Vec3d to) {
        HitResult hit = p.getWorld().raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getPos();
    }

    private static boolean canHurt(ServerPlayerEntity p, Entity e) {
        return e != p && e.isAlive() && !e.isSpectator() && e.canHit() && !e.isConnectedThroughVehicle(p);
    }

    /** What is along a ray, the nearest first. */
    private static List<Entity> along(ServerPlayerEntity p, Vec3d from, Vec3d dir, double length, double margin) {
        Vec3d to = from.add(dir.multiply(length));
        List<Entity> out = new ArrayList<>();
        for (Entity e : p.getWorld().getOtherEntities(p, new Box(from, to).expand(margin + 1), e -> canHurt(p, e))) {
            Box b = e.getBoundingBox().expand(margin);
            if (b.contains(from) || b.raycast(from, to).isPresent()) {
                out.add(e);
            }
        }
        out.sort(Comparator.comparingDouble(p::squaredDistanceTo));
        return out;
    }

    // ---- The nitrogen cutter

    /** His arm is drawn back, then the blade of nitrogen turns in front of him: it cuts what it meets, and puts out the fires. */
    private static void water(ServerPlayerEntity p, CyborgData d) {
        int k = WATER_TURN - d.water;
        if (k < 0 || !(p.getWorld() instanceof ServerWorld w)) {
            return;
        }
        if (k == 0) {
            WaterSlash s = d.slash = WaterSlash.of(p.getEyePos(), p.getYaw(), p.getPitch(), p.getScale());
            d.slashEnd = 1;
            d.cut.clear();
            d.walls.clear();
            for (PlayerEntity e : w.getPlayers()) {   // it breaks where it touches the first one whose Vector Reflection is on
                if (canHurt(p, e) && VecReflection.reflects(e) && s.cuts(e.getBoundingBox(), WaterSlash.HALF, -WaterSlash.HALF) && p.canSee(e)) {
                    d.walls.add(e.getId());
                    d.slashEnd = Math.min(d.slashEnd, (float) MathHelper.clamp(0.5 - s.edgeOf(e.getBoundingBox()) / WaterSlash.HALF / 2, 0.04, 1));
                }
            }
            d.act(CyborgData.Act.WAVE, WaterSlash.pack(p.getYaw(), p.getPitch(), d.slashEnd));
            sound(p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 1.3f);   // a blade (2026-12-15: it was the whoosh of a trident)
            sound(p, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.45f, 1.8f);   // (the hiss of the nitrogen)
            return;
        }
        WaterSlash s = d.slash;
        double first = WaterSlash.angle(WaterSlash.ease((k - 1) / (float) WATER_TURN)),
                last = WaterSlash.angle(Math.min(d.slashEnd, WaterSlash.ease(k / (float) WATER_TURN)));
        if (s == null || last >= first) {
            return;
        }
        Box around = Box.of(s.from(), 2, 2, 2).expand(WaterSlash.RANGE);
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, around, x -> canHurt(p, x))) {
            if (!d.cut.contains(e.getId()) && s.cuts(e.getBoundingBox(), first, last) && !spares(p, e) && p.canSee(e) && !behind(w, d, s, e)) {
                d.cut.add(e.getId());
                e.extinguish();
                // (more for blazes: the cold; the user's choice, 2026-12-15)
                if (e.damage(source(p, WATER), e.getType() == EntityType.BLAZE ? 21 : 14) && !VecReflection.reflects(e)) {
                    e.takeKnockback(0.35, p.getX() - e.getX(), p.getZ() - e.getZ());
                }
                w.spawnParticles(ParticleTypes.SNOWFLAKE, e.getX(), s.from().y, e.getZ(), 14, e.getWidth() / 2, 0.15, e.getWidth() / 2, 0.05);
            }
        }
        putOut(p, w, s, first, last, around);
    }

    /** Whether one of the Vector Reflections that stopped the blade stands between it and him. */
    private static boolean behind(ServerWorld w, CyborgData d, WaterSlash s, Entity e) {
        Vec3d to = e.getBoundingBox().getCenter();
        for (int i = 0; i < d.walls.size(); ++i) {
            Entity r = w.getEntityById(d.walls.getInt(i));
            if (r != null && r != e && (r.getBoundingBox().contains(s.from()) || r.getBoundingBox().raycast(s.from(), to).isPresent())) {
                return true;
            }
        }
        return false;
    }

    /** The fires under the blade while it turns from an angle to a lower one. */
    private static void putOut(ServerPlayerEntity p, ServerWorld w, WaterSlash s, double first, double last, Box around) {
        for (BlockPos at : BlockPos.iterate(BlockPos.ofFloored(around.getMinPos()), BlockPos.ofFloored(around.getMaxPos()))) {
            if (w.getBlockState(at).getBlock() instanceof AbstractFireBlock && wets(p, s, at.toCenterPos(), first, last) &&
                    w.canPlayerModifyAt(p, at)) {
                w.setBlockState(at, Blocks.AIR.getDefaultState());
                w.playSound(null, at, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 0.5f, 1.8f);
            }
        }
        for (EntityFlameWall f : w.getEntitiesByClass(EntityFlameWall.class, around, x -> true)) {
            for (int i = -2; i <= 2; ++i) {
                if (wets(p, s, f.getPos().add(f.along().multiply(i * f.getWallWidth() / 5)).add(0, f.getWallHeight() / 2, 0), first, last)) {
                    f.douse();
                    break;
                }
            }
        }
    }

    /** Whether its nitrogen falls there: near its plane or under it, nothing solid between. */
    private static boolean wets(ServerPlayerEntity p, WaterSlash s, Vec3d at, double first, double last) {
        double above = s.above(at), a = s.angleOf(at);
        return above > -2.4 && above < 0.9 && a >= last - 0.06 && a < first + 0.06 && at.distanceTo(s.from()) < WaterSlash.RANGE + 0.7 &&
                wall(p, s.from(), at).squaredDistanceTo(at) < 0.8;
    }

    /** Those his blades spare: his pets and his robots, the minds he controls, his team. */
    private static boolean spares(ServerPlayerEntity p, LivingEntity e) {
        return p.isTeammate(e) || MentalOutHelper.isAllyOf(e, p) || e instanceof EntityCleaningRobot r && r.isOwner(p);
    }

    // ---- The ultrasonic blade

    private static void slash(ServerPlayerEntity p) {
        sound(p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 0.8f);
        sound(p, SoundEvents.ITEM_TRIDENT_RETURN, 0.8f, 1.8f);
        Vec3d eye = p.getEyePos(), look = p.getRotationVec(1);
        for (LivingEntity e : p.getWorld().getEntitiesByClass(LivingEntity.class,
                p.getBoundingBox().expand(SLASH_RANGE + 1), x -> canHurt(p, x))) {
            Vec3d at = e.getPos().add(0, MathHelper.clamp(eye.y - e.getY(), 0, e.getHeight()), 0), to = at.subtract(eye);
            double far = to.length() - e.getWidth() / 2;
            if (far < SLASH_RANGE && (far < 0.6 || to.normalize().dotProduct(look) > 0.45) && !spares(p, e) && p.canSee(e)) {
                if (e.damage(source(p, BLADE), 16) && !VecReflection.reflects(e)) {
                    e.takeKnockback(0.5, -look.x, -look.z);
                }
            }
        }
    }

    // ---- The extra arm

    /** Where its palm is when it aims: over his right shoulder. */
    public static Vec3d palm(PlayerEntity p) {
        double a = Math.toRadians(p.bodyYaw), s = Math.sin(a), c = Math.cos(a), up = p.isInSneakingPose() ? 1.45 : 1.78;
        return p.getPos().add(-c * 0.58 - s * 0.42, up * p.getScale(), -s * 0.58 + c * 0.42);
    }

    private static void lance(ServerPlayerEntity p, CyborgData d) {
        if (!d.usable(CyborgPart.CYBORG_ARM) || !(p.getWorld() instanceof ServerWorld w)) {
            return;
        }
        Vec3d palm = palm(p), dir = p.getRotationVec(1);
        Entity t = w.getEntityById(d.lanceTarget);
        if (t != null && t.isAlive() && t.squaredDistanceTo(p) < 24 * 24) {
            Vec3d to = t.getPos().add(0, t.getHeight() * 0.55, 0).subtract(palm);
            dir = to.add(t.getVelocity().multiply(to.length() / 2.4)).normalize();
        }
        EntityBomberLance l = new EntityBomberLance(w, p, 0.10f, 6).relentless();
        l.launch(palm, dir, 2.4);
        w.spawnEntity(l);
        w.spawnParticles(GunhaParticles.smoke(EntityBomberLance.WHITE, 0.3f), palm.x, palm.y, palm.z, 3, 0.05, 0.05, 0.05, 0.02);
        w.playSound(null, palm.x, palm.y, palm.z, SoundEvents.ENTITY_BREEZE_SHOOT, SoundCategory.PLAYERS, 0.6f,
                1.5f + p.getRandom().nextFloat() * 0.2f);
    }

    // ---- The eyes

    private static boolean ours(StatusEffectInstance e) {
        return e != null && e.isAmbient() && !e.shouldShowParticles() && !e.shouldShowIcon();
    }

    /** An effect of a part: no icon, no particles. Renewed while on; taken away when off. */
    private static void effect(ServerPlayerEntity p, RegistryEntry<StatusEffect> effect, boolean on, int ticks, int renew) {
        StatusEffectInstance e = p.getStatusEffect(effect);
        if (on) {
            if (e == null || ours(e) && e.getDuration() < renew) {
                p.addStatusEffect(new StatusEffectInstance(effect, ticks, 0, true, false, false));
            }
        } else if (ours(e)) {
            p.removeStatusEffect(effect);
        }
    }

    private static void nightVision(ServerPlayerEntity p, CyborgData d) {
        effect(p, StatusEffects.NIGHT_VISION, d.night && d.usable(CyborgPart.NIGHT_VISION_EYE), 420, 260);
    }

    /** Quick Iris: a skill cast without the remote control strains his eyes. */
    public static void strain(PlayerEntity player) {
        if (player instanceof ServerPlayerEntity p && p.getHealth() > 1.5f) {   // (it doesn't kill)
            p.damage(p.getDamageSources().create(STRAIN), 1);
        }
    }

    // ---- The chameleon skin

    /** Something gives him away for a while. */
    private static void reveal(CyborgData d) {
        d.revealed = 50;
        d.still = 0;
    }

    private static void camouflage(ServerPlayerEntity p, CyborgData d) {
        d.revealed = Math.max(0, d.revealed - 1);
        boolean hide = false;
        if (d.usable(CyborgPart.CHAMELEON_SKIN)) {
            boolean moved = p.squaredDistanceTo(d.lastX, d.lastY, d.lastZ) > 1e-5;
            d.still = p.isSneaking() && !moved && !p.isUsingItem() && !p.hasVehicle() && d.revealed == 0 ? d.still + 1 : 0;
            hide = d.still >= 20;
        }
        d.lastX = p.getX();
        d.lastY = p.getY();
        d.lastZ = p.getZ();
        if (hide != d.hidden) {
            d.hidden = hide;
            d.sync();
            sparks(p, 10);
            sound(p, SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, 0.5f, hide ? 1.7f : 1.2f);
            if (hide) {
                forget(p);
            }
        }
        if (hide || p.age % 10 == 0) {
            effect(p, StatusEffects.INVISIBILITY, hide, 30, 15);
        }
        if (hide && p.getRandom().nextInt(90) == 0) {   // sparks betray him now and then
            sparks(p, 3);
        }
    }

    private static void sparks(ServerPlayerEntity p, int n) {
        if (p.getWorld() instanceof ServerWorld w) {
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getBodyY(0.5), p.getZ(), n, 0.25, 0.4, 0.25, 0.15);
        }
    }

    /** The mobs that were after him lose sight of him (neither the bosses, nor those next to him). */
    private static void forget(ServerPlayerEntity p) {
        for (MobEntity m : p.getWorld().getEntitiesByClass(MobEntity.class, p.getBoundingBox().expand(32),
                m -> m.getTarget() == p && m.squaredDistanceTo(p) > 4 * 4)) {
            if (!m.getType().isIn(ConventionalEntityTypeTags.BOSSES)) {
                m.setTarget(null);
            }
        }
    }

    // ---- The cryogenic heart

    /** He is about to die: his heart freezes him instead (LivingEntityMixin, after the totems). */
    public static boolean saveFromDeath(LivingEntity entity, DamageSource s) {
        if (!(entity instanceof ServerPlayerEntity p) || s.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        CyborgData d = CyborgData.get(p);
        if (!d.usable(CyborgPart.CRYOGENIC_HEART) || d.heart > 0) {
            return false;
        }
        p.setHealth(1);
        p.clearStatusEffects();
        p.extinguish();
        p.setVelocity(Vec3d.ZERO);
        p.velocityModified = true;
        d.frozen = FREEZE;
        d.heart = HEART;
        d.thawing = true;
        d.lanceIn = d.charging = d.water = d.slashIn = 0;
        d.refresh = true;
        interfere(p, d);
        d.sync();
        d.act(CyborgData.Act.FREEZE, 0);
        sound(p, SoundEvents.ENTITY_PLAYER_HURT_FREEZE, 1.2f, 0.7f);
        sound(p, SoundEvents.BLOCK_GLASS_PLACE, 1.4f, 0.6f);
        forget(p);
        return true;
    }

    private static void freezing(ServerPlayerEntity p, CyborgData d) {
        if (d.frozen > 0) {
            p.setFrozenTicks(p.getMinFreezeDamageTicks() + 10);   // the frost on his screen
            p.fallDistance = 0;
        } else if (d.thawing) {
            d.thawing = false;
            p.setFrozenTicks(0);
            attributes(p, d);
            if (!p.isAlive()) {
                return;
            }
            p.setHealth(Math.max(p.getHealth(), p.getMaxHealth() * 0.5f));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 1));
            d.act(CyborgData.Act.THAW, 0);
            sound(p, SoundEvents.BLOCK_GLASS_BREAK, 1.6f, 0.7f);
            for (LivingEntity e : p.getWorld().getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(3), x -> canHurt(p, x))) {
                if (!VecReflection.reflects(e)) {   // the ice bursts
                    e.takeKnockback(0.9, p.getX() - e.getX(), p.getZ() - e.getZ());
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 80, 1), p);
                }
            }
        }
    }

    // ---- A short circuit

    public static void shortCircuit(ServerPlayerEntity p, CyborgData d) {
        boolean again = d.shorted > 0;
        d.shorted = SHORT;
        d.wasShorted = true;
        d.lanceIn = d.charging = d.water = d.slashIn = 0;
        d.refresh = true;
        d.sync();
        if (!again) {
            d.act(CyborgData.Act.SHORT, 0);
            sound(p, Resources.sound("em.arc_strong"), 0.6f, 1.3f);
            tell(p, "short", Formatting.RED);
        }
    }

    // ---- Events

    /** Registered on the event bus by CyborgContent. */
    public static final class Events {

        @SubscribeEvent
        public void onAttack(LivingAttackEvent evt) {
            if (evt.getEntityLiving() instanceof ServerPlayerEntity p && !evt.getSource().isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                CyborgData d = CyborgData.find(p);
                if (d != null && d.frozen > 0) {
                    evt.setCanceled(true);
                }
            }
        }

        @SubscribeEvent
        public void onHurt(LivingHurtEvent evt) {
            DamageSource s = evt.getSource();
            if (evt.getAmount() <= 0) {
                return;
            }
            if (evt.getEntityLiving() instanceof ServerPlayerEntity p) {
                CyborgData d = CyborgData.find(p);
                if (d != null && d.any()) {
                    reveal(d);
                    if (ShortCircuit.isElectric(s)) {
                        shortCircuit(p, d);
                    }
                }
            }
            if (s.isOf(DamageTypes.PLAYER_ATTACK) && s.getSource() instanceof ServerPlayerEntity p) {
                CyborgData d = CyborgData.find(p);
                if (d != null && d.any()) {
                    reveal(d);
                    int arm = CyborgPart.CYBORG_ARM.ordinal();
                    if (d.usable(CyborgPart.CYBORG_ARM) && d.cooldown[arm] == 0 && d.held == 0) {
                        d.lanceIn = AIM;
                        d.lanceTarget = evt.getEntityLiving().getId();
                        d.cool(CyborgPart.CYBORG_ARM, LANCE_REST);
                        d.act(CyborgData.Act.LANCE, d.lanceTarget);
                    }
                }
            }
        }

        @SubscribeEvent
        public void cpRecovery(CalcEvent.CPRecoverSpeed evt) {
            if (CyborgData.works(evt.player, CyborgPart.BRAIN_COOLER)) {
                evt.value *= 1.5f;
            }
        }

        @SubscribeEvent
        public void overloadRecovery(CalcEvent.OverloadRecoverSpeed evt) {
            if (CyborgData.works(evt.player, CyborgPart.BRAIN_COOLER)) {
                evt.value *= 2;
            }
        }

    }

}
