package cn.academy.ability;

/**
 * Public access to the package-private global ability switches of {@link AbilityPipeline}, for content outside this
 * package (Mental Out). Not part of the original mod.
 */
public final class AbilityPipelineAccess {

    private AbilityPipelineAccess() {}

    /** The "attackPlayer" option of academy.cfg: whether the skills are effective on players. */
    public static boolean canAttackPlayer() {
        return AbilityPipeline.canAttackPlayer();
    }

}
