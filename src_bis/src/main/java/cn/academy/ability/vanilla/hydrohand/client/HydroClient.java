package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.Resources;
import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.ability.vanilla.hydrohand.entity.EntitySerpents;
import cn.academy.entity.ACEntities;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Client initialization of Hydro Hand (client only): renderers, the serpents of the players around, and the HUD (one
 * drop per serpent under the crosshair: bright when available, faint when busy).
 */
public final class HydroClient {

    private HydroClient() {}

    private static final Identifier HUD_DROP = Resources.getTexture("guis/hydro_serpent");

    private static final Map<PlayerEntity, EntitySerpents> serpents = new WeakHashMap<>();
    /** Whether each player around had his serpents out at the last tick: when they appear, they come out of the bucket. */
    private static final Map<PlayerEntity, Boolean> hadSerpents = new WeakHashMap<>();

    public static void init() {
        EntityRendererRegistry.register(ACEntities.SERPENTS, SerpentsRender::new);
        EntityRendererRegistry.register(ACEntities.HYDRO_FX, HydroFxRender::new);
        EntityRendererRegistry.register(ACEntities.HYDRO_SPHERE, HydroSphereRender::new);
        EntityRendererRegistry.register(ACEntities.TYPHOON, TyphoonRender::new);
        ClientTickEvents.END_CLIENT_TICK.register(HydroClient::tick);
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> hud(ctx));
    }

    /** Every player whose serpents are out gets the entity that draws them. */
    private static void tick(MinecraftClient mc) {
        if (mc.world == null) {
            serpents.clear();
            hadSerpents.clear();
            return;
        }
        for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            boolean active = HydroData.get(player).active;
            boolean summoned = active && Boolean.FALSE.equals(hadSerpents.put(player, active));
            if (!active) {
                continue;
            }
            EntitySerpents e = serpents.get(player);
            if (e == null || e.isRemoved() || e.getWorld() != mc.world) {
                e = new EntitySerpents(mc.world, player, summoned);
                mc.world.spawnEntity(e);
                serpents.put(player, e);
            }
        }
    }

    /** The entity drawing the serpents of the player, if they are out or ending. */
    public static EntitySerpents serpentsOf(PlayerEntity player) {
        EntitySerpents e = serpents.get(player);
        return e == null || e.isRemoved() ? null : e;
    }

    private static void hud(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) {
            return;
        }
        HydroData data = HydroData.get(mc.player);
        if (!data.active || data.total <= 0) {
            return;
        }
        int n = data.total, available = data.available(), size = 8, gap = 2;
        // beside the hotbar, centered on its height
        int x0 = cn.academy.ability.vanilla.liquidshadow.client.LSClient.besideHotbar(ctx, mc, n * size + (n - 1) * gap);
        int y0 = ctx.getScaledWindowHeight() - 11 - size / 2;
        RenderSystem.enableBlend();
        for (int i = 0; i < n; ++i) {
            ctx.setShaderColor(1, 1, 1, i < available ? 0.95f : 0.28f);
            ctx.drawTexture(HUD_DROP, x0 + i * (size + gap), y0, 0, 0, size, size, size, size);
        }
        ctx.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

}
