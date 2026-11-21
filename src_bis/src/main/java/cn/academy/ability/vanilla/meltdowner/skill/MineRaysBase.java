package cn.academy.ability.vanilla.meltdowner.skill;

import cn.academy.ability.Skill;
import net.minecraft.util.Identifier;

/**
 * @author WeAthFolD, KSkun
 * <p>
 * class MineRaysBase of MineRaysBase.scala. (particleTexture is never set in the original: null.)
 */
public abstract class MineRaysBase extends Skill {

    public Identifier particleTexture;
    public final String postfix;

    protected MineRaysBase(String _postfix, int atLevel) {
        super("mine_ray_" + _postfix, atLevel);
        postfix = _postfix;
    }

}
