package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import cn.academy.util.RangedRayDamage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Meltdowner — level 3. Charge-up (20–40 ticks) then fire a penetrating reflectible ray.
 * Hold to charge; release fires if charged ≥ TICKS_MIN, otherwise cancels.
 *
 * Port of Meltdowner.scala (Forge 1.12.2).
 * CP per tick: lerp(10,15,exp). Initial overload: lerp(200,170,exp).
 */
public class Meltdowner extends Skill {

    public static final Meltdowner INSTANCE = new Meltdowner();

    private Meltdowner() { super("meltdowner", 3); }

    @Environment(EnvType.CLIENT)
    @Override
    public void activate(ClientRuntime rt, int keyID) {
        activateSingleKey(rt, keyID, p -> new MDContext(p, this));
    }

    public static class MDContext extends Context<Meltdowner> {

        private static final String MSG_PERFORM   = "perform";
        private static final String MSG_REFLECTED = "reflect";
        private static final int TICKS_MIN  = 20;
        private static final int TICKS_MAX  = 40;
        private static final int TICKS_TOLE = 100;

        private int   ticks = 0;
        private float exp   = 0f;
        private float tickConsumption = 0f;
        private float overloadKeep    = 0f;

        public MDContext(PlayerEntity p, Meltdowner s) { super(p, s); }

        @Override
        protected void initListeners() {
            listen(MSG_MADEALIVE, args -> { if (!isRemote()) s_madeAlive(); });
            listen(MSG_KEYUP,     args -> { if (isRemote())  c_keyUp();     });
            listen(MSG_KEYABORT,  args -> { if (isRemote())  terminate();   });
            listen(MSG_TICK,      args -> { g_tick();                        });
            listen(MSG_PERFORM,   args -> { if (!isRemote()) s_perform();   });
        }

        private void s_madeAlive() {
            exp = AbilityData.get(player).getSkillExp(skill);
            tickConsumption = lerp(10, 15, exp);
            float overload = lerp(200, 170, exp);
            CPData.get(player).perform(overload, 0);
            overloadKeep = CPData.get(player).getOverload();
        }

        private void c_keyUp() {
            if (ticks >= TICKS_MIN) sendToServer(MSG_PERFORM);
            else terminate();
        }

        private void g_tick() {
            ticks++;
            if (!isRemote()) {
                CPData cpData = CPData.get(player);
                if (cpData.getOverload() < overloadKeep) cpData.setOverload(overloadKeep);
                if (!cpData.perform(0, tickConsumption) || ticks > TICKS_TOLE) terminate();
            }
        }

        private void s_perform() {
            exp = AbilityData.get(player).getSkillExp(skill);
            int ct = Math.min(ticks, TICKS_MAX);
            final double[] length = { 30.0 };

            AbilityContext ctx = AbilityContext.of(player, skill);
            RangedRayDamage rrd = new RangedRayDamage.Reflectible(ctx, lerp(2, 3, exp), getEnergy(ct),
                reflector -> {
                    double dSq = player.squaredDistanceTo(reflector);
                    if (dSq < length[0] * length[0]) length[0] = Math.sqrt(dSq);
                    s_reflected(reflector);
                    sendToClient(MSG_REFLECTED);
                });
            rrd.startDamage = getDamage(ct);
            rrd.perform();

            ctx.addSkillExp(getExpIncr(ct));
            CooldownData.of(player).set(skill, getCooldown(ct));
            sendToClient(MSG_PERFORM);
            terminate();
        }

        private void s_reflected(Entity reflector) {
            // Trace 10 blocks from reflector's look direction; attack entity hit.
            Vec3d start = reflector.getEyePos();
            Vec3d dir   = reflector.getRotationVec(1.0f).normalize();
            Vec3d end   = start.add(dir.multiply(10));
            Box box = new Box(
                Math.min(start.x, end.x) - 1, Math.min(start.y, end.y) - 1, Math.min(start.z, end.z) - 1,
                Math.max(start.x, end.x) + 1, Math.max(start.y, end.y) + 1, Math.max(start.z, end.z) + 1
            );
            List<Entity> candidates = player.getWorld().getOtherEntities(player, box,
                e -> e.isAlive() && !e.equals(player) && !e.equals(reflector));
            for (Entity target : candidates) {
                Vec3d hit = target.getBoundingBox().expand(0.3).raycast(start, end).orElse(null);
                if (hit != null) {
                    AbilityContext.of(player, skill).attack(target, 0.5f * lerp(20, 50, exp));
                    break;
                }
            }
        }

        // ---- Charge-time helpers ----

        private float timeRate(int ct) { return lerp(0.8f, 1.2f, (ct - 20.0f) / 20.0f); }
        private float getEnergy(int ct) { return timeRate(ct) * lerp(300, 700, exp); }
        private float getDamage(int ct) { return timeRate(ct) * lerp(18, 50, exp); }
        private int   getCooldown(int ct) { return (int)(timeRate(ct) * 20 * lerp(15, 7, exp)); }
        private float getExpIncr(int ct)  { return timeRate(ct) * 0.002f; }

        private static float lerp(float a, float b, float t) {
            return a + (b - a) * Math.max(0, Math.min(1, t));
        }
    }
}
