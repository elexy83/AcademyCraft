package cn.academy.ability.vanilla.teleporter;

import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.teleporter.passiveskill.DimFoldingTheorem;
import cn.academy.ability.vanilla.teleporter.passiveskill.SpaceFluctuation;
import cn.academy.ability.vanilla.teleporter.skill.*;

/**
 * Teleporter ability category — teleportation skills from threatening-tp up to flashing.
 * Original: CatTeleporter.java (Forge 1.12.2)
 */
public class CatTeleporter extends Category {

    public static final Skill
        dimFolding   = DimFoldingTheorem.INSTANCE,
        spaceFluct   = SpaceFluctuation.INSTANCE,
        markTP       = MarkTeleport.INSTANCE,
        locTP        = LocationTeleport.INSTANCE,
        penetrateTP  = PenetrateTeleport.INSTANCE,
        threateningTP= ThreateningTeleport.INSTANCE,
        shiftTP      = ShiftTeleport.INSTANCE,
        fleshRipping = FleshRipping.INSTANCE,
        flashing     = Flashing.INSTANCE;

    public CatTeleporter() {
        super("teleporter");
        setColorStyle(164, 164, 164, 145);

        threateningTP.setPosition(14, 42);
        dimFolding.setPosition(50, 75);
        penetrateTP.setPosition(60, 46);
        markTP.setPosition(70, 16);
        fleshRipping.setPosition(130, 12);
        locTP.setPosition(118, 50);
        shiftTP.setPosition(175, 47);
        spaceFluct.setPosition(160, 80);
        flashing.setPosition(220, 20);

        // Lv1
        addSkill(threateningTP);
        addSkill(dimFolding);
        // Lv2
        addSkill(penetrateTP);
        addSkill(markTP);
        // Lv3
        addSkill(fleshRipping);
        addSkill(locTP);
        // Lv4
        addSkill(shiftTP);
        addSkill(spaceFluct);
        // Lv5
        addSkill(flashing);

        VanillaCategories.addGenericSkills(this);

        // Deps
        dimFolding.setParent(threateningTP, 0.2f);
        penetrateTP.setParent(threateningTP, 0.5f);
        markTP.setParent(threateningTP, 0.4f);
        fleshRipping.setParent(markTP, 0.5f);
        fleshRipping.addSkillDep(penetrateTP, 0.5f);
        locTP.setParent(penetrateTP, 0.8f);
        locTP.addSkillDep(markTP, 0.8f);
        shiftTP.setParent(locTP, 0.5f);
        spaceFluct.setParent(shiftTP, 0.0f);
        flashing.setParent(shiftTP, 0.8f);
    }
}
