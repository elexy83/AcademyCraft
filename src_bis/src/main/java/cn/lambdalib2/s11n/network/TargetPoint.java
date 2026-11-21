package cn.lambdalib2.s11n.network;

import net.minecraft.util.Identifier;

/**
 * Port of Forge's NetworkRegistry.TargetPoint (dimension ints replaced by world identifiers).
 */
public class TargetPoint {

    public final double x;
    public final double y;
    public final double z;
    public final double range;
    public final Identifier dimension;

    public TargetPoint(Identifier dimension, double x, double y, double z, double range) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.range = range;
        this.dimension = dimension;
    }
}
