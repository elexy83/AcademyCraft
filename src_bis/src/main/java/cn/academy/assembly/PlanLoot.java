package cn.academy.assembly;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The plans that the enemies carry (not part of the original mod, see ASSEMBLY_UNIT.md): each recipe says who can have its plan.
 * Nobody leaves a plan that the one who beat him already knows, or already has on him; the blueprint of the Great Dane is apart:
 * Baba Yoshio always leaves it.
 */
public final class PlanLoot {

    private PlanLoot() {}

    /**
     * An enemy is beaten: perhaps it leaves a plan.
     *
     * @param beater who beat it (null: no player, it leaves nothing)
     * @param first  the plan it leaves before the others, if he doesn't have it
     */
    public static void drop(LivingEntity enemy, @Nullable PlayerEntity beater, float chance, @Nullable Item first) {
        if (beater == null || enemy.getWorld().isClient || enemy.getRandom().nextFloat() >= chance) {
            return;
        }
        List<Identifier> some = missing(enemy, beater);
        if (!some.isEmpty()) {
            Identifier own = first == null ? null : AssemblyRecipe.object(first);
            enemy.dropStack(ItemPlan.of(own != null && some.contains(own) ? own : some.get(enemy.getRandom().nextInt(some.size()))));
        }
    }

    /** What an enemy can teach to a player: the plans of its kind that he doesn't know and doesn't have on him. */
    static List<Identifier> missing(LivingEntity enemy, PlayerEntity player) {
        Identifier kind = Registries.ENTITY_TYPE.getId(enemy.getType()), dane = ItemPlan.object(new ItemStack(AssemblyContent.DANE_PLAN));
        AssemblyData data = AssemblyData.get(player);
        List<Identifier> l = new ArrayList<>();
        for (AssemblyRecipe r : AssemblyRecipe.all(enemy.getWorld())) {
            if (r.holders().contains(kind) && !r.object().equals(dane) && !data.knows(r.object())) {
                l.add(r.object());
            }
        }
        if (!l.isEmpty()) {
            for (int i = 0; i < player.getInventory().size(); ++i) {
                ItemStack s = player.getInventory().getStack(i);
                l.remove(ItemPlan.object(s));
            }
        }
        return l;
    }

}
