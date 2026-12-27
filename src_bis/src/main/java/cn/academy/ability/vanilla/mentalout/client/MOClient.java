package cn.academy.ability.vanilla.mentalout.client;

import cn.lambdalib2.util.GameTimer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/**
 * Client side of Mental Out's signs (client only, line A of POWER_DESIGN.md § 11, ported § 11.7): what MOEffects
 * receives, and the hooks of the star (MindStarFeature on every living entity), the held pose (FrozenPose), the
 * negative of Exterior (ExteriorNegative) and the incantation's star (MOIncantationHUD, drawn by InGameHudMixin).
 */
public final class MOClient {

    private MOClient() {}

    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static void init() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, ctx) ->
                helper.register(new MindStarFeature(renderer)));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            FrozenPose.tick();
            if (mc.world != null && mc.world.getTime() % 20 == 0) {
                MindStars.clean();
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
            MindStars.clear();
            FrozenPose.clear();
            ExteriorNegative.clear();
        });
        ExteriorNegative.register();
    }

    /** MOEffects.STAR_*: the star in the eyes of the entity. */
    public static void star(Entity e, int what, int tone) {
        if (e != null) {
            MindStars.apply(e, what, tone);
        }
    }

    /** The entity is frozen for the given ticks (0: it moves again). */
    public static void freeze(Entity e, int ticks) {
        if (e != null) {
            FrozenPose.freeze(e, ticks);
        }
    }

    /** Exterior's wave front leaves the center. */
    public static void exterior(Vec3d center, float radius) {
        ExteriorNegative.start(center, radius);
    }

    /** Berserk Mode: Shokuhou's star in the player's eyes for the given ticks (0: put out). */
    public static void berserk(Entity player, int ticks, boolean fresh) {
        if (player != null) {
            MindStars.stay(player, GameTimer.getTime(), ticks / 20.0, fresh);
        }
    }

}
