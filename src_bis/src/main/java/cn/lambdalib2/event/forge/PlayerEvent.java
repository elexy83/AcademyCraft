package cn.lambdalib2.event.forge;

import net.minecraft.item.ItemStack;
import net.minecraft.inventory.Inventory;
import net.minecraft.entity.ItemEntity;
import cn.lambdalib2.event.Event;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Port of Forge's PlayerEvent (entity event) and FML's gameevent.PlayerEvent family (PlayerLoggedInEvent...).
 */
public class PlayerEvent extends LivingEvent {
    private final PlayerEntity entityPlayer;

    public PlayerEvent(PlayerEntity player) {
        super(player);
        entityPlayer = player;
    }

    public PlayerEntity getEntityPlayer() {
        return entityPlayer;
    }

    /** FML PlayerEvent.PlayerLoggedInEvent (server side). */
    public static class PlayerLoggedInEvent extends Event {
        public final PlayerEntity player;

        public PlayerLoggedInEvent(PlayerEntity player) {
            this.player = player;
        }
    }

    /** FML PlayerEvent.PlayerLoggedOutEvent (server side). */
    public static class PlayerLoggedOutEvent extends Event {
        public final PlayerEntity player;

        public PlayerLoggedOutEvent(PlayerEntity player) {
            this.player = player;
        }
    }

    /**
     * FML PlayerEvent.ItemPickupEvent: a player picked up (part of) an item entity, server side.
     * Posted by ItemEntityMixin. {@link #getStack()} is the picked up part.
     */
    public static class ItemPickupEvent extends Event {
        public final PlayerEntity player;
        private final ItemStack stack;
        private final ItemEntity originalEntity;

        public ItemPickupEvent(PlayerEntity player, ItemEntity entPickedUp, ItemStack stack) {
            this.player = player;
            this.originalEntity = entPickedUp;
            this.stack = stack;
        }

        public ItemStack getStack() {
            return stack;
        }

        public ItemEntity getOriginalEntity() {
            return originalEntity;
        }
    }

    /** FML PlayerEvent.ItemCraftedEvent: a player took a crafting result (both sides). Posted by CraftingResultSlotMixin. */
    public static class ItemCraftedEvent extends Event {
        public final PlayerEntity player;
        public final ItemStack crafting;
        public final Inventory craftMatrix;

        public ItemCraftedEvent(PlayerEntity player, ItemStack crafted, Inventory craftMatrix) {
            this.player = player;
            this.crafting = crafted;
            this.craftMatrix = craftMatrix;
        }
    }

    /** FML PlayerEvent.ItemSmeltedEvent: a player took a furnace result (both sides). Posted by FurnaceOutputSlotMixin. */
    public static class ItemSmeltedEvent extends Event {
        public final PlayerEntity player;
        public final ItemStack smelting;

        public ItemSmeltedEvent(PlayerEntity player, ItemStack crafted) {
            this.player = player;
            this.smelting = crafted;
        }
    }
}
