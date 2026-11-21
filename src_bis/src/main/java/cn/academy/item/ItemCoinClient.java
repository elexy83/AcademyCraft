package cn.academy.item;

import cn.academy.Resources;
import cn.academy.client.render.item.BakedModelForTEISR;
import cn.lambdalib2.render.TransformChain;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.RenderUtils;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import org.joml.Matrix4f;

/**
 * Client part of {@link ItemCoin}: initClient and onModelBake of the original.
 * The item model (models/item/coin.json) is builtin/entity; its perspective transforms are applied by
 * {@link BakedModelForTEISR}.
 */
final class ItemCoinClient {

    private ItemCoinClient() {
    }

    static void initClient(ItemCoin item) {
        BakedModelForTEISR bakedModel = new BakedModelForTEISR(itemStackIn -> {
            GL11.glPushMatrix();
            GL11.glTranslated(0, 0, .5);
            RenderUtils.drawEquippedItem(0.04f, Resources.TEX_COIN_BACK, Resources.TEX_COIN_FRONT);
            GL11.glPopMatrix();
        });

        Matrix4f fpTrans = new TransformChain().scale(.5f, .5f, .5f).translate(.2f, 0, -.1f).build();
        bakedModel.mapTransform(ModelTransformationMode.FIRST_PERSON_LEFT_HAND, fpTrans);
        bakedModel.mapTransform(ModelTransformationMode.FIRST_PERSON_RIGHT_HAND, fpTrans);

        Matrix4f tpTrans = new TransformChain().scale(.2f).translate(0, 0, .0f).build();
        bakedModel.mapTransform(ModelTransformationMode.THIRD_PERSON_LEFT_HAND, tpTrans);
        bakedModel.mapTransform(ModelTransformationMode.THIRD_PERSON_RIGHT_HAND, tpTrans);

        bakedModel.mapTransform(ModelTransformationMode.GROUND,
            new TransformChain()
                .scale(-0.3f, -0.3f, 0.3f)
                .translate(0f, 0.1f, 0f)
                .build()
        );

        BuiltinItemRendererRegistry.INSTANCE.register(item, bakedModel);
    }
}
