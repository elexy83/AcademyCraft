package cn.academy.enemy;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * There is only one of a boss who is someone (Sogiita Gunha, Kuroyoru Umidori), saved with the overworld's data: the one
 * which holds the place (its UUID) renews it while it is loaded; another one that loads meanwhile vanishes. The place frees
 * when it leaves or dies, or after a day of the game without news of it (its chunk unloaded for long: another may appear
 * elsewhere, and the old one vanishes if it is loaded again).
 */
public class UniqueState extends PersistentState {

    /** A day of the game without news of it: its place is free again. */
    public static final long STALE = 24000;

    private static final Type<UniqueState> TYPE = new Type<>(UniqueState::new, (nbt, registries) -> {
        UniqueState s = new UniqueState();
        if (nbt.containsUuid("Current")) {
            s.current = nbt.getUuid("Current");
        }
        s.lastSeen = nbt.getLong("LastSeen");
        return s;
    }, null);

    @Nullable
    private UUID current;
    private long lastSeen;

    /** The place of a boss (who: its short name, "sogiita"). */
    public static UniqueState get(MinecraftServer server, String who) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "academy_" + who);
    }

    public static long now(MinecraftServer server) {
        return server.getOverworld().getTime();
    }

    /** Nobody holds the place, or it hasn't been seen for a day of the game. */
    public boolean isFree(long now) {
        return current == null || now - lastSeen > STALE || now < lastSeen;
    }

    public boolean isMine(UUID id) {
        return id.equals(current);
    }

    public void claim(UUID id, long now) {
        if (!id.equals(current) || now - lastSeen >= 200) {
            markDirty();
        }
        current = id;
        lastSeen = now;
    }

    public void release(UUID id) {
        if (id.equals(current)) {
            current = null;
            markDirty();
        }
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        if (current != null) {
            nbt.putUuid("Current", current);
        }
        nbt.putLong("LastSeen", lastSeen);
        return nbt;
    }

}
