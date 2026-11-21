package cn.academy.ability.vanilla.generic.client.effect;

import cn.academy.Resources;
import cn.academy.entity.ACEntities;
import cn.academy.entity.LocalEntity;
import cn.lambdalib2.render.legacy.LegacyMesh;
import cn.lambdalib2.render.legacy.LegacyMeshUtils;
import cn.lambdalib2.render.legacy.SimpleMaterial;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.EntityLook;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.EntityType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;

import static cn.lambdalib2.render.legacy.GL11.*;

/**
 * class BloodSprayEffect of BloodSprayEffect.scala (client only): a blood stain on a block face.
 * <p>
 * The block's bounds (IBlockState#getBoundingBox of 1.12) are its outline shape's (a full block for an empty shape).
 * Kept from the original: "wall" textures for the top and bottom faces, "ground" ones for the sides.
 */
public class BloodSprayEffect extends LocalEntity implements IRenderPass {

    final BlockPos pos;
    final Direction dir;
    final int textureID = RandUtils.rangei(0, 10);
    final double size;
    final double rotation = RandUtils.ranged(0, 360);
    final double planeOffsetX, planeOffsetY;

    public BloodSprayEffect(EntityType<? extends BloodSprayEffect> type, World world) {
        super(type, world);
        pos = BlockPos.ORIGIN;
        dir = Direction.DOWN;
        size = 1;
        planeOffsetX = planeOffsetY = 0;
    }

    public BloodSprayEffect(World world, BlockPos pos, int side) {
        super(ACEntities.BLOOD_SPRAY, world);
        this.pos = pos;
        dir = Direction.values()[side];
        size = RandUtils.ranged(1.1, 1.4) * (side == 0 || side == 1 ? 1.0 : 0.8);
        planeOffsetX = random.nextGaussian() * 0.15;
        planeOffsetY = random.nextGaussian() * 0.15;

        ignoreCameraFrustum = true;
        // setSize(1.5f, 2.2f): dimensions of the entity type

        {
            BlockState blockState = world.getBlockState(pos);
            VoxelShape shape = blockState.getOutlineShape(world, pos);
            Box bounds = shape.isEmpty() ? new Box(0, 0, 0, 1, 1, 1) : shape.getBoundingBox();
            double dx = bounds.maxX - bounds.minX,
                dy = bounds.maxY - bounds.minY,
                dz = bounds.maxZ - bounds.minZ;
            double xm = m(bounds.minX, bounds.maxX),
                ym = m(bounds.minY, bounds.maxY),
                zm = m(bounds.minZ, bounds.maxZ);
            this.setPosition(
                pos.getX() + xm + dir.getOffsetX() * 0.51 * dx,
                pos.getY() + ym + dir.getOffsetY() * 0.51 * dy,
                pos.getZ() + zm + dir.getOffsetZ() * 0.51 * dz
            );
        }

        new EntityLook(dir).applyToEntity(this);
    }

    private static double m(double x, double y) {
        return (x + y) / 2;
    }

    /** onUpdate of 1.12 (without the base update) */
    @Override
    public void tick() {
        if (age > 1200 || getWorld().getBlockState(pos).getBlock() == Blocks.AIR) {
            discard();
        }
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

    public boolean isWall() {
        return dir == Direction.UP || dir == Direction.DOWN;
    }

    /** @RegEntityRender(classOf[BloodSprayEffect]) class BloodSprayRenderer */
    public static class BloodSprayRenderer extends LegacyEntityRender<BloodSprayEffect> {

        final Identifier[] tex_grnd = seq("grnd", 3);
        final Identifier[] tex_wall = seq("wall", 3);

        final LegacyMesh mesh = new LegacyMesh();
        final SimpleMaterial material = new SimpleMaterial(null);

        public BloodSprayRenderer(EntityRendererFactory.Context manager) {
            super(manager);
            LegacyMeshUtils.createBillboard(mesh, -.5, -.5, .5, .5);
        }

        private static Identifier[] seq(String name, int cnt) {
            Identifier[] ret = new Identifier[cnt];
            for (int x = 0; x < cnt; ++x) {
                ret[x] = Resources.getTexture("effects/blood_spray/" + name + "/" + x);
            }
            return ret;
        }

        @Override
        public void doRender(BloodSprayEffect eff, double x, double y, double z, float f1, float f2) {
            Identifier[] list = eff.isWall() ? tex_wall : tex_grnd;
            Identifier texture = list[eff.textureID % list.length];
            material.setTexture(texture);
            RenderUtils.loadTexture(texture);

            glDisable(GL_CULL_FACE);
            glPushMatrix();

            glTranslated(x, y, z);
            glRotatef(-eff.getYaw(), 0, 1, 0);
            glRotatef(-eff.getPitch(), 1, 0, 0);
            glTranslated(eff.planeOffsetX, eff.planeOffsetY, 0);
            glScaled(eff.size, eff.size, eff.size);
            glRotated(eff.rotation, 0, 0, 1);

            mesh.draw(material);

            glPopMatrix();
            glEnable(GL_CULL_FACE);
        }

    }

}
