package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.entity.EntityMdRaySmall;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.NetworkS11n;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.SideUtils;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

public enum SBNetDelegate {
    INSTANCE;
    public static final String MSG_EFFECT = "eff";

    /** @StateEventCallback init(FMLInitializationEvent) */
    public static void init() {
        NetworkS11n.addDirectInstance(SBNetDelegate.INSTANCE);
    }

    /* @SideOnly(Side.CLIENT) */
    @Listener(channel = MSG_EFFECT, side = Side.CLIENT)
    private void hSpawnEffect(Vec3d start, Vec3d end) {
        // (SideUtils: the client player without loading client classes on a dedicated server)
        PlayerEntity player = SideUtils.getThePlayer();
        EntityMdRaySmall raySmall  = new EntityMdRaySmall(player.getWorld());
        raySmall.setFromTo(start, end);
        raySmall.viewOptimize = false;
        player.getWorld().spawnEntity(raySmall);
    }

}
