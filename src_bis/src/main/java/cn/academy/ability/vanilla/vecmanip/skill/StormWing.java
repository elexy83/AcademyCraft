package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.ability.context.ContextManager;
import cn.academy.ability.context.KeyDelegate;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/**
 * Storm Wing — VecManip level 3.
 * Toggle: charge phase (lerp(70,30,exp) ticks), then active flight phase.
 *
 * Port of StormWing.scala (Forge 1.12.2).
 * Simplified: client-side WASD direction flight and storm particle effects not ported.
 *   Player uses vanilla flight via allowFlying=true. During charge, nearby soft blocks
 *   are randomly broken (only when exp < 0.15).
 *
 * Parameters:
 *   chargeTime  = lerp(70, 30, exp)
 *   consumption = lerp(40, 25, exp) per tick (active phase)
 *   overload    = lerp(10, 7, exp) per tick (active phase)
 *   cooldown    = lerp(30, 10, exp)
 */
public class StormWing extends Skill {

    public static final StormWing INSTANCE = new StormWing();

    private static final int STATE_CHARGE = 0;
    private static final int STATE_ACTIVE = 1;

    private StormWing() { super("storm_wing", 3); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        Skill self = this;
        Context<?>[] current = {null};
        rt.addKey(keyID, new KeyDelegate() {
            @Override
            public void onKeyDown() {
                if (current[0] != null && current[0].getStatus() == Context.Status.ALIVE) {
                    current[0].terminate();
                    current[0] = null;
                } else {
                    current[0] = new SWContext(getPlayer(), (StormWing) self);
                    ContextManager.instance.activate(current[0]);
                }
            }
            @Override public void onKeyTick()  {}
            @Override public void onKeyUp()    {}
            @Override public void onKeyAbort() {
                if (current[0] != null) { current[0].terminate(); current[0] = null; }
            }
            @Override public KeyDelegate.DelegateState getState() {
                return (current[0] != null && current[0].getStatus() == Context.Status.ALIVE)
                        ? KeyDelegate.DelegateState.ACTIVE : KeyDelegate.DelegateState.IDLE;
            }
            @Override public Identifier getIcon() { return self.getHintIcon(); }
        });
    }

    public static class SWContext extends Context<StormWing> {

        private int     state      = STATE_CHARGE;
        private int     stateTick  = 0;
        private boolean prevAllowFlying;

        public SWContext(PlayerEntity p, StormWing s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE, args -> { if (!isRemote()) s_madeAlive(); });
            listen(MSG_TICK,      args -> { if (!isRemote()) s_tick(); });
            listen(MSG_TERMINATED,args -> { if (!isRemote()) s_terminated(); });
        }

        private void s_madeAlive() {
            prevAllowFlying = player.getAbilities().allowFlying;
            player.getAbilities().allowFlying = true;
            if (player instanceof ServerPlayerEntity sp)
                sp.sendAbilitiesUpdate();
        }

        private void s_tick() {
            float exp = AbilityData.get(player).getSkillExp(skill);
            player.fallDistance = 0;
            stateTick++;

            if (state == STATE_CHARGE) {
                float chargeTime = lerp(70, 30, exp);

                // At very low exp: randomly break soft nearby blocks (uncontrolled storm)
                if (exp < 0.15f) {
                    int checkArea = 10;
                    for (int i = 0; i < 40; i++) {
                        int rx = (int)(player.getX() + (Math.random() * 2 - 1) * checkArea);
                        int ry = (int)(player.getY() + (Math.random() * 2 - 1) * checkArea);
                        int rz = (int)(player.getZ() + (Math.random() * 2 - 1) * checkArea);
                        BlockPos pos = new BlockPos(rx, ry, rz);
                        BlockState bs = player.getWorld().getBlockState(pos);
                        float hardness = bs.getHardness(player.getWorld(), pos);
                        if (!bs.isAir() && hardness >= 0 && hardness <= 0.3f)
                            player.getWorld().removeBlock(pos, false);
                    }
                }

                if (stateTick >= chargeTime) {
                    state = STATE_ACTIVE;
                    stateTick = 0;
                }
            } else {
                // Active phase: drain CP, add exp
                float consumption = lerp(40, 25, exp);
                float overload    = lerp(10, 7, exp);
                if (!CPData.get(player).perform(overload, consumption)) {
                    terminate();
                    return;
                }
                AbilityData.get(player).addSkillExp(player, skill, 0.00005f);
            }
        }

        private void s_terminated() {
            player.getAbilities().allowFlying = prevAllowFlying;
            if (player instanceof ServerPlayerEntity sp)
                sp.sendAbilitiesUpdate();
            float exp = AbilityData.get(player).getSkillExp(skill);
            CooldownData.of(player).set(skill, (int) lerp(30, 10, exp));
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
