package cn.academy.energy;

/**
 * Constants for the AcademyCraft wireless energy system.
 * Energy unit: TP (Thermal Power).
 */
public final class IFConstants {
    private IFConstants() {}

    /** Conversion: 1 RF = this many TP */
    public static final double RF_TO_TP = 0.1;

    /** Conversion: 1 EU (IC2) = this many TP */
    public static final double EU_TO_TP = 0.4;

    /** Max range for wireless energy transmission (blocks) */
    public static final int MAX_WIRELESS_RANGE = 20;
}
