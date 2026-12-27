package cn.academy.enemy.esper;

/**
 * The poses of the attacks of the rogue espers, shared by every power: each action of a power has one of them
 * (EsperPower#pose), and RogueEsperRender animates them the same way whatever the power.
 */
public enum EsperPose {
    /** No attack: the normal walk (hands in the pockets out of a fight). */
    NONE,
    /** Something gathers in the right hand held palm up, then the arm winds up over the head. */
    CHARGE,
    /** The right arm swings forward at the target (after CHARGE). */
    THROW,
    /** The right arm stretched at the target, the left hand on its wrist: a continuous jet. */
    CHANNEL,
    /** Both arms raised, the hands together above the head. */
    CHARGE_BOTH,
    /** Both arms swing forward at the target (after CHARGE_BOTH). */
    THROW_BOTH,
    /** The right arm sweeps horizontally, from the left to the right. */
    SWEEP,
    /** Both arms thrown down and back, the palms to the ground: a blast that launches him. */
    BLAST,
    /** The right palm held out to the ground, then raised over the head with what it lifts (then THROW). */
    LIFT,
    /** Both arms spread low, then raised wide with what they lift. */
    LIFT_BOTH,
    /** The arms raised wide, then swung at the target one after the other, four times (after LIFT_BOTH). */
    BARRAGE,
    /** Both palms drawn back, then thrust at the target. */
    PUSH,
    /** The right arm stretched at the target (EntityRogueEsper#getAim), as if it held it. */
    GRIP,
    /** The right arm brought down hard (after GRIP). */
    SLAM,
    /** The hands to the head, bent over: he lost his concentration. */
    STAGGER,
    /** Out of a fight (client only): the right hand in front of the chest, his power's trick over the palm. */
    TRICK
}
