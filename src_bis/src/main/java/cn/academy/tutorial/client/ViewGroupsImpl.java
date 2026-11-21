package cn.academy.tutorial.client;

import cn.academy.Resources;
import cn.academy.item.ItemMeta;
import cn.academy.tutorial.ACTutorial.Tag;
import cn.academy.tutorial.ViewGroup;
import cn.academy.util.LocalHelper;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.render.mc.VanillaRenderCompat;
import cn.lambdalib2.render.obj.ObjLegacyRender;
import cn.lambdalib2.util.Color;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.HudUtils;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

import static cn.lambdalib2.render.legacy.GL11.*;

/**
 * Client implementations of {@link cn.academy.tutorial.ViewGroups} (its @SideOnly(CLIENT) methods in the original).
 */
public final class ViewGroupsImpl {

    private ViewGroupsImpl() {}

    public static ViewGroup displayIconImpl(Identifier icon_res, float dx, float dy, float scale, Color color) {
        return new ViewGroup() {
            @Override
            public Widget[] getSubViews() {
                return new Widget[] { withDraw(() -> {
                    RenderUtils.loadTexture(icon_res);
                    Colors.bindToGL(color);

                    glDepthFunc(GL_ALWAYS);
                    glPushMatrix();
                    glTranslatef(dx, dy, 0);
                    glScalef(scale, scale, 1);
                    HudUtils.rect(-.5, -.5, 1, 1);
                    glPopMatrix();
                    glDepthFunc(GL_LEQUAL);
                })};
            }

            @Override
            public Tag getTag() {
                return Tag.VIEW;
            }
        };
    }

    /**
     * 1.21: the recipes are data, known once in a world: the views are built when they are asked for (the original
     * built them at postInit).
     */
    public static ViewGroup recipesImpl(Item item) {
        return new ViewGroup() {
            ItemStack stack = new ItemStack(item, 1);

            @Override
            public Widget[] getSubViews() {
                return RecipeHandler.instance.recipeOfItem(item);
            }

            @Override
            public Tag getTag() {
                return Tag.CRAFT;
            }

            @Override
            public String getDisplayText() {
                return localCraft(stack);
            }
        };
    }

    /** @param transform CompTransform#doTransform of the original */
    public static ViewGroup displayModelImpl(String mdl, String texture, Runnable transform) {
        ObjLegacyRender model = Resources.getModel(mdl);
        Identifier res_tex = Resources.getTexture("models/" + texture);
        return new ViewGroup() {
            @Override
            public Widget[] getSubViews() {
                return new Widget[] { withDraw(() -> {
                    glPushMatrix();
                    glRotated((GameTimer.getAbsTime() / 50.0) % 360.0, 0, 1, 0);
                    transform.run();
                    RenderUtils.loadTexture(res_tex);
                    model.renderAll();
                    glPopMatrix();
                })};
            }

            @Override
            public Tag getTag() {
                return Tag.VIEW;
            }
        };
    }

    public static ViewGroup drawsBlockImpl(Block block, int metadata) {
        return new ViewGroup() {

            @Override
            public Widget[] getSubViews() {
                return new Widget[] { withDraw(() -> {
                    glCullFace(GL_BACK);
                    glTranslated(0.15, 0.1, -1);
                    glRotated((GameTimer.getAbsTime() / 80.0) % 360.0, 0, 1, 0);
                    glScaled(.8, .8, .8);
                    glTranslated(-.5, -.5, -.5);

                    // BlockRendererDispatcher#renderBlock(block.getDefaultState(), BlockPos.ORIGIN, mc.world, bb)
                    VanillaRenderCompat.renderBlockModel(block.getDefaultState());
                    glCullFace(GL_FRONT);
                })};
            }

            @Override
            public Tag getTag() {
                return Tag.VIEW;
            }
        };
    }

    public static ViewGroup drawsItemImpl(Item item, int metadata) {
        ItemStack stack = ItemMeta.stack(item, 1, metadata);
        return new ViewGroup() {

            @Override
            public Widget[] getSubViews() {
                return new Widget[] { withDraw(() -> {
                    glDepthFunc(GL_ALWAYS);
                    glTranslated(0.54, 0.5, 0);
                    glScaled(-1/16.0, -1/16.0, 1);
                    VanillaRenderCompat.renderItemIntoGUI(stack, 0, 0);
                    glDepthFunc(GL_LEQUAL);
                })};
            }

            @Override
            public Tag getTag() {
                return Tag.VIEW;
            }
        };
    }

    private static String localCraft(ItemStack stack) {
        return LocalHelper.root.getFormatted("ac.tutorial.crafting", stack.getName().getString());
    }

}
