package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.vanilla.electromaster.CatElectromaster;
import cn.academy.datapart.AbilityData;
import cn.lambdalib2.util.RayTraceResult;
import net.minecraft.block.Block;
import net.minecraft.world.World;

/**
 * @author WeAthFolD, KSkun
 */
public class MagMovement extends Skill {

    public static final double ACCEL = 0.08d;

    public static final String SOUND = "em.move_loop";

    public static final MagMovement INSTANCE = new MagMovement();

    private MagMovement() {
        super("mag_movement", 2);
    }

    public static int getMaxDistance(AbilityData data) { return 25; }

    public static Target toTarget(AbilityData aData, World world, RayTraceResult pos) {
        if(pos.typeOfHit == RayTraceResult.Type.BLOCK) {
            Block block = world.getBlockState(pos.getBlockPos()).getBlock();
            if(aData.getSkillExp(INSTANCE) < 0.6f && !CatElectromaster.isMetalBlock(block)) { return null; }
            if(!CatElectromaster.isWeakMetalBlock(block) && !CatElectromaster.isMetalBlock(block)) { return null; }
            return new PointTarget(pos.hitVec.x, pos.hitVec.y, pos.hitVec.z);
        } else {
            if(pos.entityHit != null && CatElectromaster.isEntityMetallic(pos.entityHit)) {
                return new EntityTarget(pos.entityHit);
            }
            return null;
        }
    }

    @Override
    public void activate(ClientRuntime rt, int keyid) {
        activateSingleKey(rt, keyid, p -> new MovementContext(p));
    }

}
