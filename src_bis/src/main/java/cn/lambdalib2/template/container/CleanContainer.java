package cn.lambdalib2.template.container;

import com.google.common.primitives.Ints;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.Slot;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Port of LambdaLib2 CleanContainer: a ScreenHandler with declarative shift-click transfer rules.
 */
public abstract class CleanContainer extends ScreenHandler {

    protected CleanContainer(@Nullable ScreenHandlerType<?> type, int syncId) {
        super(type, syncId);
    }

    public static SlotGroup gSlots(int... slots) {
        return new SlotGroup(slots);
    }

    public static SlotGroup gRange(int from, int toExclusive) {
        return new SlotGroup(from, toExclusive);
    }

    public static SlotGroup gCombine(SlotGroup... groups) {
        Set<Integer> collector = new HashSet<>();
        for (SlotGroup g : groups) {
            for (int i : g.slots) {
                collector.add(i);
            }
        }
        return new SlotGroup(Ints.toArray(collector));
    }

    private List<Rule> rules = new ArrayList<>();

    public void addTransferRule(SlotGroup fromSlots, Predicate<ItemStack> inPredicate, SlotGroup toSlots) {
        Rule rule = new Rule();
        rule.from = fromSlots;
        rule.pred = inPredicate;
        rule.to = toSlots;
        rules.add(rule);
    }

    public void addTransferRule(SlotGroup from, SlotGroup to) {
        addTransferRule(from, s -> true, to);
    }

    /** transferStackInSlot of 1.12 */
    @Override
    public final ItemStack quickMove(PlayerEntity player, int slotID) {
        final Slot slot = getSlot(slotID);
        if (slot.hasStack()) {
            final ItemStack slotStack = slot.getStack();
            final ItemStack stackCopy = slotStack.copy();
            boolean slotChanged = false;

            for (Rule rule : rules) {
                if (rule.from.accepts(slotID) && rule.pred.test(slotStack)) {
                    for (int toSlot : rule.to.slots) {
                        if (slotStack.getCount() <= 0)
                            break;
                        slotChanged |= tryMerge(slotStack, toSlot);
                    }
                    break;
                }
            }

            if (slotStack.getCount() == 0) {
                slot.setStack(ItemStack.EMPTY);
            } else if (slotChanged) {
                slot.markDirty();
            }

            return slotChanged ? stackCopy : ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
    }

    private boolean tryMerge(ItemStack stackToMerge, int idx) {
        Slot slot = this.slots.get(idx);
        ItemStack stack = slot.getStack();
        if (stack.isEmpty() && slot.canInsert(stackToMerge)) {
            stack = stackToMerge.copy();
            stack.setCount(1);
            stackToMerge.setCount(stackToMerge.getCount() - 1);
            slot.setStack(stack);
            slot.markDirty();
        }

        // (1.12: same item, same damage if it has subtypes, equal tags) -> same item and components
        if (!stack.isEmpty() && ItemStack.areItemsAndComponentsEqual(stackToMerge, stack)) {
            int ideal = stack.getCount() + stackToMerge.getCount();
            int max = Math.min(stackToMerge.getMaxCount(), slot.getMaxItemCount());
            if (ideal <= max) {
                stackToMerge.setCount(0);
                stack.setCount(ideal);
                slot.markDirty();
                return true;
            } else if (stack.getCount() < max) {
                stackToMerge.decrement(max - stack.getCount());
                stack.setCount(max);
                slot.markDirty();
                return true;
            }
        }

        return false;
    }

    protected static class SlotGroup {
        final int[] slots;

        private SlotGroup(int[] slots) {
            this.slots = slots;
        }

        private SlotGroup(int from, int toExclusive) {
            this.slots = new int[toExclusive - from];
            for (int i = from; i < toExclusive; ++i) {
                slots[i - from] = i;
            }
        }

        private boolean accepts(int slot) {
            for (int i : slots) {
                if (i == slot) return true;
            }
            return false;
        }
    }

    private class Rule {
        SlotGroup from, to;
        Predicate<ItemStack> pred;
    }

}
