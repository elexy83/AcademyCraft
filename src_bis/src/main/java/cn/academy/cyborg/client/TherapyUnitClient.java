package cn.academy.cyborg.client;

import cn.academy.client.sound.MachineSounds;
import cn.academy.cyborg.unit.TileTherapyUnit;
import cn.academy.enemy.sogiita.GunhaParticles;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** The Cyborg Therapy Units around (client only): their noise, the sparks of their tools; the patient sees himself from the front. */
final class TherapyUnitClient {

    private TherapyUnitClient() {}

    /** The machine that operates on this client's player, how he saw before. */
    @Nullable
    private static TileTherapyUnit filmed;
    private static Perspective before = Perspective.FIRST_PERSON;

    /** Every tick, the origin of a machine. */
    static void tick(TileTherapyUnit t) {
        t.sound = MachineSounds.update(t, t.sound, t.isWorking(), "machine.machine_work", 0.6f);
        World w = t.getWorld();
        if (w == null || !t.isWorking() || t.getBlockInfo() == null) {
            return;
        }
        if (t.progress >= 5) {
            t.mirrored = UnitArms.mirrored(t.slot);
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (filmed == null && mc.player != null && t.patient == mc.player.getId() && t.progress < TileTherapyUnit.BACK) {
            filmed = t;
            before = mc.options.getPerspective();
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
        }
        float angle = TherapyUnitRender.angle(t.getBlockInfo().getDir()) * MathHelper.RADIANS_PER_DEGREE;
        BlockPos o = t.getPos();
        Random r = w.getRandom();
        UnitArms.Pose pose = new UnitArms.Pose(), last = new UnitArms.Pose();
        for (int i = 0; i < UnitArms.COUNT; ++i) {
            UnitArms.pose(i, t.slot, t.mirrored, t.progress, w.getTime() % 24000, pose);
            int tool = UnitArms.tool(i, t.mirrored);
            if (pose.contact < 0.6f || tool == UnitArms.HAND) {
                continue;
            }
            UnitArms.pose(i, t.slot, t.mirrored, t.progress - 1, w.getTime() % 24000 - 1, last);
            Vector3f at = pose.at.fma(tool == UnitArms.LASER ? 0.07f : 0, pose.aim, new Vector3f()).rotateY(angle);
            double x = o.getX() + 0.5 + at.x, y = o.getY() + at.y, z = o.getZ() + 0.5 + at.z;
            if (last.contact < 0.6f) {   // it begins
                if (tool == UnitArms.LASER) {
                    w.playSound(x, y, z, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 0.18f, 2f, false);
                } else {
                    w.playSound(x, y, z, SoundEvents.BLOCK_GRINDSTONE_USE, SoundCategory.BLOCKS, 0.28f,
                            (tool == UnitArms.SAW ? 1.75f : 1.35f) + r.nextFloat() * 0.15f, false);
                }
            }
            ParticleEffect spark = tool == UnitArms.SAW ? GunhaParticles.spark(0xFFB45A, 0.05f) :
                    tool == UnitArms.DRILL ? GunhaParticles.spark(0xFFE6B0, 0.04f) : ParticleTypes.ELECTRIC_SPARK;
            for (int k = tool == UnitArms.SAW ? 3 : 1; k > 0; --k) {
                w.addParticle(spark, x, y, z, (r.nextFloat() - 0.5) * 0.22, r.nextFloat() * 0.14, (r.nextFloat() - 0.5) * 0.22);
            }
        }
    }

    /** Every tick: he sees as before once the operation is over, or if the machine is gone. */
    static void camera(MinecraftClient mc) {
        if (filmed != null && (mc.player == null || filmed.isRemoved() || !filmed.isWorking() || filmed.patient != mc.player.getId())) {
            if (mc.options.getPerspective() == Perspective.THIRD_PERSON_FRONT) {
                mc.options.setPerspective(before);
            }
            filmed = null;
        }
    }

}
