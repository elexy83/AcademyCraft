package cn.academy.item;

import cn.academy.energy.api.WirelessHelper;
import cn.academy.energy.api.block.IWirelessGenerator;
import cn.academy.energy.api.block.IWirelessMatrix;
import cn.academy.energy.api.block.IWirelessNode;
import cn.academy.energy.api.block.IWirelessReceiver;
import cn.academy.energy.api.block.IWirelessUser;
import cn.academy.energy.impl.WiWorldData;
import cn.academy.energy.impl.WirelessNet;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import cn.academy.util.ItemNbtHelper;

public class FrequencyTransmitterItem extends Item {

    public FrequencyTransmitterItem() {
        super(new Item.Settings().maxCount(1));
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        World world = context.getWorld();
        if (world.isClient) return ActionResult.SUCCESS;

        BlockPos pos = context.getBlockPos();
        BlockEntity be = world.getBlockEntity(pos);
        PlayerEntity player = context.getPlayer();
        if (player == null) return ActionResult.FAIL;

        ItemStack stack = context.getStack();
        NbtCompound nbt = ItemNbtHelper.getOrCreate(stack);

        if (be instanceof IWirelessNode node) {
            // Select node
            nbt.putLong("selectedNode", pos.asLong());
            ItemNbtHelper.set(stack, nbt);
            player.sendMessage(Text.literal("Selected Node at " + pos.toShortString()), true);
            return ActionResult.SUCCESS;
        }

        if (be instanceof IWirelessUser user) {
            if (!nbt.contains("selectedNode")) {
                player.sendMessage(Text.literal("Select a Node first!"), true);
                return ActionResult.FAIL;
            }

            BlockPos nodePos = BlockPos.fromLong(nbt.getLong("selectedNode"));
            BlockEntity nodeBe = world.getBlockEntity(nodePos);
            if (nodeBe instanceof IWirelessNode node) {
                WirelessHelper.linkDeviceToNode(user, node);
                player.sendMessage(Text.literal("Linked " + be.getClass().getSimpleName() + " to Node at " + nodePos.toShortString()), true);
                return ActionResult.SUCCESS;
            } else {
                player.sendMessage(Text.literal("Selected Node is no longer valid!"), true);
                nbt.remove("selectedNode");
                ItemNbtHelper.set(stack, nbt);
            }
        }

        if (be instanceof IWirelessMatrix matrix) {
            // Logic for matrix SSID/PWD could go here
            player.sendMessage(Text.literal("Matrix SSID: " + matrix.getSsid()), true);
        }

        return ActionResult.PASS;
    }
}
