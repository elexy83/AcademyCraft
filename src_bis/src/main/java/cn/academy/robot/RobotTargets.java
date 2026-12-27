package cn.academy.robot;

import cn.academy.event.ability.CalcEvent;
import cn.lambdalib2.event.SubscribeEvent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The last entity each player attacked with an AC skill (server side): a skill attack is not the player's attack for
 * vanilla pets, so the security robots following him look here to join in, whatever his category.
 */
public final class RobotTargets {

    public static final RobotTargets INSTANCE = new RobotTargets();

    private RobotTargets() {}

    private record Hit(WeakReference<LivingEntity> target, long time) {}

    private static final Map<PlayerEntity, Hit> last = new WeakHashMap<>();

    @SubscribeEvent
    public void onSkillAttack(CalcEvent.SkillAttack evt) {
        if (evt.player != null && !evt.player.getWorld().isClient && evt.target instanceof LivingEntity living) {
            last.put(evt.player, new Hit(new WeakReference<>(living), evt.player.getWorld().getTime()));
        }
    }

    /** The living entity the player hit with a skill in the last ticks, if any. */
    @Nullable
    public static LivingEntity recentSkillTarget(PlayerEntity player, int ticks) {
        Hit hit = last.get(player);
        if (hit == null || player.getWorld().getTime() - hit.time > ticks) {
            return null;
        }
        LivingEntity target = hit.target.get();
        return target != null && target.isAlive() && target.getWorld() == player.getWorld() ? target : null;
    }

}
