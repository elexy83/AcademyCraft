package cn.lambdalib2.event.forge;

import net.minecraft.entity.player.PlayerEntity;

/** Port of Forge's PlayerWakeUpEvent. */
public class PlayerWakeUpEvent extends PlayerEvent {
    private final boolean wakeImmediately;
    private final boolean updateWorld;
    private final boolean setSpawn;

    /**
     * 1.12 EntityPlayer#wakeUpPlayer(immediately, updateWorldFlag, setSpawn). In 1.21 the spawn point isn't set on
     * wake up anymore, so setSpawn is always true (the vanilla 1.12 callers used true except when the bed vanished).
     */
    public PlayerWakeUpEvent(PlayerEntity player, boolean wakeImmediately, boolean updateWorld, boolean setSpawn) {
        super(player);
        this.wakeImmediately = wakeImmediately;
        this.updateWorld = updateWorld;
        this.setSpawn = setSpawn;
    }

    public boolean wakeImmediately() {
        return wakeImmediately;
    }

    public boolean updateWorld() {
        return updateWorld;
    }

    public boolean shouldSetSpawn() {
        return setSpawn;
    }
}
