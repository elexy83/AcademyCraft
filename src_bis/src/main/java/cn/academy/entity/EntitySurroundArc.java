package cn.academy.entity;

import cn.academy.client.render.util.ArcFactory;
import cn.academy.client.render.util.ArcFactory.Arc;
import cn.academy.client.render.util.CubePointFactory;
import cn.academy.client.render.util.IPointFactory;
import cn.academy.client.render.util.SubArcHandler;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/**
 * Spawns surrounding arcs around an entity or a point (client only).
 * @author WeAthFolD
 */
public class EntitySurroundArc extends EntityAdvanced implements cn.lambdalib2.render.mc.IRenderPass {

    static final int TEMPLATES = 15;

    static {
        ArcFactory factory = new ArcFactory();
        factory.widthShrink = 0.9;
        factory.maxOffset = 0.8;
        factory.passes = 3;
        factory.width = 0.2;
        factory.branchFactor = 0.7;

        ArcType.THIN.templates = factory.generateList(10, 1.5, 2);

        factory.width = 0.3;
        ArcType.NORMAL.templates = factory.generateList(10, 3, 4);

        factory.passes = 3;
        factory.width = 0.35;
        factory.maxOffset = 1.2;
        factory.branchFactor = 0.45;
        ArcType.BOLD.templates = factory.generateList(10, 3.5, 4.5);
    }

    public enum ArcType {
        THIN(4), NORMAL(6), BOLD(5);

        public Arc[] templates;
        public int count;

        ArcType(int _count) {
            count = _count;
        }
    }

    private ArcType arcType = ArcType.BOLD;

    private final PosObject pos;

    public boolean draw = true;

    public int life = 100;

    SubArcHandler arcHandler;
    IPointFactory pointFactory;

    public EntitySurroundArc(EntityType<? extends EntitySurroundArc> type, World world) {
        super(type, world);
        pos = null;
        ignoreCameraFrustum = true;
    }

    public EntitySurroundArc(Entity follow) {
        this(follow, 1.3);
    }

    public EntitySurroundArc(Entity follow, double sizeMultiplyer) {
        this(ACEntities.SURROUND_ARC, follow, sizeMultiplyer);
    }

    protected EntitySurroundArc(EntityType<? extends EntitySurroundArc> type, Entity follow, double sizeMultiplyer) {
        super(type, follow.getWorld());
        ignoreCameraFrustum = true;
        pos = new EntityPos(follow);
        setPosition(follow.getX(), follow.getY(), follow.getZ());

        pointFactory = new CubePointFactory(
            follow.getWidth() * sizeMultiplyer,
            follow.getHeight() * sizeMultiplyer,
            follow.getWidth() * sizeMultiplyer).setCentered(true);
    }

    public EntitySurroundArc(World world, double x, double y, double z, double wl, double h) {
        super(ACEntities.SURROUND_ARC, world);
        ignoreCameraFrustum = true;
        setPos(x, y, z);
        pos = new ConstPos(x, y, z);

        pointFactory = new CubePointFactory(wl, h, wl).setCentered(true);
    }

    public void updatePos(double x, double y, double z) {
        pos.x = x;
        pos.y = y;
        pos.z = z;
    }

    public EntitySurroundArc setArcType(ArcType type) {
        arcType = type;
        return this;
    }

    public EntitySurroundArc setLife(int life) {
        this.life = life;
        return this;
    }

    @Override
    public void onFirstUpdate() {
        arcHandler = new SubArcHandler(arcType.templates);
        arcHandler.frameRate = 0.6;
        arcHandler.switchRate = 0.7;
        doGenerate();
    }

    protected void doGenerate() {
        for (int i = 0; i < arcType.count; ++i) {
            // (unused random direction, kept from the original)
            double yaw = random.nextDouble() * Math.PI * 2;
            double pitch = random.nextDouble() * Math.PI;

            double y = Math.sin(pitch),
                zz = Math.sqrt(1 - y * y),
                x = zz * Math.sin(yaw),
                z = zz * Math.cos(yaw);

            arcHandler.generateAt(pointFactory.next());
        }
    }

    @Override
    public void tick() {
        if (pos == null) {
            discard();
            return;
        }

        super.tick();
        if (arcHandler.isEmpty())
            doGenerate();
        arcHandler.tick();

        pos.tick();
        setPosition(pos.x, pos.y, pos.z);
        setYaw(pos.yaw);
        setPitch(pos.pitch);

        if (age == life)
            discard();
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {}

    private abstract class PosObject {
        double x, y, z;
        float yaw, pitch;

        void tick() {}
    }

    public static class Renderer extends LegacyEntityRender<EntitySurroundArc> {

        public Renderer(EntityRendererFactory.Context renderManager) {
            super(renderManager);
        }

        @Override
        public void doRender(EntitySurroundArc esa, double x, double y, double z, float a, float b) {
            if (esa.draw && esa.arcHandler != null) {
                GL11.glPushMatrix();
                GL11.glTranslated(x, y, z);
                GL11.glRotatef(-esa.getYaw(), 0, 1, 0);
                esa.arcHandler.drawAll();
                GL11.glPopMatrix();
            }
        }

        @Override
        protected Identifier getEntityTexture(EntitySurroundArc entity) {
            return null;
        }

    }

    private class EntityPos extends PosObject {
        final Entity entity;
        final boolean isPlayer;

        public EntityPos(Entity e) {
            entity = e;
            isPlayer = e instanceof PlayerEntity && e.equals(MinecraftClient.getInstance().player);
        }

        @Override
        void tick() {
            x = entity.getX();
            y = entity.getY();
            z = entity.getZ();
            yaw = entity instanceof LivingEntity ? ((LivingEntity) entity).getHeadYaw() : entity.getYaw();
            pitch = entity.getPitch();
        }
    }

    private class ConstPos extends PosObject {
        public ConstPos(double _x, double _y, double _z) {
            x = _x;
            y = _y;
            z = _z;
        }
    }

    /** Forge render pass (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
