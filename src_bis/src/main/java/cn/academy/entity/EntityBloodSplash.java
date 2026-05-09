package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.world.World;

/**
 * Client-side blood splash animation (frame sequence).
 * Plays 10-frame sequence then discards.
 * Original: EntityBloodSplash.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityBloodSplash extends LocalEntity {

    private static final int FRAMES = 10;

    public float size = 1.0f;
    private int frame = 0;

    public EntityBloodSplash(EntityType<?> type, World world) {
        super(type, world);
        size = 0.8f + (float)(Math.random() * 0.5f);
    }

    @Override
    public void tick() {
        super.tick();
        if (++frame >= FRAMES) discard();
    }

    public int getFrame() { return frame; }
}
