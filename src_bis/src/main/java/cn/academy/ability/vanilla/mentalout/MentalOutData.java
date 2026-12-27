package cn.academy.ability.vanilla.mentalout;

import cn.lambdalib2.datapart.DataPart;
import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.RegDataPart;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Mental Out data of a player (server side, saved with him): the guards of Queen's Guard, so that the guard limit
 * also counts the guards that are not loaded. Not part of the original mod.
 */
@RegDataPart(value = PlayerEntity.class)
public class MentalOutData extends DataPart<PlayerEntity> {

    public static MentalOutData get(PlayerEntity player) {
        return EntityData.get(player).getPart(MentalOutData.class);
    }

    private final Set<UUID> guards = new LinkedHashSet<>();
    /** Where each guard was last seen: its world and chunk (a guard missing from its loaded chunk is gone). */
    private final Map<UUID, Spot> spots = new HashMap<>();

    public record Spot(Identifier world, long chunk) {}

    /** Exterior, the brain vat linked to the player (his vat: a new one placed while it exists belongs to nobody). */
    @Nullable
    private Identifier vatWorld;
    @Nullable
    private BlockPos vatPos;

    public MentalOutData() {
        setNBTStorage();
    }

    /** The (mutable) set of the player's guards. */
    public Set<UUID> guards() {
        return guards;
    }

    @Nullable
    public Spot spot(UUID guard) {
        return spots.get(guard);
    }

    public void setSpot(UUID guard, World world, long chunk) {
        spots.put(guard, new Spot(world.getRegistryKey().getValue(), chunk));
    }

    /** Forgets the places of the entities that are no longer guards. */
    public void pruneSpots() {
        spots.keySet().retainAll(guards);
    }

    public void linkVat(World world, BlockPos pos) {
        vatWorld = world.getRegistryKey().getValue();
        vatPos = pos.toImmutable();
    }

    public void unlinkVat(World world, BlockPos pos) {
        if (pos.equals(vatPos) && world.getRegistryKey().getValue().equals(vatWorld)) {
            vatWorld = null;
            vatPos = null;
        }
    }

    @Nullable
    public Identifier vatWorld() {
        return vatWorld;
    }

    @Nullable
    public BlockPos vatPos() {
        return vatPos;
    }

    @Override
    public void toNBT(NbtCompound tag) {
        NbtList list = new NbtList();
        NbtList spotList = new NbtList();
        for (UUID id : guards) {
            list.add(NbtHelper.fromUuid(id));
            Spot s = spots.get(id);
            if (s != null) {
                NbtCompound e = new NbtCompound();
                e.putUuid("Id", id);
                e.putString("World", s.world().toString());
                e.putLong("Chunk", s.chunk());
                spotList.add(e);
            }
        }
        tag.put("Guards", list);
        tag.put("GuardSpots", spotList);
        if (vatWorld != null && vatPos != null) {
            tag.putString("VatWorld", vatWorld.toString());
            tag.putLong("VatPos", vatPos.asLong());
        }
    }

    @Override
    public void fromNBT(NbtCompound tag) {
        guards.clear();
        for (NbtElement e : tag.getList("Guards", NbtElement.INT_ARRAY_TYPE)) {
            guards.add(NbtHelper.toUuid(e));
        }
        spots.clear();
        for (NbtElement e : tag.getList("GuardSpots", NbtElement.COMPOUND_TYPE)) {
            NbtCompound c = (NbtCompound) e;
            Identifier world = Identifier.tryParse(c.getString("World"));
            if (c.containsUuid("Id") && world != null) {
                spots.put(c.getUuid("Id"), new Spot(world, c.getLong("Chunk")));
            }
        }
        vatWorld = tag.contains("VatWorld") ? Identifier.tryParse(tag.getString("VatWorld")) : null;
        vatPos = tag.contains("VatPos") ? BlockPos.fromLong(tag.getLong("VatPos")) : null;
    }

}
