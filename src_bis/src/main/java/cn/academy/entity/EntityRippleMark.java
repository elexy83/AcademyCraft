package cn.academy.entity;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.EntityType;
import net.minecraft.world.World;

/**
 * Client-side circular ripple marker drawn at a target position (e.g. JetEngine destination).
 * Color is configurable before spawning.
 * Original: EntityRippleMark.java (Forge 1.12.2)
 */
@Environment(EnvType.CLIENT)
public class EntityRippleMark extends LocalEntity {

    /** RGBA packed color, default white opaque. */
    public int color = 0xFFFFFFFF;
    public final long creationTimeMs = System.currentTimeMillis();

    public EntityRippleMark(EntityType<?> type, World world) {
        super(type, world);
    }

    /** Helper: set color from r,g,b,a components 0-255. */
    public void setColor(int r, int g, int b, int a) {
        color = ((r & 0xFF) << 24) | ((g & 0xFF) << 16) | ((b & 0xFF) << 8) | (a & 0xFF);
    }
}
