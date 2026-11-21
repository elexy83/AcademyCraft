package cn.lambdalib2.render.mc;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/**
 * The 1.12 RenderManager fields used by legacy renderers (client only).
 * <p>
 * In 1.12 the coordinates given to entity and tile entity renderers were relative to the interpolated position of the
 * view entity (its feet, {@code renderPosX/Y/Z}); the eye height and the third person distance were in the GL
 * modelview. 1.21 renders relative to the camera itself. {@link LegacyEntityRender} and {@link LegacyTileRender} move
 * their matrices back to the 1.12 origin, so code like "x = z = 0 for the local player" keeps its meaning.
 */
public final class RenderManagerCompat {

    public static final RenderManagerCompat instance = new RenderManagerCompat();

    /** View angles: interpolated pitch / yaw of the view entity (yaw + 180 in front third person view). */
    public float playerViewX, playerViewY;

    /** Interpolated position of the view entity: origin of the coordinates given to the legacy renderers. */
    public double renderPosX, renderPosY, renderPosZ;

    /** Same as renderPos (1.12 kept both). */
    public double viewerPosX, viewerPosY, viewerPosZ;

    private RenderManagerCompat() {
    }

    /** RenderManager#cacheActiveRenderInfo + setRenderPosition of 1.12, for the current frame. */
    public void update(Camera camera, float partialTicks) {
        Entity view = camera.getFocusedEntity();
        if (view == null) {
            return;
        }
        renderPosX = viewerPosX = MathHelper.lerp(partialTicks, view.lastRenderX, view.getX());
        renderPosY = viewerPosY = MathHelper.lerp(partialTicks, view.lastRenderY, view.getY());
        renderPosZ = viewerPosZ = MathHelper.lerp(partialTicks, view.lastRenderZ, view.getZ());

        playerViewY = MathHelper.lerp(partialTicks, view.prevYaw, view.getYaw());
        playerViewX = MathHelper.lerp(partialTicks, view.prevPitch, view.getPitch());
        if (MinecraftClient.getInstance().options.getPerspective() == Perspective.THIRD_PERSON_FRONT) {
            playerViewY += 180.0F;
        }
    }
}
