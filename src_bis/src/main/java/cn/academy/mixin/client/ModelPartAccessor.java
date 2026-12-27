package cn.academy.mixin.client;

import net.minecraft.client.model.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;

/** Mental Out (not part of the original mod): the boxes and children of a model part, to find a mob's face (MindStarFeature). */
@Mixin(ModelPart.class)
public interface ModelPartAccessor {

    @Accessor("cuboids")
    List<ModelPart.Cuboid> ac$cuboids();

    @Accessor("children")
    Map<String, ModelPart> ac$children();

}
