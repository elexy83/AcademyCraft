package cn.academy.util;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: the 1.12 CommandBase is emulated over Brigadier. The command takes its arguments as one greedy string, split
 * on spaces like 1.12's CommandHandler did, and {@link #execute(MinecraftServer, ServerCommandSource, String[])}
 * keeps the 1.12 logic. CommandBase's default permission level (4) is required.
 */
public abstract class ACCommand {

    final String commandName;
    protected String localName;

    public ACCommand(String name) {
        localName = commandName = name;
    }

    public String locInvalid() {
        return "ac.command.invalid";
    }

    public String locSuccessful() {
        return "ac.command.successful";
    }

    public String locNotLearned() {
        return "ac.command.notlearned";
    }

    public String locNoPlayer() {
        return "ac.command.noplayer";
    }

    public String getName() {
        return commandName;
    }

    public String getUsage(ServerCommandSource ics) {
        return getLoc("usage");
    }

    protected String getLoc(String s) {
        return "ac.command." + localName + "." + s;
    }

    /** ICommand#execute of 1.12. */
    public abstract void execute(MinecraftServer server, ServerCommandSource sender, String[] args)
            throws CommandSyntaxException;

    /** CommandBase#getRequiredPermissionLevel */
    public int getRequiredPermissionLevel() {
        return 4;
    }

    /** FMLServerStartingEvent#registerServerCommand of 1.12. */
    public void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal(commandName)
                .requires(source -> source.hasPermissionLevel(getRequiredPermissionLevel()))
                .executes(ctx -> run(ctx.getSource(), ""))
                .then(CommandManager.argument("args", StringArgumentType.greedyString())
                        .executes(ctx -> run(ctx.getSource(), StringArgumentType.getString(ctx, "args")))));
    }

    private int run(ServerCommandSource source, String rawArgs) throws CommandSyntaxException {
        // CommandHandler#executeCommand: rawCommand.split(" ") without the command name
        String[] args = rawArgs.isEmpty() ? new String[0] : rawArgs.split(" ");
        execute(source.getServer(), source, args);
        return 1;
    }
}
