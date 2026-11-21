package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.context.Context;
import cn.academy.support.EnergyBlockHelper;
import cn.academy.support.EnergyItemHelper;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

import static cn.academy.ability.api.AbilityAPIExt.*;
import static cn.academy.ability.vanilla.electromaster.skill.ChargingBlockContext.*;
import static cn.lambdalib2.util.MathUtils.*;

public class ChargingContext extends Context<CurrentCharging> {

    public float getChargingSpeed(float exp) { return (float) Math.floor(lerpf(15, 35, exp)); }
    public float getExpIncr(boolean effective) { return effective ? 0.0001f : 0.00003f; }
    public float getConsumption(float exp) { return lerpf(3, 7, exp); }
    public float getOverload(float exp) { return lerpf(65, 48, exp); }

    private float overload = 0f;

    public final double distance = 15.0d;
    private final float exp = ctx.getSkillExp();
    // getHeldEquipment: main hand and off hand
    private final boolean isItem = isAnyHandNotEmpty(ctx.player);

    private static boolean isAnyHandNotEmpty(PlayerEntity player) {
        for (ItemStack stack : player.getHandItems()) {
            if (!stack.isEmpty())
                return true;
        }
        return false;
    }

    public ChargingContext(PlayerEntity p) {
        super(p, CurrentCharging.INSTANCE);
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.SERVER})
    private void s_onStart() {
        ctx.consume(getOverload(exp), 0);
        overload = ctx.cpData.getOverload();
    }

    @Listener(channel=MSG_KEYDOWN, side={Side.CLIENT})
    private void l_onStart() {
        sendToServer(MSG_EFFECT_START, isItem);
    }

    @Listener(channel=MSG_EFFECT_START, side={Side.SERVER})
    private void s_onEffectStart(boolean isItem) {
        sendToClient(MSG_EFFECT_START, isItem);
    }

    @Listener(channel=MSG_EFFECT_END, side={Side.SERVER})
    private void s_onEffectEnd(boolean isItem) {
        sendToClient(MSG_EFFECT_END, isItem);
        terminate();
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    private void s_onTick() {
        if(ctx.cpData.getOverload() < overload) ctx.cpData.setOverload(overload);
        if(!isItem) {
            // Perform raytrace
            RayTraceResult pos = Raytrace.traceLiving(player, distance);

            boolean good = false;
            if (pos != null && pos.typeOfHit == RayTraceResult.Type.BLOCK) {
                BlockEntity tile = player.getWorld().getBlockEntity(pos.getBlockPos());
                if (EnergyBlockHelper.isSupported(tile)) {
                    good = true;

                    float charge = getChargingSpeed(exp);
                    EnergyBlockHelper.charge(tile, charge, true);
                }
            }

            ctx.addSkillExp(getExpIncr(good));
            if (!ctx.consume(0, getConsumption(exp))) {
                sendToClient(MSG_EFFECT_END, isItem);
                terminate();
            }

            // (An entity hit has no block position: like in the original, this throws and ends the listener)
            MovingObjectData mod = new MovingObjectData();
            if (pos != null) {
                mod.blockX = pos.getBlockPos().getX();
                mod.blockY = pos.getBlockPos().getY();
                mod.blockZ = pos.getBlockPos().getZ();
                mod.hitVec = pos.hitVec;
                mod.isEntity = pos.typeOfHit == RayTraceResult.Type.ENTITY;
                if (mod.isEntity)
                    mod.entityEyeHeight = pos.entityHit.getStandingEyeHeight();
            } else {
                mod.isNull = true;
            }
        } else {
            ItemStack stack = player.getMainHandStack();
            float cp = getConsumption(exp);

            if(stack != null && ctx.consume(0, cp)) {
                float amt = getChargingSpeed(exp);

                boolean good = EnergyItemHelper.isSupported(stack);
                if(good)
                    EnergyItemHelper.charge(stack, amt, false);

                ctx.addSkillExp(getExpIncr(good));
            } else {
                sendToClient(MSG_EFFECT_END, isItem);
                terminate();
            }
        }
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    private void l_onEnd() {
        sendToServer(MSG_EFFECT_END, isItem);
    }

    @Listener(channel=MSG_KEYABORT, side={Side.CLIENT})
    private void l_onAbort() {
        sendToServer(MSG_EFFECT_END, isItem);
    }

}
