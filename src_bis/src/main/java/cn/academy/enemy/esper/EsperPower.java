package cn.academy.enemy.esper;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

/**
 * A power of the rogue espers (not part of the original mod). One instance per power, shared by every esper that has
 * it: the state (cooldowns, the action running) lives in EntityRogueEsper. The server side chooses and runs the
 * attacks, the client side draws their effects. A power numbers its actions (1 to 255, 0 = none); each one has a
 * generic pose (EsperPose), so that a new power reuses the same animations. The list: EsperPowers.
 */
public abstract class EsperPower {

    public final String id;

    protected EsperPower(String id) {
        this.id = id;
    }

    /** The kind of esper, for his name ("pyrokinetic"). */
    public Text kindName() {
        return Text.translatable("ac.rogue_esper.power." + id);
    }

    /** The color of his power (0xRRGGBB), for his spawn egg. */
    public abstract int color();

    public boolean isFireImmune() {
        return false;
    }

    /** The distance (blocks) the esper keeps from his target: nearer, he backs off; farther, he comes closer. */
    public abstract float minRange(EntityRogueEsper e);

    public abstract float maxRange(EntityRogueEsper e);

    /**
     * Server: no action is running and the target is alive. Starts an attack if one is ready
     * (EntityRogueEsper#startAction, or a punch at once).
     */
    public abstract void chooseAttack(EntityRogueEsper e, LivingEntity target, double dist, boolean canSee);

    /** Server: one tick of the running action (ticks since it started). Returns false when it is over. */
    public abstract boolean tickAction(EntityRogueEsper e, int action, int ticks, @Nullable LivingEntity target);

    /** How the esper moves during an action. */
    public Movement movement(int action) {
        return Movement.ROOTED;
    }

    /** FREE: as out of an action; SLOW: the same at half speed; ROOTED: he stands, turned to his target. */
    public enum Movement { FREE, SLOW, ROOTED }

    /** The pose of an action (both sides). */
    public abstract EsperPose pose(int action);

    /** How long an action lasts (ticks), for its pose. */
    public abstract int duration(EntityRogueEsper e, int action);

    /** Server: one of his punches landed. */
    public void onMeleeHit(EntityRogueEsper e, Entity target) {}

    /** Server: he was just hurt (EntityRogueEsper#getActionDamage: how much since his action started). */
    public void onHurt(EntityRogueEsper e) {}

    /** Client, every tick: the effects of the action running (0: none) and the ambient ones. */
    public void clientTick(EntityRogueEsper e, int action, int ticks) {}

    /** Client: whether his idle trick is a bit of the ground (EntityRogueEsper#clientPebble) floating over his palm. */
    public boolean playsWithPebble() {
        return false;
    }

    /** Client: what glows in his hands, or null. */
    @Nullable
    public HandGlow handGlow(EntityRogueEsper e, int action, float ticks) {
        return null;
    }

    /**
     * What glows in the hands (sizes in blocks, 0 = nothing): in the right hand, in the left hand, between both
     * hands. color: the halo's color, core: the heart's (0xRRGGBB).
     */
    public record HandGlow(float right, float left, float between, int color, int core) {}

}
