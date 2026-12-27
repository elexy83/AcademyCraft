package cn.academy.ability.vanilla.hydrohand.skill;

import cn.academy.AcademyCraft;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.ctrl.KeyDelegates;
import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.ability.vanilla.hydrohand.HydroEffects;
import cn.academy.ability.vanilla.hydrohand.HydroHelper;
import cn.academy.ability.vanilla.hydrohand.HydroSounds;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * Aqua Armor (Hydro Hand, level 3): a serpent becomes a shell of water around the player, +1 to +10 armor points
 * (0.5 to 5 icons). Toggled by the key; it costs CP over time and the serpent comes back when it ends.
 */
public class AquaArmor extends Skill {

    public static final AquaArmor INSTANCE = new AquaArmor();

    private static final Identifier MODIFIER = AcademyCraft.id("aqua_armor");

    private AquaArmor() {
        super("aqua_armor", 3);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        rt.addKey(keyid, KeyDelegates.contextActivate(this, Ctx.class, Ctx::new));
    }

    public static class Ctx extends HydroContext<AquaArmor> {

        private int ticks, lastHurt;

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Listener(channel = MSG_MADEALIVE, side = Side.SERVER)
        private void aa_start() {
            if (!HydroHelper.checkSerpents(player, 1) || !consume(lerp(25, 15), lerp(100, 60)) || !reserve(1)) {
                terminate();
                return;
            }
            data().setArmor(true);
            float armor = lerp(1, 10);
            EntityAttributeInstance inst = player.getAttributeInstance(EntityAttributes.GENERIC_ARMOR);
            if (inst != null) {
                inst.removeModifier(MODIFIER);
                inst.addTemporaryModifier(new EntityAttributeModifier(MODIFIER, armor,
                        EntityAttributeModifier.Operation.ADD_VALUE));
            }
            HydroHelper.play(player, HydroSounds.BUBBLES, 1.0f, 0.9f);
            HydroHelper.play(player, HydroSounds.SPLASH, 0.4f, 1.6f);
            HydroHelper.info(player, "armor_on", String.format("%.1f", armor / 2));
        }

        @Listener(channel = MSG_TICK, side = Side.SERVER)
        private void aa_tick() {
            if (gen < 0) {
                return;
            }
            if (!serpentsAlive() || !ctx.cpData.isActivated()) {
                terminate();
                return;
            }
            if (!ctx.cpData.consumeUpkeep(lerp(6, 3) / 20)) {
                HydroHelper.fail(player, "armor_no_cp");
                terminate();
                return;
            }
            if (++ticks % 20 == 0) {
                ctx.addSkillExp(0.0004f);
            }
            // a blow that came from somewhere: the coil turns it away (E06 10m02s)
            if (player.hurtTime > lastHurt && player.getRecentDamageSource() != null) {
                Vec3d from = player.getRecentDamageSource().getPosition();
                if (from != null) {
                    Vec3d came = player.getPos().add(0, 1.3, 0).subtract(from);
                    if (came.lengthSquared() > 1e-4) {
                        HydroEffects.parry(player, came.normalize());
                    }
                }
            }
            lastHurt = player.hurtTime;
        }

        @Listener(channel = MSG_TERMINATED, side = Side.SERVER)
        private void aa_end() {
            EntityAttributeInstance inst = player.getAttributeInstance(EntityAttributes.GENERIC_ARMOR);
            if (inst != null) {
                inst.removeModifier(MODIFIER);
            }
            if (serpentsAlive()) {
                HydroData data = data();
                data.setArmor(false);
                data.release(1, gen);
                HydroHelper.play(player, HydroSounds.DISMISS, 0.6f, 1.3f);
            }
        }

    }

}
