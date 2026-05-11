package cn.academy.command;

import cn.academy.datapart.PresetData;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public class ACCommand {

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(literal("ac")
                .then(literal("preset")
                    .then(literal("assign")
                        .then(argument("preset", IntegerArgumentType.integer(0, 3))
                            .then(argument("slot", IntegerArgumentType.integer(0, 3))
                                .then(argument("skill", IntegerArgumentType.integer(-1, 20))
                                    .executes(context -> {
                                        int pIdx = IntegerArgumentType.getInteger(context, "preset");
                                        int sIdx = IntegerArgumentType.getInteger(context, "slot");
                                        int skillId = IntegerArgumentType.getInteger(context, "skill");
                                        
                                        var player = context.getSource().getPlayer();
                                        if (player != null) {
                                            PresetData data = PresetData.get(player);
                                            data.setSlot(pIdx, sIdx, skillId);
                                            data.syncToClient(player);
                                            context.getSource().sendFeedback(() -> Text.literal("Assigned skill " + skillId + " to Preset " + (pIdx+1) + " Slot " + (sIdx+1)), false);
                                        }
                                        return 1;
                                    })
                                )
                            )
                        )
                    )
                )
            );
        });
    }
}
