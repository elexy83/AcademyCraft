package cn.academy.ability.develop;

/**
 * Interface implemented by entities that can perform skill development
 * (portable developer item, block developers).
 */
public interface IDeveloper {
    DeveloperType getDeveloperType();

    /** Returns the current energy stored (IF units). */
    double getEnergy();
    double getMaxEnergy();

    /** Consume the given amount of energy. Returns true if successful. */
    boolean tryPullEnergy(double amount);

    /** Called when the developer GUI is closed (override to sync item NBT, etc.). */
    default void onGuiClosed() {}
}
