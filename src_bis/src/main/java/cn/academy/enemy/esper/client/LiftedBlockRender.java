package cn.academy.enemy.esper.client;

import cn.academy.Resources;
import cn.academy.enemy.esper.EntityLiftedBlock;
import cn.academy.enemy.esper.TelekinesisPower;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.BlockRenderView;
import org.joml.Quaternionf;

/**
 * Draws a block lifted by a telekinetic (client only): the block's own model, turning, in the light of his power (a halo
 * behind it, its edges lit, patches of light sliding over it). Textures and preview: tools/esper/esper_fx.py.
 */
public class LiftedBlockRender extends EntityRenderer<EntityLiftedBlock> {

    private static final Identifier RIM = Resources.getTexture("entities/telekinesis_rim"),
            VEIL = Resources.getTexture("entities/telekinesis_veil");
    /** Not the layer of the blocks held by entities: that one is drawn after the light, and would hide it. */
    private static final RenderLayer BLOCK = RenderLayer.getEntityCutoutNoCull(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);

    /** Half the size of the cube of light around a block 1 wide. */
    private static final float SHELL = 0.526f;

    public LiftedBlockRender(EntityRendererFactory.Context ctx) {
        super(ctx);
        shadowRadius = 0.5f;
    }

    @Override
    public void render(EntityLiftedBlock e, float yaw, float delta, MatrixStack ms, VertexConsumerProvider vcp, int light) {
        if (e.getBlock().getRenderType() != BlockRenderType.MODEL) {
            return;
        }
        float t = e.age + delta, aura = MathHelper.lerp(delta, e.prevAura, e.aura);
        ms.push();
        ms.translate(0, EntityLiftedBlock.HALF, 0);
        if (aura > 0.02f) {
            RogueEsperRender.glow(ms, vcp.getBuffer(RenderLayer.getEyes(RogueEsperRender.GLOW)), dispatcher.getRotation(), 0.85f,
                    TelekinesisPower.AURA, TelekinesisPower.AURA, t, 0.9f * aura);
        }
        ms.multiply(new Quaternionf(e.prevTurn).slerp(e.turn, delta));
        ms.scale(0.98f, 0.98f, 0.98f);
        block(e.getBlock(), e.getWorld(), e.getBlockPos(), ms, vcp, light);
        if (aura > 0.02f) {
            shell(ms, vcp.getBuffer(RenderLayer.getEyes(RIM)), 1, (0.8f + 0.2f * MathHelper.sin(t * 0.35f)) * aura);
            shell(ms, vcp.getBuffer(RenderLayer.getEnergySwirl(VEIL, t * 0.013f % 1, t * 0.009f % 1)), 0.5f, 0.8f * aura);
        }
        ms.pop();
        super.render(e, yaw, delta, ms, vcp, light);
    }

    /** A block, 1 wide, its center at the origin of ms: its model, tinted as at pos (the grass of the biome). */
    static void block(BlockState s, BlockRenderView world, BlockPos pos, MatrixStack ms, VertexConsumerProvider vcp, int light) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockRenderManager blocks = mc.getBlockRenderManager();
        int c = mc.getBlockColors().getColor(s, world, pos, 0);
        ms.push();
        ms.translate(-0.5, -0.5, -0.5);
        blocks.getModelRenderer().render(ms.peek(), vcp.getBuffer(BLOCK), s, blocks.getModel(s), (c >> 16 & 255) / 255f,
                (c >> 8 & 255) / 255f, (c & 255) / 255f, light, OverlayTexture.DEFAULT_UV);
        ms.pop();
    }

    /**
     * A cube just around the block, in the color of his power times k (additive: the color is the light); each face shows
     * the corner of the texture that is uv wide.
     */
    private static void shell(MatrixStack ms, VertexConsumer vc, float uv, float k) {
        int c = TelekinesisPower.AURA;
        int r = (int) ((c >> 16 & 255) * k), g = (int) ((c >> 8 & 255) * k), b = (int) ((c & 255) * k);
        MatrixStack.Entry en = ms.peek();
        float[] p = new float[3], n = new float[3];
        for (int face = 0; face < 6; ++face) {
            int axis = face / 2, side = face % 2 * 2 - 1;
            for (int j = 0; j < 4; ++j) {
                int i = side > 0 ? j : 3 - j;   // counterclockwise seen from outside
                float u = i == 1 || i == 2 ? 1 : 0, v = i >= 2 ? 1 : 0;
                p[axis] = side * SHELL;
                p[(axis + 1) % 3] = (u * 2 - 1) * SHELL;
                p[(axis + 2) % 3] = (v * 2 - 1) * SHELL;
                n[axis] = side;
                n[(axis + 1) % 3] = n[(axis + 2) % 3] = 0;
                vc.vertex(en, p[0], p[1], p[2]).color(r, g, b, 255).texture(u * uv, v * uv)
                        .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
                        .normal(en, n[0], n[1], n[2]);
            }
        }
    }

    /** It comes out of the ground: lit as just above it, or it would start black. */
    @Override
    protected int getSkyLight(EntityLiftedBlock e, BlockPos pos) {
        return Math.max(super.getSkyLight(e, pos), super.getSkyLight(e, pos.up()));
    }

    @Override
    protected int getBlockLight(EntityLiftedBlock e, BlockPos pos) {
        return Math.max(super.getBlockLight(e, pos), super.getBlockLight(e, pos.up()));
    }

    @Override
    public Identifier getTexture(EntityLiftedBlock e) {
        return SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
    }

}
