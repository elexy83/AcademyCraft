package cn.academy.enemy.kuroyoru.client;

import cn.academy.entity.ACEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** Client initialization of Kuroyoru Umidori (client only): her renderer, the renderer of the nitrogen lances. */
public final class KuroyoruClient {

    private KuroyoruClient() {}

    public static void init() {
        EntityRendererRegistry.register(ACEntities.KUROYORU, KuroyoruRender::new);
        EntityRendererRegistry.register(ACEntities.BOMBER_LANCE, BomberLanceRender::new);
    }

}
