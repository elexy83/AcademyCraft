package cn.academy.support.client;

import cn.academy.core.client.ui.WirelessPage;
import cn.lambdalib2.cgui.CGuiScreen;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;

/**
 * BlockConverterBase#displayGui of the original (client only): a non pausing screen with the wireless user page.
 */
public final class ConverterGui {

    private ConverterGui() {}

    public static void display(BlockEntity te) {
        CGuiScreen screen = new CGuiScreen() {
            @Override
            public boolean shouldPause() {
                return false;
            }
        };
        screen.getGui().addWidget(WirelessPage.userPage(te).window());
        MinecraftClient.getInstance().setScreen(screen);
    }

}
