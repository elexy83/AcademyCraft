package cn.academy.ability.vanilla.hydrohand.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.ability.vanilla.hydrohand.HydroEffects;
import cn.academy.ability.vanilla.hydrohand.HydroHelper;
import cn.academy.ability.vanilla.hydrohand.HydroSounds;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

/**
 * Water Serpents (Hydro Hand, level 1): with a water bucket in a hand, the water becomes serpents around the player
 * (1, +1 every 20 %); with an empty bucket, they go back into it. A water bucket also brings back the lost serpents.
 * While they are out the player slowly loses CP (see HydroData).
 */
public class WaterSerpents extends Skill {

    public static final WaterSerpents INSTANCE = new WaterSerpents();

    private WaterSerpents() {
        super("water_serpents", 1);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends HydroContext.Press<WaterSerpents> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected boolean perform() {
            HydroData data = data();
            Hand water = HydroHelper.handHolding(player, Items.WATER_BUCKET);
            Hand empty = HydroHelper.handHolding(player, Items.BUCKET);
            int max = HydroData.maxSerpents(exp());
            if (!data.active) {
                if (water == null) {
                    HydroHelper.fail(player, "need_water");
                    return false;
                }
                if (!consume(lerp(40, 25), lerp(150, 100))) {
                    return false;
                }
                exchange(water, Items.BUCKET);
                data.summon(max);   // the currents come out of the bucket by themselves (Currents)
                HydroHelper.play(player, HydroSounds.SUMMON, 1.0f, 1.0f);
                HydroHelper.play(player, HydroSounds.SPLASH, 0.5f, 1.4f);
                HydroHelper.info(player, "summoned", max);
                ctx.addSkillExp(0.008f);
            } else if (empty != null) {
                exchange(empty, Items.WATER_BUCKET);
                HydroEffects.dismiss(player);   // before the data: the currents dive back into the bucket
                data.clear();
                HydroHelper.play(player, HydroSounds.DISMISS, 1.0f, 1.0f);
                HydroHelper.info(player, "dismissed");
                ctx.setCooldown(10);
            } else if (water != null) {
                if (data.total >= max) {
                    HydroHelper.fail(player, "full", max);
                    return false;
                }
                if (!consume(lerp(20, 12), lerp(80, 50))) {
                    return false;
                }
                exchange(water, Items.BUCKET);
                int added = max - data.total;
                data.refill(max);
                HydroHelper.play(player, HydroSounds.SUMMON, 1.0f, 1.15f);
                HydroHelper.info(player, "refilled", added);
                ctx.addSkillExp(0.004f);
            } else {
                HydroHelper.fail(player, "need_bucket");
            }
            return false;
        }

        /** Like a bucket used on water: one bucket of the stack is exchanged (creative mode keeps it). */
        private void exchange(Hand hand, Item result) {
            ItemStack stack = player.getStackInHand(hand);
            player.setStackInHand(hand, ItemUsage.exchangeStack(stack, player, new ItemStack(result)));
        }

    }

}
