package cn.academy.item;

import cn.academy.Resources;
import cn.academy.client.render.item.BakedModelForTEISR;
import cn.academy.client.render.item.TEISRModel;
import cn.lambdalib2.render.TransformChain;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

/**
 * Client part of {@link ItemSilbarn}: initClient and onModelBake of the original.
 * <p>
 * The item model (models/item/silbarn.json) is builtin/entity: the TEISR draws the OBJ model with the perspective
 * transforms of {@link BakedModelForTEISR}, except in the GUI where the original used the item's JSON model
 * (mapModel(GUI, original)), kept as models/item/silbarn_gui.json.
 */
final class ItemSilbarnClient {

    private ItemSilbarnClient() {}

    private static final Identifier GUI_MODEL = Identifier.of("academy", "item/silbarn_gui");

    static void initClient(ItemSilbarn item) {
        ModelLoadingPlugin.register(ctx -> ctx.addModels(GUI_MODEL));

        TEISRModel teisr = new TEISRModel(
            Resources.getModel("silbarn"),
            Resources.getTexture("models/silbarn"),
            new TransformChain().scale(0.0625f).rotate(90, 0, 0).build()
        );

        // onModelBake
        BakedModelForTEISR bakedModel = new BakedModelForTEISR(teisr);

        Matrix4f fpTrans = new TransformChain()
            .rotate(0, 90, 90)
            .translate(1f, 0.5f, 0.2f)
            .build();

        Matrix4f fpTransLeft = new TransformChain(fpTrans)
            .translate(0f, -1f, 0f)
            .build();

        Matrix4f tpTrans = new TransformChain()
            .rotate(90, 0, 90)
            .scale(.6f)
            .translate(-.3f,  .3f, -.3f)
            .build();

        Matrix4f tpTransLeft = new TransformChain(tpTrans)
            .translate(0, 0, 0.5f)
            .build();

        bakedModel.mapTransform(ModelTransformationMode.FIRST_PERSON_LEFT_HAND, fpTransLeft);
        bakedModel.mapTransform(ModelTransformationMode.FIRST_PERSON_RIGHT_HAND, fpTrans);

        bakedModel.mapTransform(ModelTransformationMode.THIRD_PERSON_LEFT_HAND, tpTransLeft);
        bakedModel.mapTransform(ModelTransformationMode.THIRD_PERSON_RIGHT_HAND, tpTrans);
        bakedModel.mapTransform(ModelTransformationMode.GROUND, tpTrans);

        BuiltinItemRendererRegistry.INSTANCE.register(item, (stack, mode, matrices, vertexConsumers, light, overlay) -> {
            if (mode == ModelTransformationMode.GUI) {
                // mapModel(GUI, original): drawn as that model, which the builtin model's translate(-.5) must not move
                MinecraftClient mc = MinecraftClient.getInstance();
                BakedModel model = mc.getBakedModelManager().getModel(GUI_MODEL);
                matrices.push();
                matrices.translate(0.5f, 0.5f, 0.5f);
                mc.getItemRenderer().renderItem(stack, mode, false, matrices, vertexConsumers, light, overlay, model);
                matrices.pop();
            } else {
                bakedModel.render(stack, mode, matrices, vertexConsumers, light, overlay);
            }
        });
    }

}
