package cn.academy.tutorial;

import cn.academy.Resources;
import cn.academy.tutorial.ACTutorial.Tag;
import cn.academy.tutorial.client.ViewGroupsImpl;
import cn.lambdalib2.util.Color;
import cn.lambdalib2.util.SideUtils;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.util.Identifier;

public final class ViewGroups {

    // This class used a SideOnly hack to make user be able to specify display on init without considering side only issue.
    // (1.21: the client implementations are in ViewGroupsImpl, only reached in a client environment.)

    private static final ViewGroup nothing = new ViewGroup() {
        @Override
        public Tag getTag() {
            return null;
        }
    };

    public static ViewGroup drawsBlock(Block block) {
        return drawsBlock(block, 0);
    }

    public static ViewGroup drawsBlock(Block block, int meta) {
        if (client()) return ViewGroupsImpl.drawsBlockImpl(block, meta);
        return nothing;
    }

    public static ViewGroup drawsItem(Item item) {
        return drawsItem(item, 0);
    }

    public static ViewGroup drawsItem(Item item, int metadata) {
        if (client()) return ViewGroupsImpl.drawsItemImpl(item, metadata);
        return nothing;
    }

    public static ViewGroup recipes(Item item) {
        if (client()) return ViewGroupsImpl.recipesImpl(item);
        return nothing;
    }

    public static ViewGroup recipes(Block block) {
        return recipes(block.asItem());
    }

    public static ViewGroup displayModel(
        String model,
        String textureName,
        Runnable transform
    ) {
        if (client()) return ViewGroupsImpl.displayModelImpl(model, textureName, transform);
        return nothing;
    }

    public static ViewGroup displayModel(String model, Runnable transform) {
        return displayModel(model, model, transform);
    }

    public static ViewGroup displayIcon(
            String icon,
            float dx, float dy,
            float scale, Color color) {
        Identifier icon_res = Resources.getTexture(icon);
        if (client()) return ViewGroupsImpl.displayIconImpl(icon_res, dx, dy, scale, color);
        // The original built the view on both sides (its drawing code was only reached on the client)
        return new ViewGroup() {
            @Override
            public Tag getTag() {
                return Tag.VIEW;
            }
        };
    }

    /** FMLCommonHandler.instance().getEffectiveSide() == Side.CLIENT (called at init) */
    private static boolean client() {
        return SideUtils.isClientEnvironment();
    }

    private ViewGroups() {}
}
