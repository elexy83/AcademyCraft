package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.context.ClientContext;
import cn.academy.ability.context.RegClientContext;
import cn.academy.client.render.util.ACRenderingHelper;
import cn.academy.client.render.util.ArcPatterns;
import cn.academy.client.sound.ACSounds;
import cn.academy.client.sound.FollowEntitySound;
import cn.academy.entity.EntityArc;
import cn.academy.entity.EntitySurroundArc;
import cn.academy.entity.EntitySurroundArc.ArcType;
import cn.academy.support.EnergyBlockHelper;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.Debug;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

import static cn.academy.ability.api.AbilityAPIExt.*;
import static cn.academy.ability.vanilla.electromaster.skill.ChargingBlockContext.*;

/** Client only. */
@RegClientContext(ChargingContext.class)
public class ChargingContextC extends ClientContext {

    private final ChargingContext par;

    EntityArc arc = null;
    EntitySurroundArc surround = null;
    FollowEntitySound sound = null;
    boolean isItem = false;

    public ChargingContextC(ChargingContext par) {
        super(par);
        this.par = par;
    }

    @Listener(channel=MSG_EFFECT_START, side={Side.CLIENT})
    private void c_startEffects(boolean isItem) {
        if(!isItem) {
            arc = new EntityArc(player, ArcPatterns.chargingArc);
            arc.lengthFixed = false;
            arc.hideWiggle = 0.8;
            arc.showWiggle = 0.2;
            arc.texWiggle = 0.8;
            player.getWorld().spawnEntity(arc);

            surround = new EntitySurroundArc(player.getWorld(), player.getX(), player.getY(), player.getZ(), 1, 1)
                .setArcType(ArcType.NORMAL).setLife(100000);
            Debug.require(player.getWorld().spawnEntity(surround));

            sound = new FollowEntitySound(player, "em.charge_loop",SoundCategory.AMBIENT).setLoop().setVolume(0.3f);
            ACSounds.playClient(sound);
        } else {
            sound = new FollowEntitySound(player, "em.charge_loop",SoundCategory.AMBIENT).setLoop().setVolume(0.3f);
            ACSounds.playClient(sound);
            surround = new EntitySurroundArc(player);
            surround.setArcType(ArcType.THIN);
            surround.setLife(100000);
            Debug.require(player.getWorld().spawnEntity(surround));
        }

        this.isItem = isItem;
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void c_updateEffects() {
        if (isItem)
            return;
        // Perform raytrace
        RayTraceResult pos = Raytrace.traceLiving(player, par.distance);

        boolean good = false;
        if (pos != null && pos.typeOfHit == RayTraceResult.Type.BLOCK) {
            BlockEntity tile = player.getWorld().getBlockEntity(pos.getBlockPos());
            if (EnergyBlockHelper.isSupported(tile)) {
                good = true;
            }
        }

        // (An entity hit has no block position: like in the original, this throws and ends the listener)
        MovingObjectData mod = new MovingObjectData();
        if (pos != null) {
            mod.blockX = pos.getBlockPos().getX();
            mod.blockY = pos.getBlockPos().getY();
            mod.blockZ = pos.getBlockPos().getZ();
            mod.hitVec = pos.hitVec;
            mod.isEntity = pos.typeOfHit == RayTraceResult.Type.ENTITY;
            if (mod.isEntity)
                mod.entityEyeHeight = pos.entityHit.getStandingEyeHeight();
        } else {
            mod.isNull = true;
        }

        double x = 0d, y = 0d, z = 0d;
        if (!mod.isNull) {
            x = mod.hitVec.x;
            y = mod.hitVec.y;
            z = mod.hitVec.z;
            if (mod.isEntity) {
                y += mod.entityEyeHeight;
            }
        } else {
            Vec3d mo = VecUtils.add(player.getPos(), VecUtils.multiply(player.getRotationVector(), par.distance));
            x = mo.x;
            y = mo.y;
            z = mo.z;
        }
        if(arc != null) arc.setFromTo(player.getX(), player.getY() + ACRenderingHelper.getHeightFix(player), player.getZ(), x, y, z);

        if(surround != null) {
            if(good) {
                surround.updatePos(mod.blockX + 0.5, mod.blockY, mod.blockZ + 0.5);
                surround.draw = true;
            } else {
                surround.draw = false;
            }
        }
    }

    @Listener(channel=MSG_EFFECT_END, side={Side.CLIENT})
    private void c_endEffects(boolean isItem) {
        if(!isItem) {
            if (surround != null) surround.discard();
            if (arc != null) arc.discard();
            if (sound != null) sound.stop();
        } else {
            if (sound != null) sound.stop();
            if (surround != null) surround.discard();
        }
    }

}
