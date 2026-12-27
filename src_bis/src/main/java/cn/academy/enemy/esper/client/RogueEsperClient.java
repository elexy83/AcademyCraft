package cn.academy.enemy.esper.client;

import cn.academy.enemy.esper.RogueEsperContent;
import cn.academy.enemy.esper.RogueEsperSpawnEggItem;
import cn.academy.entity.ACEntities;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.util.math.ColorHelper;

/** Client initialization of the rogue espers (client only): their renderers, those of their attacks, their eggs' colors. */
public final class RogueEsperClient {

    private RogueEsperClient() {}

    public static void init() {
        EntityRendererRegistry.register(ACEntities.ROGUE_ESPER, RogueEsperRender::new);
        EntityRendererRegistry.register(ACEntities.ESPER_FIREBALL, EsperFireballRender::new);
        EntityRendererRegistry.register(ACEntities.FLAME_WALL, FlameWallRender::new);
        EntityRendererRegistry.register(ACEntities.LIFTED_BLOCK, LiftedBlockRender::new);
        // the vanilla colors of a spawn egg are the same for every stack of it: these depend on the power in its data
        ColorProviderRegistry.ITEM.register((stack, layer) ->
                ColorHelper.Argb.fullAlpha(RogueEsperSpawnEggItem.color(stack, layer)), RogueEsperContent.SPAWN_EGG);
    }

}
