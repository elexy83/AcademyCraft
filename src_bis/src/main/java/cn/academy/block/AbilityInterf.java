package cn.academy.block;

/**
 * object AbilityInterf of AbilityInterferer.scala.
 * <p>
 * The original bound RenderDynamicBlock to TileAbilityInterferer: an empty TileEntitySpecialRenderer (its body was
 * commented out, and the default render drew a name plate only for tile entities with a display name, which
 * TileInventory doesn't have), so nothing is registered for it.
 */
public final class AbilityInterf {

    private AbilityInterf() {}

    public static final double minRange = 10.0;
    public static final double maxRange = 100.0;

    public static final String MSG_SYNC = "sync";
    public static final String MSG_UPDATE_RANGE = "set_range";
    public static final String MSG_UPDATE_WHITELIST = "set_whitelist";
    public static final String MSG_UPDATE_ENABLED = "set_enabled";
    public static final int SLOT_BATTERY = 0;

}
