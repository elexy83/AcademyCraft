package cn.lambdalib2.event;

/**
 * Stand-in for net.minecraftforge.common.MinecraftForge so ported code keeps using {@code MinecraftForge.EVENT_BUS}.
 * Forge's FML bus ({@code FMLCommonHandler.instance().bus()}) is the same bus in the port.
 */
public final class MinecraftForge {
    private MinecraftForge() {}

    public static final EventBus EVENT_BUS = new EventBus();
}
