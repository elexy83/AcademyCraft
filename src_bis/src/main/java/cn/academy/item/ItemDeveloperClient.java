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
 * Client part of {@link ItemDeveloper}: initClient and onModelBake of the original.
 * <p>
 * The item model (models/item/developer_portable.json) is builtin/entity: the TEISR draws the OBJ model with the
 * perspective transforms of {@link BakedModelForTEISR}, except in the GUI where the original used the item's JSON
 * model (mapModel(GUI, original)). That model was used without its overrides (the TEISR model returned
 * ItemOverrideList.NONE), so the GUI shows "developer_portable_gui", the JSON model without overrides.
 */
final class ItemDeveloperClient {

    private ItemDeveloperClient() {}

    private static final Identifier GUI_MODEL = Identifier.of("academy", "item/developer_portable_gui");

    static void initClient(ItemDeveloper item) {
        ModelLoadingPlugin.register(ctx -> ctx.addModels(GUI_MODEL));

        TEISRModel teisr = new TEISRModel(
            Resources.getModel("developer_portable"),
            Resources.getTexture("models/developer_portable"),
            new TransformChain().build()
        );
        BakedModelForTEISR bakedModel = new BakedModelForTEISR(teisr);
        Matrix4f fpTrans = new TransformChain()
            .rotate(0f, 180f, 0f)
            .scale(.3f)
            .translate(.34f, -.1f, -.1f)
            .build();
        bakedModel.mapTransform(ModelTransformationMode.FIRST_PERSON_LEFT_HAND, fpTrans);
        bakedModel.mapTransform(ModelTransformationMode.FIRST_PERSON_RIGHT_HAND, fpTrans);

        Matrix4f tpTrans = new TransformChain()
            .rotate(0, 180, 0).scale(.2f)
            .build();
        bakedModel.mapTransform(ModelTransformationMode.THIRD_PERSON_LEFT_HAND, tpTrans);
        bakedModel.mapTransform(ModelTransformationMode.THIRD_PERSON_RIGHT_HAND, tpTrans);

        bakedModel.mapTransform(ModelTransformationMode.GROUND,
            new TransformChain().scale(-.15f, -.15f, .15f).translate(0, 0.1f, 0).build());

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
