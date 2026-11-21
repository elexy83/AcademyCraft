package cn.lambdalib2.util;

/**
 * Port of net.minecraftforge.fml.relauncher.Side, which LambdaLib2 and AcademyCraft use everywhere
 * to describe the logical side (e.g. in NetworkMessage listeners).
 */
public enum Side {
    CLIENT, SERVER;

    public boolean isServer() {
        return !isClient();
    }

    public boolean isClient() {
        return this == CLIENT;
    }
}
