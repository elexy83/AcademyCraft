package cn.lambdalib2.event.forge;

import cn.lambdalib2.event.Cancelable;
import cn.lambdalib2.event.Event;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.ScaledResolution;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

/**
 * Port of Forge's RenderGameOverlayEvent of 1.12 (client only).
 * <p>
 * Only the CROSSHAIRS element is posted (by InGameHudMixin, around InGameHud#renderCrosshair): Pre before the
 * crosshair (canceling it skips the crosshair and the Post event), Post after it. As in 1.12, both are posted whatever
 * the perspective. A listener of the base class receives both.
 */
public class RenderGameOverlayEvent extends Event {

    public enum ElementType {
        ALL, HELMET, PORTAL, CROSSHAIRS, BOSSHEALTH, BOSSINFO, ARMOR, HEALTH, FOOD, AIR, HOTBAR, EXPERIENCE, TEXT,
        HEALTHMOUNT, JUMPBAR, CHAT, PLAYER_LIST, DEBUG, POTION_ICONS, SUBTITLES, FPS_GRAPH, VIGNETTE
    }

    private final float partialTicks;
    private final ScaledResolution resolution;
    private final ElementType type;

    public RenderGameOverlayEvent(float partialTicks, ScaledResolution resolution, ElementType type) {
        this.partialTicks = partialTicks;
        this.resolution = resolution;
        this.type = type;
    }

    public float getPartialTicks() {
        return partialTicks;
    }

    public ScaledResolution getResolution() {
        return resolution;
    }

    public ElementType getType() {
        return type;
    }

    @Cancelable
    public static class Pre extends RenderGameOverlayEvent {
        public Pre(float partialTicks, ScaledResolution resolution, ElementType type) {
            super(partialTicks, resolution, type);
        }
    }

    public static class Post extends RenderGameOverlayEvent {
        public Post(float partialTicks, ScaledResolution resolution, ElementType type) {
            super(partialTicks, resolution, type);
        }
    }

    /**
     * Posts the Pre or Post event of an element, with the GL11 emulation set on the HUD's matrices.
     * @return whether the (Pre) event was canceled
     */
    public static boolean post(DrawContext context, RenderTickCounter tickCounter, ElementType type, boolean pre) {
        context.draw(); // flush the vanilla HUD batches first
        GL11.pushContext(context.getMatrices());
        try {
            ScaledResolution res = new ScaledResolution(MinecraftClient.getInstance());
            float partialTicks = tickCounter.getTickDelta(false);
            RenderGameOverlayEvent evt = pre ? new Pre(partialTicks, res, type) : new Post(partialTicks, res, type);
            return MinecraftForge.EVENT_BUS.post(evt);
        } finally {
            GL11.glColor4f(1, 1, 1, 1);
            GL11.popContext();
        }
    }

}
