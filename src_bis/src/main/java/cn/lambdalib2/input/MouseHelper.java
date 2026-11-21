package cn.lambdalib2.input;

/**
 * Stand-in for 1.12's net.minecraft.util.MouseHelper (client only).
 * <p>
 * Each frame where the mouse turns the player (cursor grabbed, in game), {@link #mouseXYChange(int, int)} receives the
 * mouse movement (LWJGL2 Mouse.getDX / getDY: Y up) and the player turns by {@link #deltaX} / {@link #deltaY}.
 * Setting {@link #current} replaces the helper, like assigning Minecraft#mouseHelper in 1.12 (see MouseMixin).
 */
public class MouseHelper {

    /** Minecraft#mouseHelper of 1.12: null for the vanilla behaviour. */
    public static MouseHelper current;

    public int deltaX, deltaY;

    /** mouseXYChange of 1.12 (Mouse.getDX(), Mouse.getDY()). */
    public void mouseXYChange(int dx, int dy) {
        this.deltaX = dx;
        this.deltaY = dy;
    }

}
