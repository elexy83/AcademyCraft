package cn.academy.assembly;

import cn.lambdalib2.datapart.DataPart;
import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.RegDataPart;
import cn.lambdalib2.s11n.SerializeIncluded;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Identifier;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The plans a player knows (not part of the original mod, see ASSEMBLY_UNIT.md): what any Precision Assembly Unit can make for
 * him, forever. A plan is named after the item it makes. The server owns it; it is saved, and stays after his death.
 */
@RegDataPart(value = PlayerEntity.class)
public class AssemblyData extends DataPart<PlayerEntity> {

    /** The ids of what he can make, with a space between them. */
    @SerializeIncluded
    public String known = "";

    private String read = "";
    private Set<String> plans = Set.of();

    public AssemblyData() {
        setNBTStorage();
        setClientNeedSync();
    }

    @Override
    protected boolean acceptsClientSync() {
        return false;   // only the server changes it
    }

    public static AssemblyData get(PlayerEntity player) {
        return EntityData.get(player).getPart(AssemblyData.class);
    }

    /** Whether he learned the plan of an item. */
    public boolean knows(Identifier object) {
        if (!known.equals(read)) {
            read = known;
            plans = Arrays.stream(known.split(" ")).filter(s -> !s.isEmpty()).collect(Collectors.toUnmodifiableSet());
        }
        return plans.contains(object.toString());
    }

    /** Whether the machine makes it for him (in creative mode, everything). */
    public static boolean canMake(PlayerEntity player, AssemblyRecipe recipe) {
        return !recipe.needsPlan() || player.isCreative() || get(player).knows(recipe.object());
    }

    /** Server: he learns the plans of these items. Returns whether one of them was new. */
    public boolean learn(Collection<Identifier> objects) {
        Set<String> all = new LinkedHashSet<>(Arrays.asList(known.split(" ")));
        all.remove("");
        boolean some = false;
        for (Identifier id : objects) {
            some |= all.add(id.toString());
        }
        if (some) {
            known = String.join(" ", all);
            sync();
        }
        return some;
    }

    /** Server: he forgets all of them. */
    public void forget() {
        known = "";
        sync();
    }

    @Override
    public void toNBT(NbtCompound tag) {
        tag.putString("plans", known);
    }

    @Override
    public void fromNBT(NbtCompound tag) {
        known = tag.getString("plans");
    }

}
