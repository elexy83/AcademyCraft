package cn.lambdalib2.particle;

import cn.lambdalib2.registry.mc.LL2EntityTypes;
import cn.lambdalib2.util.Color;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import cn.lambdalib2.util.entityx.handlers.Rigidbody;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/**
 * Port of LambdaLib2 Particle (client only entity).
 */
public final class Particle extends EntityAdvanced implements cn.lambdalib2.render.mc.IRenderPass, ISpriteEntity {

    public Identifier texture = null;
    public Color color = Colors.white();
    public float size = 1.0f;
    public boolean hasLight = false;
    public double gravity = 0.0;
    public boolean needRigidbody = true;
    public boolean customRotation = false;

    double creationTime;

    public int fadeInTime = 5;
    public int fadeTime;
    public int life = 10000000;

    float startAlpha;

    boolean updated;

    public Particle(EntityType<? extends Particle> type, World world) {
        super(type, world);
    }

    public Particle(World world) {
        this(LL2EntityTypes.PARTICLE, world);
    }

    public void fadeAfter(int life, int fadeTime) {
        this.life = life;
        this.fadeTime = fadeTime;
    }

    @Override
    public void tick() {
        super.tick();

        if (age > life) {
            int dt = age - life;
            float alpha = 1 - (float) dt / fadeTime;
            if (alpha < 0) {
                discard();
                alpha = 0;
            }
            color.setAlpha(Colors.f2i(alpha * startAlpha));
        } else if (age < fadeInTime) {
            color.setAlpha(Colors.f2i(startAlpha * ((float) age / fadeInTime)));
        } else {
            color.setAlpha(Colors.f2i(startAlpha));
        }

        setVelocity(getVelocity().add(0, -gravity, 0));
    }

    public void fromTemplate(Particle template) {
        this.texture = template.texture;
        this.color = new Color(template.color);
        this.size = template.size;
        this.hasLight = template.hasLight;
        this.fadeTime = template.fadeTime;
        this.life = template.life;
        this.gravity = template.gravity;
        this.needRigidbody = template.needRigidbody;
        this.fadeInTime = template.fadeInTime;
        this.customRotation = template.customRotation;
        this.updated = false;
    }

    @Override
    protected void onFirstUpdate() {
        updated = true;
        if (needRigidbody)
            this.addMotionHandler(new Rigidbody());
        creationTime = GameTimer.getTime();
        startAlpha = Colors.i2f(color.getAlpha());
    }

    public double getParticleLife() {
        return GameTimer.getTime() - creationTime;
    }

    public double getMaxLife() {
        return life;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
    }

    @Override
    public void updateSprite(Sprite s) {
        s.cullFace = false;
        s.height = s.width = size;
        s.texture = texture;
        s.color = color;
        s.hasLight = hasLight;
    }

    @Override
    public boolean needViewOptimize() {
        return false;
    }

    /** Forge render pass (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
