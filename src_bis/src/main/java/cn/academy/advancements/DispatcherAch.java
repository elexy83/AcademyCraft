package cn.academy.advancements;

import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.advancements.triggers.ACTrigger;
import cn.academy.datapart.AbilityData;
import cn.academy.event.ability.LevelChangeEvent;
import cn.academy.event.ability.OverloadEvent;
import cn.academy.event.ability.SkillExpAddedEvent;
import cn.academy.event.ability.SkillLearnEvent;
import cn.academy.event.ability.TransformCategoryEvent;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.PlayerEvent;
import cn.lambdalib2.event.forge.PlayerEvent.ItemCraftedEvent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/**
 * @author EAirPeter
 */
public final class DispatcherAch {

    public static final DispatcherAch INSTANCE = new DispatcherAch();


    //net.minecraftforge.fml.common.gameevent.PlayerEvent.ItemCraftedEvent

    private final HashMap<Item, HashSet<ACTrigger>> hcItemCrafted = new HashMap<>();

    public void rgItemCrafted(Item item, ACTrigger ach) {
        if (hcItemCrafted.containsKey(item))
            hcItemCrafted.get(item).add(ach);
        else {
            HashSet<ACTrigger> set = new HashSet<>();
            set.add(ach);
            hcItemCrafted.put(item, set);
        }
        hcItemCrafted.get(item).add(ach);
    }

    public void urItemCrafted(Item item, ACTrigger ach) {
        HashSet<ACTrigger> set = hcItemCrafted.get(item);
        if (set != null)
            set.remove(ach);
    }

    @SubscribeEvent
    public void onItemCrafted(ItemCraftedEvent event) {
        HashSet<ACTrigger> set = hcItemCrafted.get(event.crafting.getItem());
        if (set != null)
            if (event.player instanceof ServerPlayerEntity)
                for (ACTrigger a : set)
                    ACAdvancements.trigger(event.player, a.getId());
    }


    //cn.academy.event.ability.LevelChangeEvent

    private final HashMap<Category, ACTrigger[]> hcLevelChange = new HashMap<>();

    public void rgLevelChange(int lv, ACTrigger ach) {
        rgLevelChange(VanillaCategories.electromaster, lv, ach);
        rgLevelChange(VanillaCategories.meltdowner, lv, ach);
        rgLevelChange(VanillaCategories.teleporter, lv, ach);
        rgLevelChange(VanillaCategories.vecManip, lv, ach);
    }

    public void rgLevelChange(Category cat, int lv, ACTrigger ach) {
        if (hcLevelChange.containsKey(cat))
            hcLevelChange.get(cat)[lv - 1] = ach;
        else {
            ACTrigger[] arr = new ACTrigger[5];
            arr[lv - 1] = ach;
            hcLevelChange.put(cat, arr);
        }
    }

    public void urLevelChange(Category cat, int lv) {
        ACTrigger[] arr = hcLevelChange.get(cat);
        if (arr != null)
            arr[lv - 1] = null;
    }

    @SubscribeEvent
    public void onLevelChange(LevelChangeEvent event) {
        AbilityData data = AbilityData.get(event.player);
        if (data.hasCategory()) {
            int xlv = data.getLevel() - 1;
            ACTrigger[] arr = hcLevelChange.get(data.getCategory());
            if(event.player instanceof ServerPlayerEntity){
                if (arr != null && xlv >= 0 && arr[xlv] != null)
                    ACAdvancements.trigger(event.player, arr[xlv].ID);
            }
        }
    }

    @SubscribeEvent
    public void onMatterUnitHarvest(cn.academy.event.MatterUnitHarvestEvent event) {
        if(event.player instanceof ServerPlayerEntity)
            ACAdvancements.trigger(event.player, ACAdvancements.getting_phase.ID);
    }


    //cn.academy.event.ability.SkillLearnEvent

    private final HashMap<Skill, ACTrigger> hcSkillLearn = new HashMap<>();

    public void rgSkillLearn(Skill skill, ACTrigger ach) {
        hcSkillLearn.put(skill, ach);
    }

    public void urSkillLearn(Skill skill) {
        hcSkillLearn.remove(skill);
    }

    @SubscribeEvent
    public void onSkillLearn(SkillLearnEvent event) {
        ACTrigger ach = hcSkillLearn.get(event.skill);//CHANGED HERE
        if (ach != null)
            if(event.player instanceof ServerPlayerEntity)
                ach.trigger((ServerPlayerEntity) event.player);
    }

    //net.minecraftforge.fml.common.gameevent.PlayerEvent.ItemPickupEvent

    private final Map<Item, ACTrigger> hcPlayerPickup = new HashMap<>();

    public void rgPlayerPickup(ItemStack stack, ACTrigger ach) {
        hcPlayerPickup.put(stack.getItem(), ach);
    }

    @SubscribeEvent
    public void onPlayerPickup(PlayerEvent.ItemPickupEvent event) {
        ItemStack stack = event.getStack();
        ACTrigger ach = hcPlayerPickup.get(stack.getItem());
        if(ach != null) {
            if(event.player instanceof ServerPlayerEntity)
                ach.trigger((ServerPlayerEntity) event.player);
        }
    }

    @SubscribeEvent
    public void onPlayerTransformCategory(TransformCategoryEvent event)
    {
        ACAdvancements.trigger(event.player, ACAdvancements.convert_category.ID);
    }

    @SubscribeEvent
    public void onPlayerLearnSkill(SkillLearnEvent event)
    {
        ACAdvancements.trigger(event.player, ACAdvancements.ac_learning_skill.ID);
    }

    @SubscribeEvent
    public void onSkillExpAdded(SkillExpAddedEvent event)
    {
        if(event.skill.getSkillExp(AbilityData.get(event.player))>=1.0f)
            ACAdvancements.trigger(event.player, ACAdvancements.ac_exp_full.ID);
    }

    @SubscribeEvent
    public void onPlayerOverload(OverloadEvent event)
    {
        ACAdvancements.trigger(event.player, ACAdvancements.ac_overload.ID);
    }

    //Init

    private DispatcherAch() {
        MinecraftForge.EVENT_BUS.register(this);

    }

    //stub method for loading
    public static void init() {
        INSTANCE.rgItemCrafted(cn.academy.ACBlocks.item_phase_gen, ACAdvancements.phase_generator);
        INSTANCE.rgItemCrafted(cn.academy.ACBlocks.item_node_basic, ACAdvancements.ac_node);
        INSTANCE.rgItemCrafted(cn.academy.ACBlocks.item_matrix, ACAdvancements.ac_matrix);
        INSTANCE.rgPlayerPickup(cn.academy.item.ItemMeta.stack(cn.academy.ACItems.induction_factor, 1, 0), ACAdvancements.getting_factor);
        INSTANCE.rgItemCrafted(cn.academy.ACItems.developer_portable, ACAdvancements.ac_developer);
        INSTANCE.rgLevelChange(1, ACAdvancements.dev_category);
        INSTANCE.rgLevelChange(3, ACAdvancements.ac_level_3);
        INSTANCE.rgLevelChange(5, ACAdvancements.ac_level_5);
    }

}
