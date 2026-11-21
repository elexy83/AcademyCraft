package cn.lambdalib2.registry.mc.gui;

import cn.lambdalib2.util.Debug;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Client half of {@link GuiHandlerBase}: the client builds the screen (getClientContainer) when the server opens the
 * screen handler, and HandledScreens hands that screen to Minecraft.
 */
final class GuiHandlerBaseClient {

    private GuiHandlerBaseClient() {}

    private static final Map<ScreenHandler, HandledScreen<?>> pendingScreens = new IdentityHashMap<>();

    static ScreenHandler createClientHandler(GuiHandlerBase handler, int syncId, PlayerInventory inv, BlockPos pos) {
        PlayerEntity player = inv.player;
        Object gui = GuiHandlerBase.withOpening(handler.type, syncId,
                () -> handler.getClientContainer(player, player.getWorld(), pos.getX(), pos.getY(), pos.getZ()));
        if (gui instanceof HandledScreen<?> screen) {
            pendingScreens.put(screen.getScreenHandler(), screen);
            return screen.getScreenHandler();
        }
        // FML displayed nothing when the client gui was null; 1.21 needs a screen: an empty one that closes itself
        Debug.error("No client GUI for " + handler.type + " at " + pos);
        return GuiHandlerBase.withOpening(handler.type, syncId, Empty::new);
    }

    /** Registers the screen provider of every gui handler (client initialization). */
    static void registerScreens(GuiHandlerBase handler) {
        HandledScreens.register(handler.type, (ScreenHandler h, PlayerInventory inv, Text title) -> {
            HandledScreen<?> screen = pendingScreens.remove(h);
            return screen != null ? castScreen(screen) : new EmptyScreen(h, inv);
        });
    }

    @SuppressWarnings("unchecked")
    private static <T extends ScreenHandler> HandledScreen<T> castScreen(HandledScreen<?> screen) {
        return (HandledScreen<T>) screen;
    }

    private static class Empty extends ScreenHandler {
        Empty() {
            super(GuiHandlerBase.openingType(), GuiHandlerBase.openingSyncId());
        }

        @Override
        public ItemStack quickMove(PlayerEntity player, int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean canUse(PlayerEntity player) {
            return true;
        }
    }

    private static class EmptyScreen extends HandledScreen<ScreenHandler> {
        EmptyScreen(ScreenHandler handler, PlayerInventory inv) {
            super(handler, inv, Text.empty());
        }

        @Override
        protected void init() {
            super.init();
            close();
        }

        @Override
        protected void drawBackground(net.minecraft.client.gui.DrawContext context, float delta, int mouseX, int mouseY) {
        }
    }
}
