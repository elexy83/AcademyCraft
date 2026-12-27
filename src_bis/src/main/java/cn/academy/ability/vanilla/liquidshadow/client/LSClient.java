package cn.academy.ability.vanilla.liquidshadow.client;

import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.liquidshadow.LSHelper;
import cn.academy.ability.vanilla.liquidshadow.LiquidShadowData;
import cn.academy.ability.vanilla.liquidshadow.entity.EntityLSAttach;
import cn.academy.ability.vanilla.liquidshadow.item.LiquidItems;
import cn.academy.datapart.AbilityData;
import cn.academy.entity.ACEntities;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Client initialization of Liquid Shadow (client only): renderers, what the liquid of the players around shapes, and
 * the HUD (the capsules in the inventory and those stored in the sky, under the crosshair).
 */
public final class LSClient {

    private LSClient() {}

    private static final Map<PlayerEntity, EntityLSAttach> attaches = new WeakHashMap<>();
    private static final ItemStack CAPSULE_ICON = new ItemStack(LiquidItems.LIQUID_CAPSULE);

    public static void init() {
        EntityRendererRegistry.register(ACEntities.LIQUID_JAVELIN, ThrownRender::new);
        EntityRendererRegistry.register(ACEntities.LIQUID_DISC, ThrownRender::new);
        EntityRendererRegistry.register(ACEntities.LIQUID_CLONE, CloneRender::new);
        EntityRendererRegistry.register(ACEntities.LS_ATTACH, AttachRender::new);
        EntityRendererRegistry.register(ACEntities.LS_FX, LSFxRender::new);
        // the items and the armor in 3D liquid chrome
        BuiltinItemRendererRegistry.INSTANCE.register(LiquidItems.LIQUID_SWORD, new LiquidItemRender(LiquidItemRender.SWORD));
        BuiltinItemRendererRegistry.INSTANCE.register(LiquidItems.LIQUID_PICKAXE, new LiquidItemRender(LiquidItemRender.PICKAXE));
        BuiltinItemRendererRegistry.INSTANCE.register(LiquidItems.LIQUID_CAPSULE, new LiquidItemRender(LiquidItemRender.CAPSULE));
        ArmorRenderer.register(new LiquidArmorRender(), LiquidItems.ARMOR);
        ClientTickEvents.END_CLIENT_TICK.register(LSClient::tick);
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> hud(ctx));
    }

    @Nullable
    public static EntityLSAttach attachOf(PlayerEntity player) {
        EntityLSAttach e = attaches.get(player);
        if (e == null || e.isRemoved()) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world == null) {
                return null;
            }
            e = new EntityLSAttach(mc.world, player);
            mc.world.spawnEntity(e);
            attaches.put(player, e);
        }
        return e;
    }

    private static void tick(MinecraftClient mc) {
        if (mc.world == null) {
            attaches.clear();
            return;
        }
        double time = GameTimer.getTime();
        for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            LiquidShadowData data = LiquidShadowData.get(player);
            if (data.hammer || data.javelin) {
                attachOf(player);
            }
            // the hammer is swung where he looks: his body turns with his head meanwhile
            if (hammer(player, time) != null) {
                player.prevBodyYaw = player.prevHeadYaw;
                player.bodyYaw = player.headYaw;
            }
        }
    }

    private static final HammerAnim.State POSE_STATE = new HammerAnim.State();

    /** The look of the player's hammer now, null if he has none (the state is shared: read it at once). */
    @Nullable
    private static HammerAnim.State hammer(PlayerEntity player, double time) {
        EntityLSAttach e = attaches.get(player);
        if (e == null || e.isRemoved()) {
            return null;
        }
        HammerAnim.state(e, time, POSE_STATE);
        return POSE_STATE.visible ? POSE_STATE : null;
    }

    /**
     * The pose of a player holding the hammer (third person, see BipedEntityModelMixin): both hands on the haft, the
     * right toward the head; after the blow the hips fold and the legs part while the body is thrown up round the hands
     * (hammerLift), the head staying upright.
     */
    public static void hammerPose(PlayerEntity player, net.minecraft.client.render.entity.model.BipedEntityModel<?> model) {
        HammerAnim.State s = hammer(player, GameTimer.getTime());
        if (s == null) {
            return;
        }
        double[] g = HammerAnim.grip(s.pitch), hd = HammerAnim.haft(s.theta);
        reach(model.rightArm, g, hd, 0.11);
        reach(model.leftArm, g, hd, -0.11);
        float bend = (float) Math.toRadians(s.bend), spread = (float) Math.toRadians(s.spread);
        model.rightLeg.pitch += bend;
        model.leftLeg.pitch += bend;
        model.rightLeg.roll += spread;
        model.leftLeg.roll -= spread;
        model.head.pitch -= (float) Math.toRadians(s.lean);
        model.hat.copyTransform(model.head);
    }

    /**
     * Points an arm at its hand's place on the haft: along the haft from the grip g ({forward, up} from the feet,
     * blocks), hd the haft ({left, forward, up}). The model's space: x left, y down, z back, its origin 1.501 above the
     * feet, drawn 0.9375 times smaller; a hanging arm points along +y, its pitch then its yaw turn it.
     */
    private static void reach(net.minecraft.client.model.ModelPart arm, double[] g, double[] hd, double along) {
        double k = HammerAnim.K;
        double left = hd[0] * along, fwd = g[0] + hd[1] * along, up = g[1] + hd[2] * along;
        double tx = left / k, ty = 1.501 - up / k, tz = -fwd / k;
        double dx = tx - arm.pivotX / 16, dy = ty - arm.pivotY / 16, dz = tz - arm.pivotZ / 16;
        double ln = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (ln < 1e-6) {
            return;
        }
        dx /= ln;
        dy /= ln;
        dz /= ln;
        double a = -Math.acos(Math.max(-1, Math.min(1, dy))), sa = Math.sin(a);
        arm.pitch = (float) a;
        arm.yaw = Math.abs(sa) < 1e-6 ? 0 : (float) Math.atan2(dx / sa, dz / sa);
        arm.roll = 0;
    }

    /**
     * After the blow, the whole body thrown up round the hands on the haft (third person, see PlayerEntityRendererMixin):
     * the matrices of PlayerEntityRenderer#setupTransforms, x right, y up, z back, from the feet.
     */
    public static void hammerLift(PlayerEntity player, MatrixStack ms) {
        HammerAnim.State s = hammer(player, GameTimer.getTime());
        if (s == null || s.lean == 0 || player.isFallFlying() || player.isSwimming() || player.hasVehicle()) {
            return;
        }
        double[] g = HammerAnim.grip(HammerAnim.PITCH_HIT);
        ms.translate(0, g[1], -g[0]);
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) -s.lean));
        ms.translate(0, -g[1], g[0]);
    }

    private static double shakeAt = -1, shakeK = 1;

    /** The blow of his own hammer shakes the view of the player (k: 1; a clone's hammer nearby: 0.8). */
    public static void shake(double k) {
        shakeAt = GameTimer.getTime();
        shakeK = k;
    }

    /** The view shaking (see GameRendererMixin), into the matrices of the camera. */
    public static void applyShake(MatrixStack ms) {
        if (shakeAt < 0) {
            return;
        }
        double t = GameTimer.getTime() - shakeAt;
        if (t > 0.3 || t < 0) {
            return;
        }
        double e = shakeK * Math.exp(-t / 0.07);
        ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) (1.2 * e * Math.sin(t * 110))));
        ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) (0.8 * e * Math.cos(t * 90))));
    }

    private static void hud(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden ||
                AbilityData.get(mc.player).getCategoryNullable() != VanillaCategories.liquidShadow) {
            return;
        }
        int capsules = LSHelper.capsules(mc.player), sky = LiquidShadowData.get(mc.player).sky;
        String skyText = sky > 0 ? "↑" + sky : null;
        int width = 16 + (skyText != null ? 3 + mc.textRenderer.getWidth(skyText) : 0);
        int x = besideHotbar(ctx, mc, width), y = ctx.getScaledWindowHeight() - 19;
        // the capsules like a stack in a slot (red 0 when out), then the capsules stored in the sky
        ctx.drawItem(CAPSULE_ICON, x, y);
        ctx.drawItemInSlot(mc.textRenderer, CAPSULE_ICON, x, y, capsules > 0 ? String.valueOf(capsules) : "§c0");
        if (skyText != null) {
            ctx.drawTextWithShadow(mc.textRenderer, skyText, x + 19, y + 5, 0x9FD8FF);
        }
    }

    /**
     * The pose of a player aiming Liquid Javelin (third person, see BipedEntityModelMixin): the throwing arm (main hand)
     * raised, a little behind the head, the javelin in its hand (AttachRender), the other arm pointing at the target;
     * both follow the head.
     */
    public static void javelinPose(PlayerEntity player, net.minecraft.client.render.entity.model.BipedEntityModel<?> model) {
        if (!LiquidShadowData.get(player).javelin) {
            return;
        }
        boolean leftHanded = player.getMainArm() == net.minecraft.util.Arm.LEFT;
        net.minecraft.client.model.ModelPart throwing = leftHanded ? model.leftArm : model.rightArm;
        net.minecraft.client.model.ModelPart other = leftHanded ? model.rightArm : model.leftArm;
        throwing.pitch = ARM_BACK;
        throwing.yaw = model.head.yaw;
        throwing.roll = 0;
        other.pitch = -1.45f + model.head.pitch * 0.6f;
        other.yaw = model.head.yaw + (leftHanded ? -0.15f : 0.15f);
        other.roll = 0;
    }

    /**
     * The pitch of the throwing arm: raised, 35 degrees behind the vertical, the hand at the height of the head just
     * behind the shoulder (AttachRender puts the javelin there).
     */
    public static final float ARM_BACK = (float) Math.toRadians(145);

    /**
     * The x of a HUD element of the given width beside the hotbar, on the side of the attack indicator (opposite to the
     * off hand slot), past it.
     */
    public static int besideHotbar(DrawContext ctx, MinecraftClient mc, int width) {
        int center = ctx.getScaledWindowWidth() / 2;
        boolean leftHanded = mc.options.getMainArm().getValue() == net.minecraft.util.Arm.LEFT;
        return leftHanded ? center - 91 - 28 - width : center + 91 + 28;
    }

}
