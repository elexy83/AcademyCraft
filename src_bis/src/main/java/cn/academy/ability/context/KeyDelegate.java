package cn.academy.ability.context;

import cn.academy.ability.Skill;
//import net.minecraftforge.fml.common.registry.RegistryDelegate.Delegate;
import cn.lambdalib2.util.Side;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;

/**
 * {@link KeyDelegate} is provided by a skill and handles key delegation of ONE key.
 * @author WeAthFolD
 */
public abstract class KeyDelegate {

    private Integer identifier = null;

    public void onKeyDown() {}

    public void onKeyUp() {}

    public void onKeyAbort() {}

    public void onKeyTick() {}

    protected final MinecraftClient getMC() {
        return MinecraftClient.getInstance();
    }

    protected final PlayerEntity getPlayer() {
        return getMC().player;
    }

    /**
     * @return The icon displayed in the key hint UI.
     */
    public abstract Identifier getIcon();

    /**
     * @return The skill subID used in cooldown
     */
    public abstract int createID();

    /**
     * @return The skill that this delegate belongs to
     */
    public abstract Skill getSkill();

    /**
     * @return The identifier of this KeyDelegate used in cooldown
     */
    public final Integer getIdentifier() {
        if (identifier == null) {
            identifier = createID();
        }
        return identifier;
    }

    public DelegateState getState() {
        return DelegateState.IDLE;
    }

}