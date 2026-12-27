package cn.academy.enemy.sogiita.client;

import cn.academy.enemy.sogiita.GunhaParticles;
import cn.academy.entity.ACEntities;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** Client initialization of Sogiita Gunha (client only): his renderer, what his power makes, the colored particles (other enemies use them). */
public final class SogiitaClient {

    private SogiitaClient() {}

    public static void init() {
        EntityRendererRegistry.register(ACEntities.SOGIITA, SogiitaRender::new);
        SogiitaFx.init();
        ParticleFactoryRegistry reg = ParticleFactoryRegistry.getInstance();
        reg.register(GunhaParticles.BURST, sprites -> new GunhaParticle.Factory(sprites, GunhaParticle.BURST));
        reg.register(GunhaParticles.SMOKE, sprites -> new GunhaParticle.Factory(sprites, GunhaParticle.SMOKE));
        reg.register(GunhaParticles.SPARK, sprites -> new GunhaParticle.Factory(sprites, GunhaParticle.SPARK));
    }

}
