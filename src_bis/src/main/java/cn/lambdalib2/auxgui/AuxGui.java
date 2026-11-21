package cn.lambdalib2.auxgui;

import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.ScaledResolution;

/**
 * Port of LambdaLib2 AuxGui: a HUD overlay drawn over the game (client only).
 */
public abstract class AuxGui {

    public static void register(AuxGui gui) {
        AuxGuiHandler.register(gui);
    }

    // Intrusive states
    boolean lastFrameActive = false;
    double lastActivateTime;

    // Parameters
    /**
     * Whether this AuxGui needs fixed timestep update (ticking). If set to true onTick() method will get called each onTick.
     */
    public boolean requireTicking = false;

    /**
     * Consistent GUIs won't get removed when player is dead.
     */
    public boolean consistent = true;

    /**
     * Judge if this GUI is a foreground GUI and interrupts key listening.
     */
    public boolean foreground = false;

    public boolean disposed;

    public AuxGui() {}

    public void dispose() {
        disposed = true;
    }

    public double getTimeActive() {
        return GameTimer.getTime() - lastActivateTime;
    }

    /**
     * Called when this AuxGui instance is literally removed from the draw list.
     */
    public void onDisposed() {
    }

    /**
     * Called when this AuxGui instance is literally added into the draw list.
     */
    public void onEnable() {
    }

    public void onTick() {
    }

    public abstract void draw(ScaledResolution resolution);

}
