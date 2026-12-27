package cn.academy.assembly.client;

import cn.academy.AcademyCraft;
import cn.academy.assembly.AssemblyContent;
import cn.academy.assembly.AssemblyData;
import cn.academy.assembly.ItemPlan;
import cn.academy.assembly.unit.TileAssemblyUnit;
import cn.academy.client.sound.MachineSounds;
import cn.academy.enemy.sogiita.GunhaParticles;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourceReloadListenerKeys;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.joml.Vector3f;

import java.util.Collection;
import java.util.List;

/**
 * The Precision Assembly Units around (client only, see ASSEMBLY_UNIT.md): their table, their dome, their noise (the hatch, the
 * claws), the sparks of the welder; the plans this player knows.
 */
public final class AssemblyClient {

    private AssemblyClient() {}

    private static final float TURN = 2 * (float) Math.PI;

    public static void init() {
        BlockEntityRendererFactories.register(AssemblyContent.UNIT_TILE, AssemblyUnitRender::new);
        TileAssemblyUnit.clientTick = AssemblyClient::tick;
        ItemPlan.known = id -> MinecraftClient.getInstance().player != null && AssemblyData.get(MinecraftClient.getInstance().player).knows(id);
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return AcademyCraft.id("assembly_shapes");
            }

            @Override
            public Collection<Identifier> getFabricDependencies() {
                return List.of(ResourceReloadListenerKeys.MODELS);
            }

            @Override
            public void reload(ResourceManager manager) {
                AssemblyShape.forget();
            }
        });
    }

    /** Every tick, the origin of a machine. */
    private static void tick(TileAssemblyUnit t) {
        World w = t.getWorld();
        TileAssemblyUnit.Job job = t.job();
        boolean working = t.isWorking() && !t.isStarving();
        t.sound = MachineSounds.update(t, t.sound, working, "machine.machine_work", 0.5f);
        t.prevTurn = t.turn;
        if (t.isWorking()) {   // what is made faces the front
            t.turn += (Math.round(t.turn / TURN) * TURN - t.turn) * 0.25f;
        } else if (!t.getStack(TileAssemblyUnit.OUTPUT).isEmpty()) {   // what is finished turns on its table
            t.turn += 0.028f;
            if (t.turn > 100 * TURN) {
                t.turn -= 100 * TURN;
                t.prevTurn -= 100 * TURN;
            }
        }
        dome(t, w);
        if (!working || w == null || job == null || t.getBlockInfo() == null) {
            return;
        }
        AssemblyShape shape = AssemblyShape.of(job.making());
        float time = w.getTime() % 24000, angle = AssemblyUnitRender.angle(t.getBlockInfo().getDir()) * MathHelper.RADIANS_PER_DEGREE;
        AssemblyArms.Pose now = new AssemblyArms.Pose(), before = new AssemblyArms.Pose();
        Random r = w.getRandom();
        AssemblyArms.welder(t.progress, job.time(), time, shape, now);
        if (now.heat > 0.5f) {
            AssemblyArms.welder(t.progress - 1, job.time(), time - 1, shape, before);
            Vector3f at = place(t, now.at, angle);
            if (before.heat <= 0.5f) {   // it begins a seam
                w.playSound(at.x, at.y, at.z, SoundEvents.ENTITY_GENERIC_BURN, SoundCategory.BLOCKS, 0.13f, 1.7f + r.nextFloat() * 0.3f, false);
            }
            ParticleEffect spark = GunhaParticles.spark(r.nextBoolean() ? 0xFFC27A : 0xFFE6B0, 0.04f);
            for (int k = r.nextInt(3); k >= 0; --k) {
                w.addParticle(spark, at.x, at.y, at.z, (r.nextFloat() - 0.5) * 0.18, r.nextFloat() * 0.13, (r.nextFloat() - 0.5) * 0.18);
            }
        }
        AssemblyArms.gripper(t.progress, job.time(), time, shape, job.parts(), now);
        AssemblyArms.gripper(t.progress - 1, job.time(), time - 1, shape, job.parts(), before);
        if (now.held != before.held) {
            Vector3f at = place(t, now.at, angle);
            boolean takes = now.held >= 0;
            w.playSound(at.x, at.y, at.z, takes ? SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE : SoundEvents.BLOCK_METAL_PLACE, SoundCategory.BLOCKS,
                    takes ? 0.10f : 0.22f, takes ? 2f : 1.5f, false);
        }
        AssemblyArms.Supply hatch = new AssemblyArms.Supply(), was = new AssemblyArms.Supply();
        AssemblyArms.supply(t.progress, job.time(), hatch);
        AssemblyArms.supply(t.progress - 1, job.time(), was);
        boolean opens = hatch.iris > 0 && was.iris <= 0, closes = hatch.iris < 1 && was.iris >= 1;
        if (opens || closes) {
            Vector3f at = place(t, new Vector3f(0, AssemblyArms.HATCH, AssemblyArms.FOOT), angle);
            w.playSound(at.x, at.y, at.z, opens ? SoundEvents.BLOCK_PISTON_EXTEND : SoundEvents.BLOCK_PISTON_CONTRACT, SoundCategory.BLOCKS, 0.11f, 2, false);
        }
    }

    /** Its dome is open while it works, and when someone comes to take what is finished. */
    private static void dome(TileAssemblyUnit t, World w) {
        PlayerEntity p = MinecraftClient.getInstance().player;
        BlockPos o = t.getPos();
        boolean open = t.isWorking() || !t.getStack(TileAssemblyUnit.OUTPUT).isEmpty() && p != null
                && p.squaredDistanceTo(o.getX() + 0.5, p.getY(), o.getZ() + 0.5) < 3.6 * 3.6 && Math.abs(p.getY() - o.getY()) < 4;
        if (t.dome < 0) {
            t.dome = open ? 1 : 0;
        }
        t.prevDome = t.dome;
        if (w != null && t.dome == (open ? 0 : 1)) {
            w.playSound(o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 0.5, open ? SoundEvents.BLOCK_PISTON_EXTEND : SoundEvents.BLOCK_PISTON_CONTRACT,
                    SoundCategory.BLOCKS, 0.16f, 1.9f, false);
        }
        t.dome = MathHelper.clamp(t.dome + (open ? 0.11f : -0.07f), 0, 1);
    }

    /** From the space of the machine to the world. */
    private static Vector3f place(TileAssemblyUnit t, Vector3f at, float angle) {
        BlockPos o = t.getPos();
        return new Vector3f(at).rotateY(angle).add(o.getX() + 0.5f, o.getY(), o.getZ() + 0.5f);
    }

}
