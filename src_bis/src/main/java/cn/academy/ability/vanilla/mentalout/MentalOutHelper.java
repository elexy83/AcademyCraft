package cn.academy.ability.vanilla.mentalout;

import cn.academy.ACItems;
import cn.academy.cyborg.CyborgData;
import cn.academy.cyborg.CyborgPart;
import cn.academy.ability.AbilityPipelineAccess;
import cn.academy.ability.vanilla.mentalout.ai.IMindControlled;
import cn.academy.ability.vanilla.mentalout.ai.MindControl;
import cn.academy.ability.vanilla.mentalout.ai.MindState;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.entity.mob.Angerable;
import net.minecraft.entity.mob.ElderGuardianEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Shared helpers of the Mental Out skills (not part of the original mod).
 */
public final class MentalOutHelper {

    private MentalOutHelper() {}

    /** Misaki's gold, the color of the category's particles (ARGB). */
    public static final int GOLD = 0xFFFFC83C;
    public static final int PINK = 0xFFFF8CC8;

    public static final String LANG = "ac.ability.mentalout.";

    /** The duration of the effects at 100 %: 10 minutes (ticks). */
    public static final int MAX_DURATION = 12000;

    /** A duration for the messages: "45 s", "2 min 30 s", "10 min". */
    public static String formatDuration(int ticks) {
        int seconds = Math.round(ticks / 20f);
        if (seconds < 60) {
            return seconds + " s";
        }
        int min = seconds / 60, sec = seconds % 60;
        return sec == 0 ? min + " min" : min + " min " + sec + " s";
    }

    // ---- Remote control

    /**
     * Mental Out skills can only be cast with the remote control in the main hand or the off hand, or with a Quick Iris
     * (a cyborg part, CYBORG.md: the hologram of a remote in front of the eye), which strains the eyes.
     */
    public static boolean holdsRemote(PlayerEntity player) {
        return remoteInHand(player) || CyborgData.works(player, CyborgPart.QUICK_IRIS);
    }

    /** The remote control itself is in a hand. */
    public static boolean remoteInHand(PlayerEntity player) {
        return player.getMainHandStack().isOf(ACItems.remote_control) || player.getOffHandStack().isOf(ACItems.remote_control);
    }

    // ---- Messages (action bar; PlayerEntity#sendMessage(Text, true) works on both sides)

    public static void actionBar(PlayerEntity player, Text text) {
        player.sendMessage(text, true);
    }

    public static void fail(PlayerEntity player, String key, Object... args) {
        actionBar(player, Text.translatable(LANG + key, args).formatted(Formatting.RED));
    }

    public static void info(PlayerEntity player, String key, Object... args) {
        actionBar(player, Text.translatable(LANG + key, args).formatted(Formatting.GOLD));
    }

    // ---- Entity classification

    /** The entities without a mind to affect: the robots (security and cleaning robots, Great Danes, the Mantis). */
    public static final net.minecraft.registry.tag.TagKey<net.minecraft.entity.EntityType<?>> IMMUNE =
            net.minecraft.registry.tag.TagKey.of(net.minecraft.registry.RegistryKeys.ENTITY_TYPE,
                    cn.academy.AcademyCraft.id("mental_out_immune"));

    /**
     * Bosses and robots resist every Mental Out skill (they can't be controlled, scrambled, rallied or frozen): the
     * Ender Dragon, the Wither, the Warden, the Elder Guardian, the bosses of other mods (conventional tag c:bosses),
     * and the robots, which have no mind to affect (tag academy:mental_out_immune). The HsPS-15 powered suits are
     * piloted: they are not immune.
     */
    public static boolean isImmune(Entity e) {
        return e instanceof EnderDragonEntity || e instanceof WitherEntity || e instanceof WardenEntity ||
                e instanceof ElderGuardianEntity || e.getType().isIn(ConventionalEntityTypeTags.BOSSES) ||
                e.getType().isIn(IMMUNE);
    }

    /** Whether the mob is able to attack something (melee damage, ranged attacks, or a monster/neutral mob). */
    public static boolean canAttack(MobEntity mob) {
        return mob instanceof Monster || mob instanceof RangedAttackMob || mob instanceof Angerable ||
                mob.getAttributes().hasAttribute(EntityAttributes.GENERIC_ATTACK_DAMAGE);
    }

    public static boolean hasMeleeDamage(MobEntity mob) {
        return mob.getAttributes().hasAttribute(EntityAttributes.GENERIC_ATTACK_DAMAGE);
    }

    /** Hostile = a monster, or any mob that is currently targeting the given player. */
    public static boolean isHostileTo(MobEntity mob, @Nullable PlayerEntity player) {
        return mob instanceof Monster || (player != null && mob.getTarget() == player);
    }

    /** Aggressive = a monster, a mob with a target, or an angry neutral mob. */
    public static boolean isAggressive(MobEntity mob) {
        return mob instanceof Monster || mob.getTarget() != null || (mob instanceof Angerable a && a.hasAngerTime());
    }

    /** Players are only affected when the "attackPlayer" option allows it; creative/spectator players never. */
    public static boolean canAffectPlayer(PlayerEntity target) {
        return AbilityPipelineAccess.canAttackPlayer() && !target.isSpectator() && !target.isCreative();
    }

    @Nullable
    public static MindState state(Entity e) {
        return e instanceof IMindControlled mc ? mc.ac$getMindState() : null;
    }

    /** The player controlling the entity (Mind Leash / Queen's Guard), or null. */
    @Nullable
    /**
     * Whether Mental Out turned them against each other: one is made to attack the other (Mind Scramble, Common
     * Enemy), or one has a scrambled mind. Their usual side (a squad of suits, a pack of Great Danes, Baba's robots)
     * doesn't hold then: they hurt each other.
     */
    public static boolean turnedAgainst(Entity a, Entity b) {
        return a != null && b != null && (MindControl.forcedTarget(a) == b || MindControl.forcedTarget(b) == a ||
                MindControl.isScrambled(a) || MindControl.isScrambled(b));
    }

    public static UUID controller(Entity e) {
        MindState s = state(e);
        return s != null && s.getMode() != MindState.MODE_NONE ? s.getOwner() : null;
    }

    /** Whether the entity is controlled (Mind Leash / Queen's Guard) by the given player. */
    public static boolean isControlledBy(Entity e, UUID owner) {
        MindState s = state(e);
        return s != null && s.getMode() != MindState.MODE_NONE && owner.equals(s.getOwner());
    }

    /** Allies of a player: the entities he controls and his tamed pets. */
    public static boolean isAllyOf(Entity e, PlayerEntity player) {
        if (isControlledBy(e, player.getUuid())) {
            return true;
        }
        return e instanceof TameableEntity t && t.isTamed() && player.getUuid().equals(t.getOwnerUuid());
    }

    // ---- The Electromaster's electromagnetic barrier (like Misaka Mikoto against Shokuhou Misaki)

    public enum Barrier { NONE, BLOCKED, BLOCKED_HURT }

    /**
     * Whether an Electromaster's electromagnetic barrier stops a Mental Out skill aimed at her: a caster of a lower
     * level is blocked, one of the same level is blocked but the attack still hurts her a little, a higher one gets
     * through.
     */
    public static Barrier electromasterBarrier(PlayerEntity caster, LivingEntity target) {
        if (!(target instanceof PlayerEntity p)) {
            return Barrier.NONE;
        }
        cn.academy.datapart.AbilityData t = cn.academy.datapart.AbilityData.get(p);
        if (!t.hasCategory() || t.getCategory() != cn.academy.ability.vanilla.VanillaCategories.electromaster) {
            return Barrier.NONE;
        }
        int mo = cn.academy.datapart.AbilityData.get(caster).getLevel(), em = t.getLevel();
        return mo > em ? Barrier.NONE : mo == em ? Barrier.BLOCKED_HURT : Barrier.BLOCKED;
    }

    /**
     * Applies the barrier of an Electromaster target: the caster is told, the target too (sparks around her); at the
     * same level she takes a little damage. Returns whether the skill was stopped.
     */
    public static boolean blockedByBarrier(PlayerEntity caster, LivingEntity target) {
        Barrier b = electromasterBarrier(caster, target);
        if (b == Barrier.NONE) {
            return false;
        }
        PlayerEntity p = (PlayerEntity) target;
        if (b == Barrier.BLOCKED_HURT) {
            p.damage(caster.getDamageSources().indirectMagic(caster, caster), 3);
            fail(caster, "electro_barrier.hurt", p.getDisplayName());
        } else {
            fail(caster, "electro_barrier.blocked", p.getDisplayName());
        }
        p.sendMessage(Text.translatable(LANG + "electro_barrier.target", caster.getDisplayName()).formatted(Formatting.AQUA),
                true);
        if (p.getWorld() instanceof net.minecraft.server.world.ServerWorld w) {
            w.spawnParticles(net.minecraft.particle.ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1.1, p.getZ(), 24, 0.45,
                    0.6, 0.45, 0.1);
        }
        play(p, net.minecraft.sound.SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.8f, 1.8f);
        return true;
    }

    // ---- Exterior, the brain vat

    /** The vat linked to the player, if it still exists and is his (its chunk is loaded if needed). */
    @Nullable
    public static cn.academy.ability.vanilla.mentalout.vat.TileExteriorVat linkedVat(
            net.minecraft.server.network.ServerPlayerEntity player) {
        MentalOutData data = MentalOutData.get(player);
        if (data.vatWorld() == null || data.vatPos() == null || player.getServer() == null) {
            return null;
        }
        net.minecraft.server.world.ServerWorld world = player.getServer().getWorld(net.minecraft.registry.RegistryKey.of(
                net.minecraft.registry.RegistryKeys.WORLD, data.vatWorld()));
        if (world == null) {
            return null;
        }
        world.getChunk(data.vatPos());
        if (world.getBlockEntity(data.vatPos()) instanceof cn.academy.ability.vanilla.mentalout.vat.TileExteriorVat vat &&
                vat.isOrigin() && player.getUuid().equals(vat.owner)) {
            return vat;
        }
        return null;
    }

    // ---- Targeting

    /** The living entity under the crosshair (blocked by walls), or null. */
    @Nullable
    public static LivingEntity aimedLiving(PlayerEntity player, double range) {
        RayTraceResult trace = Raytrace.traceLiving(player, range,
                e -> e instanceof LivingEntity le && le.isAlive() && !e.isSpectator());
        if (trace != null && trace.typeOfHit == RayTraceResult.Type.ENTITY && trace.entityHit instanceof LivingEntity le) {
            return le;
        }
        return null;
    }

    // ---- Sounds (the visual effects are in MOEffects)

    /** The remote's "beep" when a skill is cast. */
    public static void beep(PlayerEntity player, float pitch) {
        play(player, MOSounds.REMOTE, 0.8f, pitch);
    }

    public static void play(Entity at, SoundEvent sound, float volume, float pitch) {
        at.getWorld().playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
    }

}
