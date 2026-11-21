package cn.academy.entity;

import cn.academy.Resources;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.render.legacy.GL20;
import cn.lambdalib2.render.legacy.ShaderSimple;
import cn.lambdalib2.render.legacy.Tessellator;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.render.mc.LegacyEntityRender;
import cn.lambdalib2.util.Color;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.RenderUtils;
import cn.lambdalib2.util.ViewOptimize;
import cn.lambdalib2.util.ViewOptimize.IAssociatePlayer;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import cn.lambdalib2.util.entityx.EntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * @author WeAthFolD
 * <p>
 * 1.21: readEntityFromNBT of 1.12 killed the ball: it is discarded on its first tick.
 * Kept from the original: getSize compares seconds with milliseconds (the size stays 1).
 */
public class EntityMdBall extends EntityAdvanced implements IRenderPass
{
    private static final TrackedData<Integer> SPAWNER_ID = DataTracker.registerData(EntityMdBall.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> SUB_X = DataTracker.registerData(EntityMdBall.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> SUB_Y = DataTracker.registerData(EntityMdBall.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> SUB_Z = DataTracker.registerData(EntityMdBall.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> LIFE = DataTracker.registerData(EntityMdBall.class, TrackedDataHandlerRegistry.INTEGER);

    static final int MAX_TETXURES = 5;

    static final float RANGE_FROM = 0.8f, RANGE_TO = 1.3f;

    //Synced states
    PlayerEntity spawner;
    float subX = 0, subY = 0, subZ = 0;

    //Ctor init data
    int life = 50;

    //Client-side data
    int texID;

    double spawnTime;
    double lastTime;
    double burstTime = 0.4;
    float alphaWiggle = 0.8f;
    double accel;

    double offsetX, offsetY, offsetZ;

    private boolean loadedFromNbt;

    public EntityMdBall(PlayerEntity player) {
        this(player, 2333333, null);
    }

    public EntityMdBall(PlayerEntity player, int life) {
        this(player, life, null);
    }

    public EntityMdBall(PlayerEntity player, int life, final EntityCallback<EntityMdBall> callback) {
        super(ACEntities.MD_BALL, player.getWorld());
        this.spawner = player;

        // Calc the sub-offset
        float theta = -player.getYaw() / 180 * MathUtils.PI_F +
            RandUtils.rangef(-MathUtils.PI_F * 0.45f, MathUtils.PI_F * 0.45f);

        float range = RandUtils.rangef(RANGE_FROM, RANGE_TO);
        subX = MathHelper.sin(theta) * range;
        subZ = MathHelper.cos(theta) * range;

        subY = RandUtils.rangef(-1.2f, 0.2f);

        // Pos init
        updatePosition();

        this.life = life;

        this.executeAfter((EntityCallback<EntityMdBall>) Entity::discard, life);
        if(callback != null)
            this.executeAfter(callback, life - 2);
    }

    public EntityMdBall(EntityType<? extends EntityMdBall> type, World world) {
        super(type, world);
        spawnTime = GameTimer.getTime();
        ignoreCameraFrustum = true; // Small variation in render tick posupdate will cause problem
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(SPAWNER_ID, 0);
        builder.add(SUB_X, 0F);
        builder.add(SUB_Y, 0F);
        builder.add(SUB_Z, 0F);
        builder.add(LIFE, 0);
    }

    @Override
    public void onFirstUpdate() {
        if(!getWorld().isClient) {
            this.dataTracker.set(SPAWNER_ID, spawner.getId());
            this.dataTracker.set(SUB_X, subX);
            this.dataTracker.set(SUB_Y, subY);
            this.dataTracker.set(SUB_Z, subZ);
            this.dataTracker.set(LIFE, life);
        }
    }

    @Override
    public void tick() {
        if (loadedFromNbt) {
            discard();
            return;
        }
        super.tick();

        if(getWorld().isClient) {

            if(getSpawner() == null) {
                int eid = this.dataTracker.get(SPAWNER_ID);
                Entity e = getWorld().getEntityById(eid);
                if(e instanceof PlayerEntity) {
                    spawner = (PlayerEntity) e;
                }

            } else {
                if(subX == 0 && subY == 0 && subZ == 0) {
                    subX = this.dataTracker.get(SUB_X);
                    subY = this.dataTracker.get(SUB_Y);
                    subZ = this.dataTracker.get(SUB_Z);
                    life = this.dataTracker.get(LIFE);
                } else {
                    updatePosition();
                }
            }

        } else {

            updatePosition();

        }
    }

    public PlayerEntity getSpawner() {
        return spawner;
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {
        loadedFromNbt = true; // setDead()
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {}

    /* @SideOnly(Side.CLIENT) */
    private boolean updateRenderTick() {

        if(spawner == null || (subX == 0 && subY == 0 && subZ == 0))
            return false;

        final double maxAccel = 4;
        double time = GameTimer.getTime();
        double life = time - spawnTime;

        //Alpha wiggling
        if(lastTime != 0) {
            double dt = time - lastTime;
            if(random.nextInt(8) < 3) {
                accel = RandUtils.ranged(-maxAccel, maxAccel);
            }

            alphaWiggle += accel * dt;
            if(alphaWiggle > 1) alphaWiggle = 1;
            if(alphaWiggle < 0) alphaWiggle = 0;
        }
        lastTime = time;

        //Texture wiggling
        if(random.nextInt(8) < 2) {
            texID = random.nextInt(MAX_TETXURES);
        }

        //Surrounding
        float phase = (float) (life / 0.3f);
        offsetX = 0.03 * MathHelper.sin(phase);
        offsetZ = 0.03 * MathHelper.cos(phase);
        offsetY = 0.04 * MathHelper.cos((float) (phase * 1.4 + Math.PI / 3.5));

        updatePosition();

        return true;
    }

    private float getAlpha() {
        float lifeS = life * 0.05f;
        double time = GameTimer.getTime();
        float dt = (float) (time - spawnTime);

        final float blendTime = 0.15f;
        if(dt > lifeS - blendTime)
            return Math.max(0, MathUtils.lerpf(1, 0, (dt - (lifeS - blendTime)) / blendTime));
        if(dt > lifeS - burstTime)
            return MathUtils.lerpf(0.6f, 1.0f, (float) ((dt - (lifeS - burstTime)) / (burstTime - blendTime)) );
        if(dt < 0.3f)
            return MathUtils.lerpf(0, 0.6f, dt / 0.3f);
        return 0.6f;
    }

    private float getSize() {
        int lifeMS = life * 50;
        double time = GameTimer.getTime();
        double dt = time - spawnTime;

        if(dt > lifeMS - 100)
            return Math.max(0, MathUtils.lerpf(1.5f, 0, (float) (dt - (lifeMS - 100)) / 100));
        if(dt > lifeMS - 300)
            return MathUtils.lerpf(1, 1.5f, (float) (dt - (lifeMS - 300)) / 200);
        return 1;
    }

    private void updatePosition() {
        setPosition(
            spawner.getX() + subX,
            spawner.getY() + subY,
            spawner.getZ() + subZ
        );
    }

    /**
     * @RegEntityRender(EntityMdBall.class) @SideOnly(Side.CLIENT) (a RenderIcon in the original: its doRender is
     * {@link #iconDoRender}).
     */
    public static class R extends LegacyEntityRender<EntityMdBall> {

        Identifier[] textures;
        Identifier glowTexture;

        // RenderIcon
        protected Identifier icon;
        protected float size = 0.5F;
        protected boolean hasLight = false;
        public final Color color = Colors.white();
        protected float minTolerateAlpha = 0.0F;

        public R(EntityRendererFactory.Context manager) {
            super(manager);
            textures = Resources.getEffectSeq("mdball", MAX_TETXURES);
            glowTexture = Resources.getTexture("effects/mdball/glow");
            //this.minTolerateAlpha = 0.05f;
            this.shadowOpacity = 0;
        }

        R setSize(float s) {
            size = s;
            return this;
        }

        @Override
        public void doRender(EntityMdBall ent, double x, double y,
                double z, float par8, float par9) {
            if(RenderUtils.isInShadowPass()) {
                return;
            }

            if(!ent.updateRenderTick())
                return;

            PlayerEntity clientPlayer = MinecraftClient.getInstance().player;

            //HACK: Force set the render pos to prevent glitches
            {
                x = ent.getX() - clientPlayer.getX();
                y = ent.getY() - clientPlayer.getY() + 1.6;
                z = ent.getZ() - clientPlayer.getZ();
            }

            GL11.glDepthMask(false);

            GL11.glPushMatrix();
            {
                ShaderSimple.instance().useProgram();
                GL11.glTranslated(ent.offsetX, ent.offsetY, ent.offsetZ);

                float alpha = ent.getAlpha();
                float size = ent.getSize();

                //Glow texture
                this.color.setAlpha(Colors.f2i(alpha * (0.3f + ent.alphaWiggle * 0.7f)));
                this.icon = glowTexture;
                this.setSize(0.7f * size);
                iconDoRender(ent, x, y, z);

                //Core
                this.color.setAlpha(Colors.f2i(alpha * (0.8f + 0.2f * ent.alphaWiggle)));
                this.icon = textures[ent.texID];
                this.setSize(0.5f * size);
                iconDoRender(ent, x, y, z);
                GL20.glUseProgram(0);
            }
            GL11.glPopMatrix();
        }

        /** RenderIcon#doRender of LambdaLib2 */
        private void iconDoRender(EntityMdBall ent, double x, double y, double z) {
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glEnable(GL11.GL_RESCALE_NORMAL);
            GL11.glDisable(GL11.GL_CULL_FACE);
            if(!hasLight)
                GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glAlphaFunc(GL11.GL_GREATER, minTolerateAlpha);
            GL11.glPushMatrix(); {
                GL11.glTranslatef((float) x, (float) y, (float) z);
                GL11.glScalef(size, size, size);
                if(icon != null) RenderUtils.loadTexture(icon);

                Tessellator t = Tessellator.instance;
                float f4 = 1.0F;
                float f5 = 0.5F;
                float f6 = 0.25F;
                GL11.glRotatef(180F - renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
                GL11.glRotatef(-renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
                if(!hasLight)
                    GL11.setLightmapTextureCoords(240f, 240f);
                Colors.bindToGL(color);
                t.startDrawingQuads();
                if(ent instanceof IAssociatePlayer) {
                    ViewOptimize.fix((IAssociatePlayer) ent);
                }
                t.addVertexWithUV(0.0F - f5, 0.0F - f6, 0.0D, 0, 1);
                t.addVertexWithUV(f4 - f5, 0.0F - f6, 0.0D, 1, 1);
                t.addVertexWithUV(f4 - f5, f4 - f6, 0.0D, 1, 0);
                t.addVertexWithUV(0.0F - f5, f4 - f6, 0.0D, 0, 0);
                t.draw();
            } GL11.glPopMatrix();
            GL11.glDisable(GL11.GL_RESCALE_NORMAL);
            GL11.glEnable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_CULL_FACE);
        }

    }

}
