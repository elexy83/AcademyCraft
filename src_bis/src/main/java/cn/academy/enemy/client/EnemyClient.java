package cn.academy.enemy.client;

import cn.academy.enemy.EnemyContent;
import cn.academy.entity.ACEntities;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** Client initialization of the enemies (client only): renderers, the 3D revolver shotgun item and its reload key. */
public final class EnemyClient {

    private EnemyClient() {}

    public static void init() {
        EntityRendererRegistry.register(ACEntities.POWERED_SUIT, PoweredSuitRender::new);
        EntityRendererRegistry.register(ACEntities.SUIT_SHELL, SuitShellRender::new);
        BuiltinItemRendererRegistry.INSTANCE.register(EnemyContent.REVOLVER_SHOTGUN, new RevolverShotgunItemRender());
        RevolverShotgunKey.init();
    }

}
