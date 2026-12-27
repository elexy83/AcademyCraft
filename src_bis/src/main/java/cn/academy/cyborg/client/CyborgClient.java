package cn.academy.cyborg.client;

import cn.academy.cyborg.CyborgContent;
import cn.academy.cyborg.CyborgData;
import cn.academy.cyborg.unit.TileTherapyUnit;
import cn.academy.entity.ACEntities;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.client.render.entity.PlayerEntityRenderer;

/** Client initialization of the cyborg parts and of the Cyborg Therapy Unit (client only, see CYBORG.md). */
public final class CyborgClient {

    private CyborgClient() {}

    public static void init() {
        CyborgData.client = new CyborgFx();
        CyborgKeys.init();
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
            if (renderer instanceof PlayerEntityRenderer player) {
                helper.register(new CyborgPartsFeature(player));
            }
        });
        HudRenderCallback.EVENT.register((ctx, counter) -> CyborgHud.draw(ctx, counter.getTickDelta(true)));
        EntityRendererRegistry.register(ACEntities.WATER_SLASH, WaterSlashRender::new);
        BlockEntityRendererFactories.register(CyborgContent.THERAPY_UNIT_TILE, TherapyUnitRender::new);
        TileTherapyUnit.clientTick = TherapyUnitClient::tick;
        ClientTickEvents.END_CLIENT_TICK.register(TherapyUnitClient::camera);
    }

}
