package cn.academy.ability.vanilla;

import cn.academy.ability.Category;
import cn.academy.ability.CategoryManager;
import cn.academy.ability.vanilla.electromaster.CatElectromaster;
import cn.academy.ability.vanilla.generic.GenericSkills;
import cn.academy.ability.vanilla.meltdowner.CatMeltdowner;
import cn.academy.ability.vanilla.teleporter.CatTeleporter;
import cn.academy.ability.vanilla.vecmanip.CatVecManip;

/**
 * Registers all four vanilla ability categories.
 * Called during AcademyCraft.onInitialize() before CategoryManager.finalizeRegistration().
 */
public final class VanillaCategories {

    public static CatElectromaster ELECTROMASTER;
    public static CatMeltdowner    MELTDOWNER;
    public static CatTeleporter    TELEPORTER;
    public static CatVecManip      VECMANIP;

    private VanillaCategories() {}

    public static void register() {
        ELECTROMASTER = new CatElectromaster();
        MELTDOWNER    = new CatMeltdowner();
        TELEPORTER    = new CatTeleporter();
        VECMANIP      = new CatVecManip();

        CategoryManager.INSTANCE.register(ELECTROMASTER);
        CategoryManager.INSTANCE.register(MELTDOWNER);
        CategoryManager.INSTANCE.register(TELEPORTER);
        CategoryManager.INSTANCE.register(VECMANIP);
    }

    /** Add generic cross-category skills to a category. */
    public static void addGenericSkills(Category category) {
        GenericSkills.addTo(category);
    }
}
