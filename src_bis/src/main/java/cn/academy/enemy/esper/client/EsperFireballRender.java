package cn.academy.enemy.esper.client;

import cn.academy.enemy.esper.EntityEsperFireball;
import cn.academy.enemy.esper.PyrokinesisPower;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** Draws a fireball of a rogue esper (client only): a flickering ball of fire and a tail of fading puffs. */
public class EsperFireballRender extends EntityRenderer<EntityEsperFireball> {

    /** How many puffs trail behind it (tools/esper/esper_fx.py previews the same). */
    private static final int TAIL = 5;

    public EsperFireballRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(EntityEsperFireball e, float yaw, float tickDelta, MatrixStack ms, VertexConsumerProvider vcp,
                       int light) {
        float t = e.age + tickDelta, s = e.getSize();
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEyes(RogueEsperRender.GLOW));
        Vec3d v = e.getVelocity();
        ms.push();
        ms.translate(0, e.getHeight() / 2, 0);
        for (int i = TAIL; i >= 1; --i) {   // the tail: smaller, dimmer puffs behind it, close enough to blur together
            ms.push();
            ms.translate(-v.x * i * 0.35, -v.y * i * 0.35, -v.z * i * 0.35);
            RogueEsperRender.glow(ms, vc, dispatcher.getRotation(), s * (1 - 0.13f * i), PyrokinesisPower.FLAME,
                    PyrokinesisPower.EMBER, t + i * 5, 0.6f - 0.1f * i);
            ms.pop();
        }
        RogueEsperRender.glow(ms, vc, dispatcher.getRotation(), s, PyrokinesisPower.FLAME, PyrokinesisPower.CORE, t, 1);
        ms.pop();
        super.render(e, yaw, tickDelta, ms, vcp, light);
    }

    @Override
    public Identifier getTexture(EntityEsperFireball e) {
        return RogueEsperRender.GLOW;
    }

}
