package cn.academy.robot;

import cn.academy.ACItems;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.event.MinecraftForge;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

/**
 * The robots of Academy City (not part of the original mod): the security robots and the cleaning robots (their
 * items, attributes), and the tracking of the skill attacks of the security robots' owners. Specs: SECURITY_ROBOT.md,
 * CLEANING_ROBOT.md.
 */
public final class SecurityRobotContent {

    private SecurityRobotContent() {}

    public static final ItemSecurityRobot SECURITY_ROBOT = new ItemSecurityRobot();
    public static final ItemCleaningRobot CLEANING_ROBOT = new ItemCleaningRobot();

    public static void register() {
        ACItems.registerExtra("security_robot", SECURITY_ROBOT);
        ACItems.registerExtra("cleaning_robot", CLEANING_ROBOT);
        FabricDefaultAttributeRegistry.register(ACEntities.SECURITY_ROBOT, EntitySecurityRobot.createAttributes());
        FabricDefaultAttributeRegistry.register(ACEntities.CLEANING_ROBOT, EntityCleaningRobot.createAttributes());
        MinecraftForge.EVENT_BUS.register(RobotTargets.INSTANCE);
    }

}
