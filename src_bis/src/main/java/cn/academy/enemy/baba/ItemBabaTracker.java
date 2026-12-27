package cn.academy.enemy.baba;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * The tracker carried by some wild Great Danes (not part of the original mod): it gives the coordinates of one hideout
 * of Baba Yoshio, the nearest one no other tracker led to when it was found. They never change: another hideout needs
 * another tracker.
 */
public class ItemBabaTracker extends Item {

    public ItemBabaTracker() {
        super(new Item.Settings().maxCount(1));
    }

    /** A tracker leading to the nearest hideout no tracker led to yet (empty if none within 1600 blocks). */
    public static ItemStack create(ServerWorld world, BlockPos from) {
        BlockPos pos = world.locateStructure(BabaContent.HIDEOUTS, from, 100, true);
        if (pos == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(BabaContent.TRACKER);
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, stack, nbt -> {
            nbt.putInt("HideoutX", pos.getX());
            nbt.putInt("HideoutZ", pos.getZ());
        });
        return stack;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        NbtCompound nbt = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
        if (nbt.contains("HideoutX")) {
            tooltip.add(Text.translatable("item.ac_baba_tracker.target", nbt.getInt("HideoutX"), nbt.getInt("HideoutZ"))
                    .formatted(Formatting.GOLD));
        } else {
            tooltip.add(Text.translatable("item.ac_baba_tracker.none").formatted(Formatting.DARK_GRAY));
        }
        tooltip.add(Text.translatable("item.ac_baba_tracker.desc").formatted(Formatting.GRAY));
    }

}
