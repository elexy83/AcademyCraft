package cn.lambdalib2.auxgui;

import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.ClientDisconnectionFromServerEvent;
import cn.lambdalib2.event.forge.TickEvent.ClientTickEvent;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.RenderUtils;
import cn.lambdalib2.util.ScaledResolution;
import com.google.common.collect.ImmutableList;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;

/**
 * Port of LambdaLib2 AuxGuiHandler (client only). AuxGuis are drawn after the vanilla HUD
 * (the original drew them on RenderGameOverlayEvent EXPERIENCE).
 */
public class AuxGuiHandler {

    private static final AuxGuiHandler instance = new AuxGuiHandler();

    private AuxGuiHandler() {
    }

    private static boolean iterating;
    private static final List<AuxGui> auxGuiList = new LinkedList<>();
    private static final List<AuxGui> toAddList = new ArrayList<>();

    /** Called once by LambdaLib2Client. */
    public static void init() {
        MinecraftForge.EVENT_BUS.register(instance);
        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> instance.doRender(drawContext));
    }

    public static void register(AuxGui gui) {
        if (!iterating)
            doAdd(gui);
        else
            toAddList.add(gui);
    }

    public static List<AuxGui> active() {
        return ImmutableList.copyOf(auxGuiList);
    }

    public static boolean hasForegroundGui() {
        return auxGuiList.stream().anyMatch(gui -> !gui.disposed && gui.foreground);
    }

    private static void doAdd(AuxGui gui) {
        auxGuiList.add(gui);
        MinecraftForge.EVENT_BUS.post(new OpenAuxGuiEvent(gui));
        gui.onEnable();
    }

    private static void startIterating() {
        iterating = true;
    }

    private static void endIterating() {
        iterating = false;
    }

    private void doRender(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden) return;

        ctx.draw(); // flush vanilla HUD batches first

        GL11.pushContext(ctx.getMatrices());
        // GL state of 1.12's overlay rendering: texturing on
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDepthFunc(GL11.GL_ALWAYS);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        RenderUtils.pushTextureState();

        ScaledResolution res = new ScaledResolution(mc);
        Iterator<AuxGui> iter = auxGuiList.iterator();
        startIterating();
        try {
            while (iter.hasNext()) {
                AuxGui gui = iter.next();
                if (!gui.disposed) {
                    if (!gui.lastFrameActive)
                        gui.lastActivateTime = GameTimer.getTime();
                    gui.draw(res);
                    gui.lastFrameActive = true;
                }
            }
        } finally {
            endIterating();
            RenderUtils.popTextureState();
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glDepthMask(true);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.popContext();
        }
    }

    @SubscribeEvent
    public void clientTick(ClientTickEvent event) {
        if (!MinecraftClient.getInstance().isPaused()) {
            for (AuxGui gui : toAddList)
                doAdd(gui);
            toAddList.clear();

            Iterator<AuxGui> iter = auxGuiList.iterator();
            startIterating();
            while (iter.hasNext()) {
                AuxGui gui = iter.next();

                if (gui.disposed) {
                    gui.onDisposed();
                    gui.lastFrameActive = false;
                    iter.remove();
                } else if (gui.requireTicking) {
                    if (!gui.lastFrameActive)
                        gui.lastActivateTime = GameTimer.getTime();
                    gui.onTick();
                    gui.lastFrameActive = true;
                }
            }
            endIterating();
        }
    }

    @SubscribeEvent
    public void disconnected(ClientDisconnectionFromServerEvent event) {
        startIterating();
        Iterator<AuxGui> iter = auxGuiList.iterator();
        while (iter.hasNext()) {
            AuxGui gui = iter.next();
            if (!gui.consistent) {
                gui.onDisposed();
                iter.remove();
            }
        }
        endIterating();
    }
}
