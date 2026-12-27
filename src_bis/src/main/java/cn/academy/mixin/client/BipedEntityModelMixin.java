package cn.academy.mixin.client;

import cn.academy.ability.vanilla.liquidshadow.client.LSClient;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Liquid Shadow (not part of the original mod): the pose of a player aiming Liquid Javelin or holding Liquid Hammer,
 * and Mental Out's the remote pointed and clicked, after the vanilla pose
 * (PlayerEntityModel copies the arms to its sleeves after this, the armor and held items follow the arms).
 */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin<T extends LivingEntity> {

    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void ac$liquidJavelinPose(T entity, float limbAngle, float limbDistance, float animationProgress,
                                      float headYaw, float headPitch, CallbackInfo ci) {
        if (entity instanceof PlayerEntity player) {
            LSClient.javelinPose(player, (BipedEntityModel<?>) (Object) this);
            LSClient.hammerPose(player, (BipedEntityModel<?>) (Object) this);
            cn.academy.robot.client.RobotClient.riderPose(player, (BipedEntityModel<?>) (Object) this);
            cn.academy.cyborg.client.CyborgPoses.apply(player, (BipedEntityModel<?>) (Object) this);
            // Mental Out: the arm pointing the remote and clicking it
            cn.academy.ability.vanilla.mentalout.client.RemotePose.apply(player, (BipedEntityModel<?>) (Object) this);
        }
    }

}
