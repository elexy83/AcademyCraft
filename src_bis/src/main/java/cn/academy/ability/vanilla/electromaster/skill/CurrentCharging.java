package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import cn.academy.energy.api.block.ImagEnergyItem;
import cn.academy.energy.api.block.IWirelessReceiver;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.math.Vec3d;

/**
 * Current Charging — Electromaster level 1.
 * Charges a wireless energy block the player is looking at, or charges an energy item in hand.
 * Hold key to keep charging; release to stop.
 *
 * Port of CurrentCharging.scala / Skill("charging", 1) (Forge 1.12.2).
 * Per-tick: overload maintained at lerp(65,48,exp), CP drain lerp(3,7,exp).
 * Charge speed: lerp(15,35,exp) TP/tick.
 */
public class CurrentCharging extends Skill {

    public CurrentCharging() { super("charging", 1); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new ChargingContext(p, this));
    }

    public static class ChargingContext extends Context<CurrentCharging> {

        static final String MSG_EFFECT_START = "effect_start";
        static final String MSG_EFFECT_END   = "effect_end";

        private static final double DISTANCE = 15.0;
        private float overloadKeep = 0f;

        public ChargingContext(PlayerEntity p, CurrentCharging s) { super(p, s); }

        @Environment(EnvType.CLIENT)
        private cn.academy.entity.EntitySurroundArc effect;

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE, args -> { if (!isRemote()) s_onStart(); });
            listen(MSG_KEYDOWN,   args -> { if (isRemote())  sendToServer(MSG_EFFECT_START); });
            listen(MSG_EFFECT_START, args -> {
                if (!isRemote()) {
                    sendToClient(MSG_EFFECT_START);
                } else {
                    effect = new cn.academy.entity.EntitySurroundArc(cn.academy.entity.ACEntities.SURROUND_ARC, player);
                    effect.setArcType(cn.academy.entity.EntitySurroundArc.ArcType.THIN);
                    effect.life = 10000; // Lives as long as charging
                    player.getWorld().spawnEntity(effect);
                }
            });
            listen(MSG_TICK,      args -> { if (!isRemote()) s_tick(); });
            listen(MSG_KEYUP,     args -> { if (isRemote())  sendToServer(MSG_EFFECT_END); });
            listen(MSG_KEYABORT,  args -> { if (isRemote())  sendToServer(MSG_EFFECT_END); });
            listen(MSG_EFFECT_END, args -> {
                if (!isRemote()) {
                    sendToClient(MSG_EFFECT_END);
                    terminate();
                } else {
                    if (effect != null) {
                        effect.discard();
                        effect = null;
                    }
                }
            });
        }

        private void s_onStart() {
            float exp = exp();
            CPData cp = CPData.get(player);
            cp.perform(lerp(65, 48, exp), 0);
            overloadKeep = cp.getOverload();
        }

        private void s_tick() {
            float exp = exp();
            CPData cp = CPData.get(player);
            // Hold overload at initial value
            if (cp.getOverload() < overloadKeep) cp.setOverload(overloadKeep);

            float consumption = lerp(3, 7, exp);
            float chargeSpeed = lerp(15, 35, exp);

            ItemStack held = player.getMainHandStack();
            boolean isItem = !held.isEmpty() && held.getItem() instanceof ImagEnergyItem;

            if (isItem) {
                if (!cp.perform(0, consumption)) {
                    sendToClient(MSG_EFFECT_END);
                    terminate();
                    return;
                }
                ImagEnergyItem energyItem = (ImagEnergyItem) held.getItem();
                boolean good = cn.academy.energy.api.IFItemManager.instance.push(held, chargeSpeed, false) > 0;
                AbilityData.get(player).addSkillExp(player, skill, good ? 0.0001f : 0.00003f);
            } else {
                // Raycast to energy block
                Vec3d start = player.getEyePos();
                Vec3d end   = start.add(player.getRotationVec(1.0f).multiply(DISTANCE));
                BlockHitResult bhr = player.getWorld().raycast(new RaycastContext(
                        start, end, RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, player));

                boolean good = false;
                if (bhr.getType() != HitResult.Type.MISS) {
                    BlockPos pos = bhr.getBlockPos();
                    BlockEntity be = player.getWorld().getBlockEntity(pos);
                    if (be instanceof IWirelessReceiver wr) {
                        wr.receiveEnergy(chargeSpeed);
                        good = true;
                    }
                }

                AbilityData.get(player).addSkillExp(player, skill, good ? 0.0001f : 0.00003f);
                if (!cp.perform(0, consumption)) {
                    sendToClient(MSG_EFFECT_END);
                    terminate();
                }
            }
        }

        private float exp() {
            return AbilityData.get(player).getSkillExp(skill);
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
