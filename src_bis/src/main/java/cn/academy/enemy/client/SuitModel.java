package cn.academy.enemy.client;

/**
 * The detailed model of the HsPS-15 powered suit (client only), a {@link BoneModel} read from
 * assets/academy/models/entity/hsps15.bin, with its baked textures textures/entities/hsps15_[camouflage].png (the same
 * model, the same blotches, other colors): remodelled in Blender by tools/hsps15/suit_blender.py (its big round plates:
 * the anime's) on the skeleton of tools/hsps15/suit_model.py (after Haimura Kiyotaka's design sheets). Its materials.
 */
public final class SuitModel {

    private SuitModel() {}

    public static final int CAMO = 0, UNDER = 1, JOINT = 2, BOOT = 3, HELMET = 4, GUN = 5, GUN_LIGHT = 6, SOLE = 7,
            METAL = 8, BRASS = 9, MATERIALS = 10;

    /** The model, read on first use (null if it could not be read: the suits are then not drawn). */
    public static BoneModel get() {
        return BoneModel.get("hsps15");
    }

}
