package cn.academy.ability.vanilla.darkmatter.client;

import cn.academy.ability.vanilla.darkmatter.DMEffects;
import cn.academy.ability.vanilla.darkmatter.DarkMatterData;
import cn.academy.ability.vanilla.darkmatter.entity.EntityWings;
import cn.academy.ability.vanilla.darkmatter.machine.DarkMatterContent;
import cn.academy.ability.vanilla.darkmatter.machine.client.RenderMatterFabricator;
import cn.academy.entity.ACEntities;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Client initialization of Dark Matter (client only): renderers, the wings of the players around, their bodies turning
 * with their heads while they cast, and the double jump of the local player (the movement is the client's; the server
 * is told to forget the fall).
 */
public final class DMClient {

    private DMClient() {}

    private static final Map<PlayerEntity, EntityWings> wings = new WeakHashMap<>();
    /** Whether each player around had his wings out at the last tick: their appearance plays the deployment. */
    private static final Map<PlayerEntity, Boolean> hadWings = new WeakHashMap<>();

    /** How far the body turns towards the head in a tick while he casts (degrees): a body turned away catches up in two. */
    private static final float TURN = 30;

    private static boolean jumpWasDown, doubleJumped;
    /** Ticks spent in the air: the press that makes the first jump must not count as the double jump. */
    private static int airTicks;

    public static void init() {
        // the third version of the wings and effects (POWER_DESIGN.md § 10); WingsRenderV2::new and DMFxRenderV2::new
        // for the second, WingsRenderV1::new for the first wings
        EntityRendererRegistry.register(ACEntities.WINGS, WingsRender::new);
        EntityRendererRegistry.register(ACEntities.DM_FX, DMFxRender::new);
        EntityRendererRegistry.register(ACEntities.MATTER_SPHERE, MatterSphereRender::new);
        EntityRendererRegistry.register(ACEntities.ANTIMATTER_BALL, AntimatterBallRender::new);
        // BeetleRenderV2::new or BeetleRenderV1::new for the models of the beetle drawn by code
        EntityRendererRegistry.register(ACEntities.WHITE_BEETLE, BeetleRender::new);
        // (RenderMatterFabricatorV1: the machine drawn by code)
        BlockEntityRendererFactories.register(DarkMatterContent.MATTER_FABRICATOR_TILE, RenderMatterFabricator::new);
        ClientTickEvents.END_CLIENT_TICK.register(DMClient::tick);
    }

    /** The entity drawing the wings of the player, if they are out. */
    @Nullable
    public static EntityWings wingsOf(PlayerEntity player) {
        EntityWings e = wings.get(player);
        return e == null || e.isRemoved() ? null : e;
    }

    private static void tick(MinecraftClient mc) {
        if (mc.world == null) {
            wings.clear();
            hadWings.clear();
            return;
        }
        for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            boolean out = DarkMatterData.get(player).wings;
            // seen without wings, now with: they were just deployed (whatever the order of the sync and the effect)
            boolean deployed = out && Boolean.FALSE.equals(hadWings.put(player, out));
            if (!out) {
                continue;
            }
            EntityWings e = wings.get(player);
            if (e == null || e.isRemoved() || e.getWorld() != mc.world) {
                e = new EntityWings(mc.world, player);
                mc.world.spawnEntity(e);
                wings.put(player, e);
                if (deployed) {
                    e.startAction(DMEffects.ACTION_DEPLOY);
                }
            }
            turnBody(player, e);
        }
        doubleJump(mc);
    }

    /**
     * Whether the player casts what goes where he looks: the sphere held, the prism on (and while its pose fades), a
     * blow of the wings under way (their animations: Wing Strike 0.45 s, Glittering Gale 0.7 s, Wing Lance 0.6 s).
     */
    public static boolean casting(PlayerEntity player, EntityWings e) {
        DarkMatterData data = DarkMatterData.get(player);
        if (data.sphere || data.prism || e.state.prismWeight() > 0.05) {
            return true;
        }
        double at = Matter.clock.getAsDouble() - e.actionStart;
        return switch (e.action) {
            case DMEffects.ACTION_STRIKE -> at < 0.45;
            case DMEffects.ACTION_GALE -> at < 0.7;
            case DMEffects.ACTION_LANCE -> at < 0.6;
            default -> false;
        };
    }

    /**
     * While he casts, the body of the player turns with his head (as Liquid Shadow's hammer), TURN degrees a tick at
     * most: the wings face where the sphere, the cone and the blows go, and Minecraft's body (which follows a head
     * turned past 50 degrees only) comes along. Run after the player's tick, from where the body was at the last one.
     */
    public static void turnBody(PlayerEntity player, EntityWings e) {
        if (!casting(player, e)) {
            return;
        }
        float d = MathHelper.wrapDegrees(player.headYaw - player.prevBodyYaw);
        player.bodyYaw = player.prevBodyYaw + MathHelper.clamp(d, -TURN, TURN);
    }

    /**
     * Jump pressed again in the air, wings out (without Skyward Wings): one more jump before landing. This runs after
     * the player's tick, when the press of the first jump has already lifted him: the key must be pressed again after
     * a few ticks in the air.
     */
    private static void doubleJump(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        if (player == null) {
            return;
        }
        boolean down = mc.options.jumpKey.isPressed();
        if (player.isOnGround() || player.isClimbing() || player.isTouchingWater()) {
            doubleJumped = false;
            airTicks = 0;
        } else {
            ++airTicks;
        }
        DarkMatterData data = DarkMatterData.get(player);
        if (down && !jumpWasDown && airTicks > 3 && data.wings && !data.canFly && !doubleJumped && !player.isOnGround() &&
                !player.isTouchingWater() && !player.getAbilities().flying && !player.hasVehicle() &&
                !player.isFallFlying() && mc.currentScreen == null) {
            doubleJumped = true;
            Vec3d v = player.getVelocity();
            player.setVelocity(v.x, data.jump, v.z);
            player.fallDistance = 0;
            data.doubleJump();
        }
        jumpWasDown = down;
    }

}
