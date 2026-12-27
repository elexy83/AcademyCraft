package cn.academy.ability.vanilla.hydrohand.client;

import cn.academy.ability.vanilla.hydrohand.entity.EntitySerpents;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Draws the water currents of a player (client only) in the chosen water (Water, 1D): what Currents says each does,
 * and what they left in the world (hits, drops, wet ground). In first person his own currents fade when they pass
 * near his eyes.
 */
public class SerpentsRender extends LegacyEntityRender<EntitySerpents> {

    public SerpentsRender(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void doRender(EntitySerpents e, double x, double y, double z, float yaw, float partialTicks) {
        PlayerEntity player = e.player;
        Currents c = e.currents;
        if (player == null || c == null) {
            return;
        }
        double t = GameTimer.getTime();
        c.frame(t, partialTicks);
        MinecraftClient mc = MinecraftClient.getInstance();
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        Water.Sink s = new Water.Sink(e.getLerpedPos(partialTicks), currentLight);
        if (player == mc.player && mc.options.getPerspective().isFirstPerson()) {
            s.nearFade = 0.9;
        }
        c.draw(s, t);
        s.flush(currentVertexConsumers, GL11.getMatrices().peek().getPositionMatrix());
        GL11.glPopMatrix();
    }

}
