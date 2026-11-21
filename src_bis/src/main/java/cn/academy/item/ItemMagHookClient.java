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
 * Client part of {@link ItemMagHook}: initClient and onModelBake of the original.
 * <p>
 * The item model (models/item/mag_hook.json) is builtin/entity: the TEISR draws the OBJ model with the perspective
 * transforms of {@link BakedModelForTEISR}, except in the GUI where the original used the item's JSON model
 * (mapModel(GUI, original)), kept as models/item/mag_hook_gui.json.
 */
final class ItemMagHookClient {

    private ItemMagHookClient() {}

    private static final Identifier GUI_MODEL = Identifier.of("academy", "item/mag_hook_gui");

    static void initClient(ItemMagHook item) {
        ModelLoadingPlugin.register(ctx -> ctx.addModels(GUI_MODEL));

        TEISRModel teisr = new TEISRModel(
            Resources.getModel("maghook"),
            Resources.getTexture("models/maghook"),
            new TransformChain().scale(0.01f).build()
        );

        // onModelBake
        BakedModelForTEISR bakedModel = new BakedModelForTEISR(teisr);

        Matrix4f fpTrans = new TransformChain()
            .scale(1.4f)
            .rotate(0, 90, 180)
            .translate(0f, .5f, 0.4f)
            .build();

        Matrix4f fpTransLeft = new TransformChain(fpTrans)
            .translate(1.4f, 0f, 0f)
            .build();

        Matrix4f tpTrans = new TransformChain()
            .rotate(0, 90, 180)
            .scale(.8f)
            .translate(-.4f, .5f, .7f)
            .build();

        Matrix4f tpTransLeft = new TransformChain(tpTrans)
            .translate(0.9f, 0f, 0f)
            .build();

        bakedModel.mapTransform(ModelTransformationMode.FIRST_PERSON_LEFT_HAND, fpTransLeft);
        bakedModel.mapTransform(ModelTransformationMode.FIRST_PERSON_RIGHT_HAND, fpTrans);

        bakedModel.mapTransform(ModelTransformationMode.THIRD_PERSON_LEFT_HAND, tpTransLeft);
        bakedModel.mapTransform(ModelTransformationMode.THIRD_PERSON_RIGHT_HAND, tpTrans);

        bakedModel.mapTransform(ModelTransformationMode.GROUND,
            new TransformChain().rotate(0, 90, 180).translate(-.4f, .9f, .7f).scale(.5f).build());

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
