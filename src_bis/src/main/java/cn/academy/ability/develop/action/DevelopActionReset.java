package cn.academy.ability.develop.action;

import cn.academy.ACItems;
import cn.academy.ability.Category;
import cn.academy.datapart.AbilityData;
import cn.academy.ability.develop.DeveloperType;
import cn.academy.ability.develop.IDeveloper;
import cn.academy.event.ability.TransformCategoryEvent;
import cn.academy.item.ItemInductionFactor;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import cn.lambdalib2.event.MinecraftForge;

import java.util.Optional;

public class DevelopActionReset implements IDevelopAction {

    public static boolean canReset(PlayerEntity player, IDeveloper developer) {
        AbilityData data = AbilityData.get(player);
        ItemStack equip = player.getMainHandStack();
        Optional<ItemStack> factor = getFactor(player);

        int level = data.getLevel();

        return level >= 3 &&
                developer.getDeveloperType() == DeveloperType.ADVANCED &&
                !equip.isEmpty() && equip.getItem() == ACItems.magnetic_coil &&
                factor.isPresent() && ItemInductionFactor.getCategory(factor.get()) != data.getCategory();
    }

    static Optional<ItemStack> getFactor(PlayerEntity player) {
        Category playerCategory = AbilityData.get(player).getCategoryNullable();
        return player.getInventory().main.parallelStream()
                .filter(stack -> (!stack.isEmpty()) && stack.getItem() instanceof ItemInductionFactor)
                .filter(stack -> ItemInductionFactor.getCategory(stack) != playerCategory)
                .findAny();
    }

    @Override
    public int getStimulations(PlayerEntity player) {
        AbilityData data = AbilityData.get(player);
        return data.getLevel() * 10;
    }

    @Override
    public boolean validate(PlayerEntity player, IDeveloper developer) {
        return canReset(player, developer);
    }

    @Override
    public void onLearned(PlayerEntity player) {
        AbilityData data = AbilityData.get(player);

        ItemStack factor = getFactor(player).get();

        Category newCat = ItemInductionFactor.getCategory(factor);

        int prevLevel = data.getLevel() - 1;
        if(!MinecraftForge.EVENT_BUS.post(new TransformCategoryEvent(player, newCat, prevLevel)))
        {
            data.setCategory(newCat);
            data.setLevel(prevLevel);

            player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);

            int factorIdx = player.getInventory().main.indexOf(factor);
            player.getInventory().main.set(factorIdx, ItemStack.EMPTY);
        }
    }
}