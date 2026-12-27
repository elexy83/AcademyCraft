package cn.academy.robot.client;

import cn.academy.entity.ACEntities;
import cn.academy.robot.EntityCleaningRobot;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.player.PlayerEntity;

/** Client initialization of the robots (client only): renderers, the pose of a player riding a cleaning robot. */
public final class RobotClient {

    private RobotClient() {}

    public static void init() {
        EntityRendererRegistry.register(ACEntities.SECURITY_ROBOT, SecurityRobotRender::new);
        EntityRendererRegistry.register(ACEntities.ROBOT_NET, RobotNetRender::new);
        EntityRendererRegistry.register(ACEntities.NET_WRAP, NetWrapRender::new);
        EntityRendererRegistry.register(ACEntities.CLEANING_ROBOT, CleaningRobotRender::new);
    }

    /**
     * A player riding a cleaning robot sits cross-legged on its lid (after the vanilla riding pose, see
     * BipedEntityModelMixin): both legs forward, crossed in front of him, one a little above the other; his hands
     * rest on his knees.
     */
    public static void riderPose(PlayerEntity player, BipedEntityModel<?> model) {
        if (!(player.getVehicle() instanceof EntityCleaningRobot)) {
            return;
        }
        model.rightLeg.pitch = -1.5f;
        model.rightLeg.yaw = 1.0f;
        model.rightLeg.roll = 0;
        model.leftLeg.pitch = -1.38f;
        model.leftLeg.yaw = -1.0f;
        model.leftLeg.roll = 0;
        model.rightArm.pitch = -0.75f;
        model.rightArm.yaw = 0.25f;
        model.leftArm.pitch = -0.75f;
        model.leftArm.yaw = -0.25f;
    }

}
