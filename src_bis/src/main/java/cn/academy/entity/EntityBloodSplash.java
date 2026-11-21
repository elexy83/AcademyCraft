package cn.academy.entity;

import cn.academy.Resources;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.template.client.render.LegacyRenderIcon;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import static cn.lambdalib2.render.legacy.GL11.glDepthMask;

/**
 * @author WeAthFolD
 * <p>
 * (client only) setSize of the original set the width / height fields (the bounding box wasn't moved): the size is a
 * field, read by the renderer.
 */
public class EntityBloodSplash extends EntityAdvanced implements IRenderPass
{
    static Identifier[] SPLASH = Resources.getEffectSeq("blood_splash", 10);

    int frame;

    private float size;

    public EntityBloodSplash(EntityType<? extends EntityBloodSplash> type, World world) {
        super(type, world);
        ignoreCameraFrustum = true;
        setSize(RandUtils.rangef(0.8f, 1.3f));
    }

    public EntityBloodSplash(World world) {
        this(ACEntities.BLOOD_SPLASH, world);
    }

    public void setSize(float size) {
        this.size = size;
    }

    public float getSize() {
        return this.size;
    }

    @Override
    public void tick() {
        if (++frame == SPLASH.length) {
            discard();
        }
        super.tick();
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

    /* @RegEntityRender(EntityBloodSplash.class) */
    public static class SplashRenderer extends LegacyRenderIcon<EntityBloodSplash> {

        public SplashRenderer(EntityRendererFactory.Context manager) {
            super(manager, null);
            setSize(1.0f);
            this.color.set(213, 29, 29, 200);
        }

        @Override
        public void doRender(EntityBloodSplash entity, double x, double y, double z, float a, float b) {
            EntityBloodSplash splash = entity;
            icon = (SPLASH[MathUtils.clampi(0, SPLASH.length - 1, splash.frame)]);
            this.size = splash.getSize();

            glDepthMask(false);
            super.doRender(entity, x, y, z, a, b);
            glDepthMask(true);
        }

    }

}
