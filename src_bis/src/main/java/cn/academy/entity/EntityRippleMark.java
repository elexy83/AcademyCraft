package cn.academy.entity;

import cn.lambdalib2.util.Color;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.entityx.EntityAdvanced;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * A ripple mark on the ground (client only). Size 2x2 is given by its EntityType.
 */
public class EntityRippleMark extends EntityAdvanced implements cn.lambdalib2.render.mc.IRenderPass {

    public final Color color = Colors.white();
    public final double creationTime = GameTimer.getTime();

    /**
     * Port addition at the user's request (2026-11-13): the rings face the camera, as a target (used by Jet Engine).
     * The original's rings were always horizontal.
     */
    public boolean faceViewer = false;

    public EntityRippleMark(EntityType<? extends EntityRippleMark> type, World world) {
        super(type, world);
    }

    public EntityRippleMark(World world) {
        this(ACEntities.RIPPLE_MARK, world);
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound tag) {}

    @Override
    protected void writeCustomDataToNbt(NbtCompound tag) {}

    /** Forge render pass (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
