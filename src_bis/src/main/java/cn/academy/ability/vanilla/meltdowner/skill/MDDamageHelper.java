package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.vanilla.meltdowner.CatMeltdowner;
import cn.academy.ability.vanilla.meltdowner.passiveskill.RadiationIntensify;
import cn.academy.client.render.particle.MdParticleFactory;
import cn.academy.datapart.AbilityData;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.event.forge.LivingEvent.LivingUpdateEvent;
import cn.lambdalib2.event.forge.LivingHurtEvent;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.NetworkS11nType;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.ForgeEntityData;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.SideUtils;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * @author WeAthFolD
 * <p>
 * Entity#getEntityData of Forge is {@link ForgeEntityData}.
 */
@NetworkS11nType
public class MDDamageHelper {

    private static final String MARKID = "md_marktick", RATEID = "md_markrate";

    /** @StateEventCallback init(FMLInitializationEvent) */
    public static void init() {
        MinecraftForge.EVENT_BUS.register(new Events());
    }

    static void attack(AbilityContext ctx, Entity target, float dmg) {
        PlayerEntity player = ctx.player;

        ctx.attack(target, dmg);
        AbilityData aData = AbilityData.get(player);
        if(aData.isSkillLearned(CatMeltdowner.radIntensify)) {
            int marktick = Math.max(60, getMarkTick(player));

            setMarkTick(target, marktick);
            setMarkRate(target, RadiationIntensify.INSTANCE.getRate(aData));
            NetworkMessage.sendToAllAround(
                    TargetPoints.convert(player, 20),
                    NetworkMessage.staticCaller(MDDamageHelper.class),
                    "sync", player, marktick
            );
        }
    }

    private static int getMarkTick(Entity player) {
        if(ForgeEntityData.get(player).contains(MARKID))
            return ForgeEntityData.get(player).getInt(MARKID);
        else
            return 0;
    }

    private static float getMarkRate(Entity entity) {
        if(ForgeEntityData.get(entity).contains(RATEID))
            return ForgeEntityData.get(entity).getFloat(RATEID);
        else
            return 0;
    }

    private static void setMarkRate(Entity entity, float amt) {
        ForgeEntityData.get(entity).putFloat(RATEID, amt);
    }

    @Listener(channel="sync", side= Side.CLIENT)
    private static void setMarkTick(Entity player, int ticks) {
        ForgeEntityData.get(player).putInt(MARKID, ticks);
    }

    public static class Events {

        @SubscribeEvent
        public void onLivingUpdate(LivingUpdateEvent event) {
            int tick = getMarkTick(event.getEntity());
            if(tick > 0)
                setMarkTick(event.getEntity(), tick - 1);
        }

        /* @SideOnly(Side.CLIENT): only registered in a client environment's handler as in the original */
        @SubscribeEvent
        public void onUpdateClient(LivingUpdateEvent event) {
            if (!SideUtils.isClientEnvironment()) {
                return;
            }
            Entity e = event.getEntity();
            if(e.getWorld().isClient) {
                if(getMarkTick(e) > 0) {
                    int times = RandUtils.rangei(0, 3);
                    while(times --> 0) {
                        double r = RandUtils.ranged(.6, .7) * e.getWidth();
                        double theta = RandUtils.nextDouble() * 2 * Math.PI;
                        double h = RandUtils.ranged(0, e.getHeight());

                        Vec3d pos = VecUtils.add(new Vec3d(e.getX(), e.getY(), e.getZ()),
                            new Vec3d(r * Math.sin(theta), h, r * Math.cos(theta)));
                        Vec3d vel = VecUtils.multiply(VecUtils.random(), 0.02);
                        e.getWorld().spawnEntity(MdParticleFactory.INSTANCE.next(e.getWorld(), pos, vel));
                    }
                }
            }
        }

        @SubscribeEvent
        public void onLivingAttack(LivingHurtEvent event) {
            if(getMarkTick(event.getEntityLiving()) > 0) {
                event.setAmount(event.getAmount() * getMarkRate(event.getEntityLiving()));
            }
        }

    }
}
