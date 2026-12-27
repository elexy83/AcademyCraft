package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.academy.ability.vanilla.mentalout.MOSounds;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.MathHelper;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Berserk Mode (Mental Out, level 4): after the incantation, the limiter of the caster's own brain breaks: Strength,
 * Haste, Speed and Jump Boost (I at 0 %, II at 50 %, III at 100 %).
 */
public class BerserkMode extends Skill {

    public static final BerserkMode INSTANCE = new BerserkMode();

    private static final List<RegistryEntry<StatusEffect>> EFFECTS = List.of(
            StatusEffects.STRENGTH, StatusEffects.HASTE, StatusEffects.SPEED, StatusEffects.JUMP_BOOST);

    /**
     * The players in Berserk Mode: Shokuhou's star in their eyes as long as it lasts (8A), { until, when it is told
     * again to the players around } (world times).
     */
    private static final Map<PlayerEntity, long[]> active = new WeakHashMap<>();
    private static final int RESEND = 100;

    private BerserkMode() {
        super("berserk_mode", 4);
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> active.clear());
    }

    private static void start(PlayerEntity player, int duration) {
        long now = player.getWorld().getTime();
        active.put(player, new long[] { now + duration, now + RESEND });
        MOEffects.berserk(player, duration, true);
    }

    /** The star stays while the effects do: told again every 5 s, put out when they are gone (milk, death). */
    private static void tick() {
        if (active.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<PlayerEntity, long[]>> it = active.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<PlayerEntity, long[]> e = it.next();
            PlayerEntity p = e.getKey();
            long[] f = e.getValue();
            long now = p.getWorld().getTime(), left = f[0] - now;
            if (p.isRemoved() || !p.isAlive() || left <= 0 || EFFECTS.stream().noneMatch(p::hasStatusEffect)) {
                it.remove();
                if (!p.isRemoved() && left > 0) {
                    MOEffects.berserk(p, 0, false);
                }
            } else if (now >= f[1]) {
                f[1] = now + RESEND;
                MOEffects.berserk(p, (int) left, false);
            }
        }
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends IncantationContext<BerserkMode> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected float cpCost() {
            return lerp(500, 350);
        }

        @Override
        protected boolean perform() {
            if (!consume(lerp(100, 60), cpCost())) {
                return false;
            }
            int amplifier = MathHelper.clamp((int) (exp() * 2 + 1e-4f), 0, 2);
            int duration = (int) lerp(300, MentalOutHelper.MAX_DURATION);
            for (RegistryEntry<StatusEffect> effect : EFFECTS) {
                // no particles: the star in her eyes is the sign (8A)
                player.addStatusEffect(new StatusEffectInstance(effect, duration, amplifier, false, false, true));
            }
            ctx.setCooldown((int) lerp(900, 700));
            ctx.addSkillExp(0.012f);

            MentalOutHelper.beep(player, 0.5f);
            MentalOutHelper.play(player, MOSounds.BERSERK, 1.0f, 1.0f);
            start(player, duration);
            MentalOutHelper.info(player, "berserk_mode.done", new String[] { "I", "II", "III" }[amplifier],
                    MentalOutHelper.formatDuration(duration));
            return true;
        }
    }

}
