package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.ability.context.ContextManager;
import cn.academy.ability.context.KeyDelegate;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import cn.academy.util.RangedRayDamage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

/**
 * Railgun — Electromaster's signature skill. Level 4.
 * Consumes an iron ingot/block from the main hand, charges for 20 ticks,
 * then fires a penetrating electromagnetic ray (range ~45 blocks).
 *
 * Port of Railgun.scala (Forge 1.12.2).
 * Not yet ported:
 *   - CoinThrowEvent / EntityCoinThrowing QTE (no coin entity).
 *   - RailgunHandEffect client render hook.
 *   - EntityRailgunFX visual effect.
 */
public class Railgun extends Skill {

    public Railgun() { super("railgun", 4); }

    public static boolean isAcceptedAmmo(ItemStack stack) {
        return !stack.isEmpty() && (stack.isOf(Items.IRON_INGOT) || stack.isOf(Items.IRON_BLOCK));
    }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        rt.addKey(keyID, new RailgunDelegate());
    }

    // ---- Context (server logic) ----

    public static class RailgunContext extends Context<Railgun> {

        static final String MSG_ITEM_PERFORM = "item_perform";
        static final String MSG_EFFECT       = "effect";

        public RailgunContext(PlayerEntity player, Railgun skill) { super(player, skill); }

        @Override
        protected void initListeners() {
            listen(MSG_ITEM_PERFORM, args -> { if (!isRemote()) performServer(); });
            listen(MSG_EFFECT, args -> {
                if (isRemote()) {
                    cn.academy.entity.EntityRailgunFX fx = new cn.academy.entity.EntityRailgunFX(
                            cn.academy.entity.ACEntities.RAILGUN_FX, player, 50);
                    player.getWorld().spawnEntity(fx);
                }
            });
        }

        private void performServer() {
            // Server-side ammo validation and consumption
            ItemStack equipped = player.getMainHandStack();
            if (!isAcceptedAmmo(equipped)) { terminate(); return; }
            if (!player.getAbilities().creativeMode) equipped.decrement(1);

            float exp      = AbilityData.get(player).getSkillExp(skill);
            float cp       = lerp(200, 450, exp);
            float overload = lerp(180, 120, exp);
            float dmg      = lerp(60, 110, exp);
            float energy   = lerp(900, 2000, exp);

            if (CPData.get(player).perform(overload, cp)) {
                boolean[] hitEntity = { false };
                AbilityContext ctx = AbilityContext.of(player, skill);
                RangedRayDamage.Reflectible ray = new RangedRayDamage.Reflectible(ctx, 2, energy,
                        reflector -> hitEntity[0] = true);
                ray.startDamage = dmg;
                ray.maxIncrement = 50; // ~45-block reach
                ray.perform();

                sendToClient(MSG_EFFECT);
                AbilityData.get(player).addSkillExp(player, skill, hitEntity[0] ? 0.01f : 0.005f);
                CooldownData.of(player).set(skill, (int) lerp(300, 160, exp));
            }
            terminate();
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }

    // ---- Client key delegate ----

    @Environment(EnvType.CLIENT)
    public class RailgunDelegate extends KeyDelegate {
        private int chargeTicks = -1;

        @Override
        public void onKeyDown() {
            if (isAcceptedAmmo(getPlayer().getMainHandStack())) {
                // TODO: spawn RailgunHandEffect on player model
                chargeTicks = 20;
            }
        }

        @Override
        public void onKeyTick() {
            if (chargeTicks > 0 && --chargeTicks == 0) {
                RailgunContext ctx = new RailgunContext(getPlayer(), Railgun.this);
                ContextManager.instance.activate(ctx);
                ctx.sendToServer(RailgunContext.MSG_ITEM_PERFORM);
            }
        }

        @Override public void onKeyUp()    { chargeTicks = -1; }
        @Override public void onKeyAbort() { chargeTicks = -1; }

        @Override
        public DelegateState getState() {
            return chargeTicks > 0 ? DelegateState.CHARGE : DelegateState.IDLE;
        }

        @Override
        public Identifier getIcon() { return getHintIcon(); }
    }
}
