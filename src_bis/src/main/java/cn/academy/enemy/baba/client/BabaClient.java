package cn.academy.enemy.baba.client;

import cn.academy.Resources;
import cn.academy.enemy.baba.EntityBaba;
import cn.academy.enemy.baba.EntityMantisMissile;
import cn.academy.entity.ACEntities;
import cn.academy.robot.client.RobotDraw;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** Client initialization of Baba Yoshio's content (client only): the renderers. */
public final class BabaClient {

    private BabaClient() {}

    public static void init() {
        EntityRendererRegistry.register(ACEntities.GREAT_DANE, GreatDaneRender::new);
        EntityRendererRegistry.register(ACEntities.MANTIS, MantisRender::new);
        EntityRendererRegistry.register(ACEntities.BABA, BabaRender::new);
        EntityRendererRegistry.register(ACEntities.MANTIS_MISSILE, MissileRender::new);
    }

    /** Baba Yoshio: the player model with his skin (brown hair, navy sweater vest over a white shirt, red tie, khakis). */
    public static class BabaRender extends MobEntityRenderer<EntityBaba, PlayerEntityModel<EntityBaba>> {

        private static final Identifier TEXTURE = Resources.getTexture("entities/baba_yoshio");

        public BabaRender(EntityRendererFactory.Context ctx) {
            super(ctx, new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER), false), 0.5f);
        }

        @Override
        public Identifier getTexture(EntityBaba entity) {
            return TEXTURE;
        }

    }

    /** A missile of the Mantis: a dark body, a pale nose, a glowing exhaust. */
    public static class MissileRender extends LegacyEntityRender<EntityMantisMissile> {

        private static final float[] BODY = { 0.25f, 0.26f, 0.29f }, NOSE = { 0.8f, 0.82f, 0.85f }, FLAME = { 1.0f, 0.6f, 0.2f };

        public MissileRender(EntityRendererFactory.Context ctx) {
            super(ctx);
        }

        @Override
        public void doRender(EntityMantisMissile e, double x, double y, double z, float yaw, float partialTicks) {
            Vec3d v = e.getVelocity();
            Vec3d dir = v.lengthSquared() > 1e-6 ? v.normalize() : new Vec3d(0, 1, 0);
            GL11.glPushMatrix();
            GL11.glTranslated(x, y + e.getHeight() / 2, z);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_LIGHTING);
            RobotDraw.latheAxis(dir.multiply(-0.22), dir.multiply(0.14),
                    new double[][] { { 0, 0.05 }, { 0.75, 0.055 }, { 1, 0.05 } }, 10, BODY);
            RobotDraw.latheAxis(dir.multiply(0.14), dir.multiply(0.26), new double[][] { { 0, 0.05 }, { 1, 0.0 } }, 10, NOSE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.setLightmapTextureCoords(240f, 240f);
            RobotDraw.latheAxis(dir.multiply(-0.55), dir.multiply(-0.22), new double[][] { { 0, 0.0 }, { 1, 0.045 } }, 8, FLAME);
            GL11.glEnable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glPopMatrix();
        }

    }

}
