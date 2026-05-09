package cn.academy.ability.vanilla.teleporter.passiveskill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Dim Folding Theorem — Teleporter level 1 passive. Reduces CP cost of teleportation skills. */
public class DimFoldingTheorem extends Skill {
    public static final DimFoldingTheorem INSTANCE = new DimFoldingTheorem();
    private DimFoldingTheorem() { super("dim_folding", 1); }

    @Environment(EnvType.CLIENT)
    @Override public void activate(ClientRuntime rt, int keyID) {
        // passive — no activation
    }
}
