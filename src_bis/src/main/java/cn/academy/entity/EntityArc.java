package cn.academy.entity;

import cn.academy.client.render.util.ArcFactory;
import cn.academy.client.render.util.ArcFactory.Arc;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.EntityLook;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.ViewOptimize;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/**
 * An arc effect coming out of the player's hand (client only).
 * @author WeAthFolD
 */
public class EntityArc extends EntityAdvanced implements cn.lambdalib2.render.mc.IRenderPass, ViewOptimize.IAssociatePlayer {

    static final int GEN = 20;

    // Default patterns
    static Arc[] defaultPatterns = new Arc[GEN];
    static {
        ArcFactory fac = new ArcFactory();
        for (int i = 0; i < GEN; ++i) {
            defaultPatterns[i] = fac.generate(20);
        }
    }

    final Arc[] patterns;

    int[] iid;
    int n = 1;//RandUtils.rangei(1, 2);
    boolean show = true;

    public double
        showWiggle = .2,
        hideWiggle = .2,
        texWiggle = .5;

    public double length = 20.0;
    public boolean lengthFixed = true;
    public boolean viewOptimize = true;

    final PlayerEntity player;

    public EntityArc(EntityType<? extends EntityArc> type, World world) {
        super(type, world);
        player = null;
        patterns = defaultPatterns;
        iid = new int[n];
    }

    public EntityArc(PlayerEntity _player, Arc[] _patterns) {
        super(ACEntities.ARC, _player.getWorld());
        this.player = _player;
        // _player.eyeHeight: Forge's field, the default eye height (not the sneaking one)
        this.setPosition(player.getX(), player.getY() + PlayerEntity.DEFAULT_EYE_HEIGHT, player.getZ());
        new EntityLook(_player).applyToEntity(this);
        ignoreCameraFrustum = true;

        iid = new int[n];
        this.patterns = _patterns;
    }

    public EntityArc(PlayerEntity _player) {
        this(_player, defaultPatterns);
    }

    @Override
    public void tick() {
        super.tick();

        for (int i = 0; i < iid.length; ++i) {
            if (random.nextDouble() < texWiggle)
                iid[i] = random.nextInt(patterns.length);
        }

        if (show && random.nextDouble() < showWiggle) {
            show = !show;
        } else if (!show && random.nextDouble() < hideWiggle) {
            show = !show;
        }
    }

    public void setFromTo(double x0, double y0, double z0, double x1, double y1, double z1) {
        setPosition(x0, y0, z0);

        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        double dxzsq = dx * dx + dz * dz;
        setYaw((float) (-Math.atan2(dx, dz) * 180 / Math.PI));
        setPitch((float) (-Math.atan2(dy, Math.sqrt(dxzsq)) * 180 / Math.PI));

        length = MathUtils.distance(x0, y0, z0, x1, y1, z1);
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
    }

    public static class Renderer extends LegacyEntityRender<EntityArc> {

        public Renderer(EntityRendererFactory.Context renderManager) {
            super(renderManager);
        }

        @Override
        public void doRender(EntityArc arc, double x, double y, double z, float f, float g) {
            if (!arc.show)
                return;

            GL11.glPushMatrix();

            GL11.glTranslated(x, y, z);
            GL11.glRotatef(arc.getYaw() + 90, 0, -1, 0);
            GL11.glRotatef(arc.getPitch(), 0, 0, -1);

            if (arc.viewOptimize) {
                ViewOptimize.fix(arc);
            }

            if (arc.lengthFixed) {
                for (int i = 0; i < arc.n; ++i)
                    arc.patterns[arc.iid[i]].draw();
            } else {
                for (int i = 0; i < arc.n; ++i) {
                    arc.patterns[arc.iid[i]].draw(arc.length);
                }
            }

            GL11.glPopMatrix();
        }

        @Override
        protected Identifier getEntityTexture(EntityArc entity) {
            return null;
        }

    }

    @Override
    public PlayerEntity getPlayer() {
        return player;
    }

    /** Forge render pass (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
