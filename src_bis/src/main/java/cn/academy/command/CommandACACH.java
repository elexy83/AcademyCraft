package cn.academy.command;

import cn.academy.advancements.ACAdvancements;
import cn.academy.util.ACCommand;
import cn.lambdalib2.util.PlayerUtils;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;

/**
 * @author EAirPeter
 */
public class CommandACACH extends ACCommand {

    /** FMLServerStartingEvent callback of the original. */
    public static void serverInit(com.mojang.brigadier.CommandDispatcher<ServerCommandSource> dispatcher) {
        new CommandACACH().register(dispatcher);
    }

    public CommandACACH() {
        super("acach");
    }

    @Override
    public void execute(MinecraftServer server, ServerCommandSource sender, String[] args) {
        // /acach ACHIEVEMENT_NAME [PLAYER_NAME]
        String nAch = null;
        String nPlayer = null;
        if (args.length > 0)
            nAch = args[0];
        if (nAch == null) {
            PlayerUtils.sendChat(sender, "Usage: /acach ACHIEVEMENT_NAME [PLAYER_NAME]");
            return;
        }
        if (args.length > 1)
            nPlayer = args[1];
        if (nPlayer == null)
            nPlayer = sender.getName();
        PlayerEntity player = server.getPlayerManager().getPlayer(nPlayer);
        if (player == null) {
            PlayerUtils.sendChat(sender, locNoPlayer());
            return;
        }
        if (ACAdvancements.trigger(player, nAch))
            PlayerUtils.sendChat(sender, locSuccessful());
        else
            PlayerUtils.sendChat(sender, "No such achievement found");
    }
}
