package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/**
 * Thunder Clap — Electromaster level 5.
 * Hold key while charging (40–60 ticks), then release to discharge lightning
 * at the look target (up to 40 blocks), dealing AoE damage.
 *
 * Port of ThunderClap.scala (Forge 1.12.2).
 */
public class ThunderClap extends Skill {

    public static final ThunderClap INSTANCE = new ThunderClap();

    private static final int MIN_TICKS = 40;
    private static final int MAX_TICKS = 60;

    public ThunderClap() { super("thunder_clap", 5); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new ThunderClapContext(p, this));
    }

    public static class ThunderClapContext extends Context<ThunderClap> {

        private static final String MSG_START = "start";
        private static final String MSG_END   = "end";

        private int   ticks = 0;
        private float exp   = 0f;
        private double hitX = 0, hitY = 0, hitZ = 0;

        public ThunderClapContext(PlayerEntity p, ThunderClap s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_KEYDOWN, args -> { if (isRemote())  sendToServer(MSG_START); });
            listen(MSG_KEYUP,   args -> { if (isRemote())  sendToServer(MSG_END);   });
            listen(MSG_KEYABORT,args -> { if (isRemote())  terminate();              });
            listen(MSG_START,   args -> { if (!isRemote()) s_onStart();             });
            listen(MSG_TICK,    args -> { if (!isRemote()) s_onTick();              });
            listen(MSG_END,     args -> { if (!isRemote()) s_onEnd();               });
        }

        private void s_onStart() {
            exp = AbilityData.get(player).getSkillExp(skill);
            float overload = lerp(390, 252, exp);
            CPData.get(player).perform(overload, 0);
        }

        private void s_onTick() {
            exp = AbilityData.get(player).getSkillExp(skill);
            // Track look target
            Vec3d start = player.getEyePos();
            Vec3d dir   = player.getRotationVec(1.0f).normalize();
            Vec3d end   = start.add(dir.multiply(40));
            var bhr = player.getWorld().raycast(new RaycastContext(
                    start, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, player));
            if (bhr.getType() != HitResult.Type.MISS) {
                hitX = bhr.getPos().x; hitY = bhr.getPos().y; hitZ = bhr.getPos().z;
            } else {
                hitX = end.x; hitY = end.y; hitZ = end.z;
            }
            ticks++;
            float consumption = lerp(18, 25, exp);
            if ((ticks <= MIN_TICKS && !CPData.get(player).perform(0, consumption)) || ticks >= MAX_TICKS)
                sendToSelf(MSG_END);
        }

        private void s_onEnd() {
            if (ticks < MIN_TICKS) { terminate(); return; }

            exp = AbilityData.get(player).getSkillExp(skill);
            // Summon lightning
            if (player.getWorld() instanceof ServerWorld sw) {
                net.minecraft.entity.LightningEntity lightning =
                    new net.minecraft.entity.LightningEntity(
                        net.minecraft.entity.EntityType.LIGHTNING_BOLT, sw);
                lightning.setCosmetic(true);
                lightning.setPosition(hitX, hitY, hitZ);
                sw.spawnEntity(lightning);
            }

            // AoE damage
            double range = lerp(15, 30, exp);
            float  dmg   = lerp(36, 72, exp) * lerp(1.0f, 1.2f, (ticks - 40.0f) / 60.0f);
            Box box = new Box(hitX - range, hitY - range, hitZ - range,
                              hitX + range, hitY + range, hitZ + range);
            List<Entity> targets = player.getWorld().getOtherEntities(player, box,
                e -> e.isAlive() && e instanceof LivingEntity && !e.equals(player));
            AbilityContext ctx = AbilityContext.of(player, skill);
            for (Entity e : targets) {
                double dist = Math.sqrt((hitX - e.getX()) * (hitX - e.getX())
                                       + (hitY - e.getY()) * (hitY - e.getY())
                                       + (hitZ - e.getZ()) * (hitZ - e.getZ()));
                float factor = 1.0f - (float)(dist / (range * 1.2));
                if (factor > 0) ctx.attack(e, dmg * factor);
            }

            AbilityData.get(player).addSkillExp(player, skill, 0.003f);
            CooldownData.of(player).set(skill, (int)(ticks * lerp(10, 6, exp)));
            sendToClient(MSG_END);
            terminate();
        }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
