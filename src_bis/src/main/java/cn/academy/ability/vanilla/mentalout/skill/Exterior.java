package cn.academy.ability.vanilla.mentalout.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.mentalout.MOEffects;
import cn.academy.ability.vanilla.mentalout.MOSounds;
import cn.academy.ability.vanilla.mentalout.MentalOutHelper;
import cn.academy.ability.vanilla.mentalout.ai.MindControl;
import cn.academy.ability.vanilla.mentalout.vat.TileExteriorVat;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Exterior (Mental Out, level 5): Misaki's huge amplifier. After the incantation, every hostile mob in a large zone
 * around the caster is frozen.
 */
public class Exterior extends Skill {

    public static final Exterior INSTANCE = new Exterior();

    private Exterior() {
        super("exterior", 5);
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, Ctx::new);
    }

    public static class Ctx extends IncantationContext<Exterior> {

        public Ctx(PlayerEntity player) {
            super(player, INSTANCE);
        }

        @Override
        protected float cpCost() {
            return lerp(1200, 900);
        }

        /** The linked vat, if it is ready; otherwise tells the player why and returns null. */
        private TileExteriorVat readyVat() {
            TileExteriorVat vat = MentalOutHelper.linkedVat((ServerPlayerEntity) player);
            if (vat == null) {
                MentalOutHelper.fail(player, "exterior.no_vat");
            } else if (!vat.isDeveloped()) {
                MentalOutHelper.fail(player, "exterior.not_developed", String.format("%.1f", vat.development * 100));
            } else if (!vat.isCharged()) {
                MentalOutHelper.fail(player, "exterior.not_charged", (int) vat.getEnergy(), (int) TileExteriorVat.CAPACITY);
            } else {
                return vat;
            }
            return null;
        }

        @Override
        protected boolean serverCanStart() {
            return readyVat() != null;
        }

        @Override
        protected boolean perform() {
            TileExteriorVat vat = readyVat();
            if (vat == null || !consume(lerp(250, 180), cpCost())) {
                return false;
            }
            vat.drain();
            double radius = lerp(20, 200);
            int count = MindControl.exterior(player, radius, (int) lerp(100, MentalOutHelper.MAX_DURATION));
            ctx.setCooldown((int) lerp(1800, 1000));
            ctx.addSkillExp(0.012f);

            MentalOutHelper.beep(player, 0.5f);
            MentalOutHelper.play(player, MOSounds.EXTERIOR, 2.0f, 1.0f);
            MOEffects.exterior(player, (float) radius); // the negative behind its wave front
            MentalOutHelper.info(player, "exterior.done", count);
            return true;
        }
    }

}
