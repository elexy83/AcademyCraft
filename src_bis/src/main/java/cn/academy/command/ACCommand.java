package cn.academy.command;

import cn.academy.ability.Category;
import cn.academy.ability.CategoryManager;
import cn.academy.datapart.AbilityData;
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
                .then(literal("cat")
                    .then(argument("category", IntegerArgumentType.integer(0, 10))
                        .executes(context -> {
                            int catId = IntegerArgumentType.getInteger(context, "category");
                            var player = context.getSource().getPlayer();
                            if (player != null) {
                                Category cat = CategoryManager.INSTANCE.getCategory(catId);
                                if (cat != null) {
                                    AbilityData data = AbilityData.get(player);
                                    data.setCategory(player, cat);
                                    context.getSource().sendFeedback(() -> Text.literal("Set category to " + cat.getName()), false);
                                } else {
                                    context.getSource().sendFeedback(() -> Text.literal("Category not found."), false);
                                }
                            }
                            return 1;
                        })
                    )
                )
                .then(literal("level")
                    .then(argument("level", IntegerArgumentType.integer(1, 5))
                        .executes(context -> {
                            int lvl = IntegerArgumentType.getInteger(context, "level");
                            var player = context.getSource().getPlayer();
                            if (player != null) {
                                AbilityData data = AbilityData.get(player);
                                data.setLevel(player, lvl);
                                context.getSource().sendFeedback(() -> Text.literal("Set level to " + lvl), false);
                            }
                            return 1;
                        })
                    )
                )
                .then(literal("learn_all")
                    .executes(context -> {
                        var player = context.getSource().getPlayer();
                        if (player != null) {
                            AbilityData data = AbilityData.get(player);
                            data.learnAllSkills();
                            context.getSource().sendFeedback(() -> Text.literal("Learned all skills for current category."), false);
                        }
                        return 1;
                    })
                )
            );
        });
    }
}
