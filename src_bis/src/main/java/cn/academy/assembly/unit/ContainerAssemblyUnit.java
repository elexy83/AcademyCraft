package cn.academy.assembly.unit;

import cn.academy.assembly.AssemblyContent;
import cn.academy.assembly.AssemblyData;
import cn.academy.assembly.AssemblyRecipe;
import cn.academy.assembly.AssemblyRecipe.Part;
import cn.academy.assembly.ItemPlan;
import cn.academy.block.container.SlotIFItem;
import cn.academy.block.container.TechUIContainer;
import cn.academy.support.EnergyItemHelper;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.Ingredient;
import net.minecraft.screen.slot.Slot;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The container of the Precision Assembly Unit's screen: its reserve, its battery, its table; and what its screen asks for
 * (a button of the vanilla screens: the number of the recipe). The ingredients come from the reserve, from the table, then from
 * the player's inventory.
 */
public class ContainerAssemblyUnit extends TechUIContainer<TileAssemblyUnit> {

    /** Where its slots are on the screen. */
    public static final int RESERVE_X = 6, RESERVE_Y = 13, BATTERY_X = 38, TABLE_X = 132, LOWER_Y = 61;

    public ContainerAssemblyUnit(PlayerEntity player, TileAssemblyUnit tile) {
        super(player, tile);
        for (int i = 0; i < TileAssemblyUnit.RESERVE; ++i) {
            addSlot(new Slot(tile, i, RESERVE_X + i % 9 * 18, RESERVE_Y + i / 9 * 18));
        }
        addSlot(new SlotIFItem(tile, TileAssemblyUnit.BATTERY, BATTERY_X, LOWER_Y));
        addSlot(new Slot(tile, TileAssemblyUnit.OUTPUT, TABLE_X, LOWER_Y) {
            @Override
            public boolean canInsert(ItemStack stack) {
                return false;
            }

            @Override
            public void markDirty() {
                super.markDirty();
                tile.sync();   // it isn't on the table anymore
            }
        });
        mapPlayerInventory();

        int n = TileAssemblyUnit.RESERVE + 2;
        SlotGroup inventory = gRange(n, n + 36);
        addTransferRule(gRange(0, n), inventory);
        addTransferRule(inventory, EnergyItemHelper::isSupported, gSlots(TileAssemblyUnit.BATTERY));
        addTransferRule(inventory, gRange(0, TileAssemblyUnit.RESERVE));
    }

    // ---- The ingredients (both sides)

    /** Everything it can take: what is in its reserve, on its table, in the player's inventory (nothing enchanted there). */
    private List<ItemStack> sources() {
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < TileAssemblyUnit.RESERVE; ++i) {
            l.add(tile.getStack(i));
        }
        l.add(tile.getStack(TileAssemblyUnit.OUTPUT));
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < PlayerInventory.MAIN_SIZE; ++i) {
            ItemStack s = inv.getStack(i);
            l.add(s.hasEnchantments() ? ItemStack.EMPTY : s);
        }
        return l;
    }

    /** How many of an ingredient it can take. */
    public int count(Ingredient ingredient) {
        int n = 0;
        for (ItemStack s : sources()) {
            if (!s.isEmpty() && ingredient.test(s)) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** How many of each source it would take (null: something is missing). */
    @Nullable
    private static int[] plan(List<ItemStack> sources, List<Part> parts) {
        int[] taken = new int[sources.size()];
        for (Part p : parts) {
            int need = p.count();
            for (int pass = 0; pass < 2 && need > 0; ++pass) {   // the plain ones first (a full matter unit after the empty ones)
                for (int i = 0; i < taken.length && need > 0; ++i) {
                    ItemStack s = sources.get(i);
                    int n = Math.min(need, s.getCount() - taken[i]);
                    if (n > 0 && s.getComponentChanges().isEmpty() == (pass == 0) && p.ingredient().test(s)) {
                        taken[i] += n;
                        need -= n;
                    }
                }
            }
            if (need > 0) {
                return null;
            }
        }
        return taken;
    }

    /** What its screen asks for: an object, or the plan of one (for somebody else). */
    public static List<Part> parts(AssemblyRecipe r, boolean copy) {
        return copy ? AssemblyContent.copyParts() : r.parts();
    }

    /** What prevents it (the end of a translation key), null if it can begin. */
    @Nullable
    public String refusal(AssemblyRecipe r, boolean copy) {
        return !AssemblyData.canMake(player, r) ? "no_plan" : tile.queued() >= TileAssemblyUnit.QUEUE ? "full" :
                !player.isCreative() && plan(sources(), parts(r, copy)) == null ? "missing" : null;
    }

    /** The number of a button. */
    public static int button(int recipe, boolean copy) {
        return recipe * 2 + (copy ? 1 : 0);
    }

    @Override
    public boolean onButtonClick(PlayerEntity who, int id) {
        List<AssemblyRecipe> all = AssemblyRecipe.all(who.getWorld());
        boolean copy = (id & 1) != 0;
        if (id < 0 || id / 2 >= all.size() || !tile.isOrigin()) {
            return false;
        }
        AssemblyRecipe r = all.get(id / 2);
        if (copy && !r.needsPlan() || refusal(r, copy) != null) {
            return false;
        }
        if (who.getWorld().isClient) {
            return true;
        }
        List<Part> parts = parts(r, copy);
        List<ItemStack> taken = new ArrayList<>();
        boolean free = who.isCreative();
        if (free) {
            for (Part p : parts) {
                taken.add(p.example(0));
            }
        } else {
            List<ItemStack> sources = sources();
            int[] plan = plan(sources, parts);
            for (int i = 0; i < plan.length; ++i) {
                if (plan[i] > 0) {
                    add(taken, sources.get(i).split(plan[i]));
                }
            }
            who.getInventory().markDirty();
        }
        ItemStack making = copy ? ItemPlan.of(r.object()) : r.result().copy();
        tile.order(new TileAssemblyUnit.Job(making, taken, copy ? AssemblyContent.COPY_ENERGY : r.energy(),
                copy ? AssemblyContent.COPY_TIME : r.time(), free));
        return true;
    }

    private static void add(List<ItemStack> to, ItemStack s) {
        for (ItemStack t : to) {
            if (ItemStack.areItemsAndComponentsEqual(s, t) && s.getCount() + t.getCount() <= t.getMaxCount()) {
                t.increment(s.getCount());
                return;
            }
        }
        to.add(s);
    }

}
