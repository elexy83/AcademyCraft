package cn.academy.ability.vanilla.teleporter.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.KeyDelegate;
import cn.academy.ability.vanilla.teleporter.util.TPSkillHelper;
import cn.academy.datapart.AbilityData;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.I18n;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * object LocationTeleport of LocationTeleport.scala.
 * <p>
 * 1.21: a dimension has no number any more: {@link #dimensionId} gives 1.12's numbers to the vanilla dimensions (0, -1,
 * 1) and the hash of their id to the others. Going to another dimension, the entities are teleported straight to the
 * destination; 1.12's Entity#changeDimension went through the portal placement first (it could build a portal, and the
 * other entities were left there, as they were teleported by their former entity object).
 */
public class LocationTeleport extends Skill {

    public static final LocationTeleport INSTANCE = new LocationTeleport();

    public final Predicate<Entity> teleportSelector = EntitySelectors.living().and(
        t -> t.getWidth() * t.getWidth() * t.getHeight() < 80f);

    private LocationTeleport() {
        super("location_teleport", 3);
    }

    @Override
    public void activate(ClientRuntime rt, int keyID) {
        rt.addKey(keyID, new KeyDelegate() {
            @Override
            public Identifier getIcon() {
                return getHintIcon();
            }

            @Override
            public int createID() {
                return 0;
            }

            @Override
            public Skill getSkill() {
                return LocationTeleport.this;
            }

            @Override
            public void onKeyDown() {
                LocationTeleportGui.display();
            }
        });
    }

    public boolean canCrossDimension(PlayerEntity player) {
        return AbilityData.get(player).getSkillExp(this) > 0.8f;
    }

    /**
     * @return (Overload, CP) consumption
     */
    public float[] getConsumption(PlayerEntity player, Location dest) {
        AbilityData data = AbilityData.get(player);
        float distance = (float) Math.sqrt(player.squaredDistanceTo(dest.x, dest.y, dest.z));
        int dimPenalty = isCrossDim(player, dest) ? 2 : 1;

        return new float[] { 240, MathUtils.lerpf(200, 150, data.getSkillExp(this)) * dimPenalty *
            Math.max(8.0f, MathHelper.sqrt(Math.min(800, distance))) };
    }

    /**
     * @return null if can perform, the reason if can't.
     */
    public String getPerformStat(PlayerEntity player, Location dest) {
        if (isCrossDim(player, dest) && !canCrossDimension(player)) {
            return fail("err_exp");
        } else {
            AbilityContext ctx = AbilityContext.of(player, this);
            float cp = getConsumption(player, dest)[1];
            if (ctx.canConsumeCP(cp)) {
                return null;
            } else {
                return fail("err_cp");
            }
        }
    }

    private static String fail(String id) {
        return I18n.format("ac.gui.loctele." + id);
    }

    public void perform(PlayerEntity player, Location dest) {
        AbilityContext ctx = AbilityContext.of(player, this);
        float[] consumption = getConsumption(player, dest);
        ctx.consumeWithForce(consumption[0], consumption[1]);

        List<Entity> entitiesToTeleport = new ArrayList<>();
        entitiesToTeleport.add(player);
        entitiesToTeleport.addAll(WorldUtils.getEntities(player, 5,
            teleportSelector.and(EntitySelectors.exclude(player))));

        ServerWorld destWorld = null;
        if (isCrossDim(player, dest) && player.getServer() != null) {
            destWorld = worldOf(player.getServer(), dest.dim);
        }

        double dist = Math.sqrt(player.squaredDistanceTo(dest.x, dest.y, dest.z));
        float expincr = dist >= 200 ? 0.03f : 0.015f;

        double px = player.getX(), py = player.getY(), pz = player.getZ();
        for (Entity e : entitiesToTeleport) {
            double dx = e.getX() - px, dy = e.getY() - py, dz = e.getZ() - pz;
            if (e.hasVehicle()) e.stopRiding();
            if (destWorld != null) {
                // changeDimension(dest.dim) of 1.12
                e.teleportTo(new TeleportTarget(destWorld, new Vec3d(dest.x + dx, dest.y + dy, dest.z + dz),
                    Vec3d.ZERO, e.getYaw(), e.getPitch(), TeleportTarget.NO_OP));
            } else {
                e.requestTeleport(dest.x + dx, dest.y + dy, dest.z + dz); // setPositionAndUpdate
            }
        }

        ctx.addSkillExp(expincr);
        ctx.setCooldown((int) MathUtils.lerpf(30, 20, ctx.getSkillExp()));
        TPSkillHelper.incrTPCount(player);
    }

    private boolean isCrossDim(PlayerEntity player, Location dest) {
        return dimensionId(player.getWorld()) != dest.dim;
    }

    /**
     * WorldProvider#getDimension of 1.12: 0 for the overworld, -1 for the nether, 1 for the end; the other worlds have no
     * number in 1.21: the hash of their id.
     */
    public static int dimensionId(World world) {
        RegistryKey<World> key = world.getRegistryKey();
        if (key == World.OVERWORLD) return 0;
        if (key == World.NETHER) return -1;
        if (key == World.END) return 1;
        return key.getValue().toString().hashCode();
    }

    static ServerWorld worldOf(MinecraftServer server, int dim) {
        for (ServerWorld world : server.getWorlds()) {
            if (dimensionId(world) == dim) {
                return world;
            }
        }
        return null;
    }

}
