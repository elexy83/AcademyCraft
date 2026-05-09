package cn.academy.ability;

import cn.academy.ability.context.ClientRuntime;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;

/**
 * Base class for anything that can be controlled via key bindings in the preset system.
 *
 * Port notes:
 * - @SideOnly(Side.CLIENT) replaced with @Environment(EnvType.CLIENT).
 * - ClientRuntime wiring is identical in concept; implementation details differ.
 */
public abstract class Controllable {

    private Category category;
    private int ctrlID;

    final void addedControllable(Category cat, int id) {
        this.category = cat;
        this.ctrlID = id;
    }

    public int getCtrlID() {
        return ctrlID;
    }

    public Category getCategory() {
        return category;
    }

    /** Displayed icon for the HUD hint. */
    public abstract Identifier getHintIcon();

    /** Display text for the HUD hint. */
    public abstract String getHintText();

    /**
     * Register this controllable's key delegates with the client runtime.
     * Called on the client when the player activates an ability preset.
     */
    @Environment(EnvType.CLIENT)
    public abstract void activate(ClientRuntime rt, int keyID);
}
