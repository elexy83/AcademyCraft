package cn.academy.mixin.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.AnimalModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Mental Out (not part of the original mod): the head of an animal or biped model, and how AnimalModel#render scales
 * the head of the young, to lay the star in its eyes (MindStarFeature).
 */
@Mixin(AnimalModel.class)
public interface AnimalModelAccessor {

    @Invoker("getHeadParts")
    Iterable<ModelPart> ac$headParts();

    @Accessor("headScaled")
    boolean ac$headScaled();

    @Accessor("childHeadYOffset")
    float ac$childHeadYOffset();

    @Accessor("childHeadZOffset")
    float ac$childHeadZOffset();

    @Accessor("invertedChildHeadScale")
    float ac$invertedChildHeadScale();

}
