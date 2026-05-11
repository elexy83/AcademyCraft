package cn.academy.item;

import cn.academy.ability.develop.DeveloperType;
import cn.academy.block.screen.DeveloperScreenHandler;
import cn.academy.energy.api.block.ImagEnergyItem;
import cn.academy.util.ItemNbtHelper;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Portable Ability Developer item.
 * Literal port of 1.12.2 behavior.
 */
public class ItemDeveloper extends Item implements ImagEnergyItem, ExtendedScreenHandlerFactory<BlockPos> {

    public static final DeveloperType TYPE = DeveloperType.PORTABLE;

    public ItemDeveloper() {
        super(new Item.Settings().maxCount(1));
    }

    public void afterRegistry() {}

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (!world.isClient && user instanceof ServerPlayerEntity sp) {
            sp.openHandledScreen(this);
        }
        return TypedActionResult.success(user.getStackInHand(hand));
    }

    @Override
    public BlockPos getScreenOpeningData(ServerPlayerEntity player) {
        // We use player pos as a dummy pos for the portable version.
        // The handler will attempt to get a TileEntity there, fail (null), 
        // which correctly triggers the portable mode logic.
        return player.getBlockPos();
    }

    @Override
    public Text getDisplayName() {
        return Text.translatable("item.academy.developer_portable");
    }

    @Nullable
    @Override
    public ScreenHandler createMenu(int syncId, PlayerInventory playerInventory, PlayerEntity player) {
        return new DeveloperScreenHandler(syncId, playerInventory, null);
    }

    // ---- ImagEnergyItem ----
    @Override public double getMaxEnergy() { return 10000; }
    @Override public double getBandwidth() { return 100; }
    @Override public double getEnergy(ItemStack stack) {
        NbtCompound tag = ItemNbtHelper.getOrNull(stack);
        return tag != null ? tag.getDouble("energy") : 0;
    }
    @Override public void setEnergy(ItemStack stack, double value) {
        NbtCompound tag = ItemNbtHelper.getOrCreate(stack);
        tag.putDouble("energy", value);
        ItemNbtHelper.set(stack, tag);
    }
}
