package cn.academy.assembly.client;

import cn.academy.Resources;
import cn.academy.assembly.AssemblyData;
import cn.academy.assembly.AssemblyRecipe;
import cn.academy.assembly.AssemblyRecipe.Category;
import cn.academy.assembly.AssemblyRecipe.Part;
import cn.academy.assembly.unit.ContainerAssemblyUnit;
import cn.academy.assembly.unit.TileAssemblyUnit;
import cn.academy.core.client.ui.InventoryPage;
import cn.academy.core.client.ui.TechUI;
import cn.academy.core.client.ui.TechUI.ContainerUI;
import cn.academy.core.client.ui.TechUI.Page;
import cn.academy.core.client.ui.WirelessPage;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.cgui.event.FrameEvent;
import cn.lambdalib2.render.font.IFont;
import cn.lambdalib2.render.font.IFont.FontAlign;
import cn.lambdalib2.render.font.IFont.FontOption;
import cn.lambdalib2.render.legacy.GL11;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.I18n;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * The screen of the Precision Assembly Unit (client only, see ASSEMBLY_UNIT.md), in the style of AcademyCraft's machines. First
 * page: everything it can make on the left (dark with a padlock: the plan is missing); on the right the object chosen, its
 * ingredients with how many there are, its energy, its time, the button that starts it, the one that copies its plan for somebody
 * else; or who carries its plan. Then its reserve and the player's inventory, then the wireless network. The lines of the pages:
 * tools/assembly/gui.py.
 */
public final class GuiAssemblyUnit {

    private GuiAssemblyUnit() {}

    public static ContainerUI apply(ContainerAssemblyUnit container) {
        return new AssemblyScreen(container);
    }

    private static String local(String key) {
        return I18n.translateToLocal("ac.gui.assembly_unit." + key);
    }

    private static final int WHITE = 0xFFFFFFFF, CYAN = 0xFF74EBFF, SOFT = 0xFFAFC0D0, AMBER = 0xFFFFB45A, GREEN = 0xFF7FF0A8, RED = 0xFFFF8A70,
            GREY = 0xFF7C8894, DARK = 0xFF1C212B;

    /** The first page: without the player's inventory, the list and the object chosen are drawn by the screen. */
    private static Page page() {
        Widget w = InventoryPage.apply("assembly_unit_list").window();
        w.getWidget("ui_inv").transform.doesDraw = false;
        return new Page("craft", w);
    }

    /** What was chosen the last time. */
    @Nullable
    private static Identifier last;

    private static final class AssemblyScreen extends ContainerUI {

        /** The list: its corner on the page, its height, its cells; the object chosen: its left side, its width. */
        private static final int X = 7, Y = 8, H = 172, CELL = 18, COLUMNS = 4, HEADER = 10, RIGHT = 91, WIDTH = 78;
        /** The ingredients; the buttons. */
        private static final int LINES = 76, LINE = 10, BUTTON_Y = 166, BUTTON_H = 13, COPY = 15;

        private final ContainerAssemblyUnit box;
        private final TileAssemblyUnit tile;
        private final List<AssemblyRecipe> recipes;
        /** Where each recipe is in the list, where each section begins. */
        private final int[] cellX, cellY, sectionY = new int[Category.values().length];
        private int height, scroll, selected;
        /** Whether its ingredients are there, the last time this was looked at. */
        private final boolean[] ready;
        private long looked = -1;

        AssemblyScreen(ContainerAssemblyUnit container) {
            super(container, page(), InventoryPage.apply("assembly_unit"), WirelessPage.userPage(container.tile));
            box = container;
            tile = container.tile;
            recipes = AssemblyRecipe.all(container.player.getWorld());
            int n = recipes.size();
            cellX = new int[n];
            cellY = new int[n];
            ready = new boolean[n];
            Arrays.fill(sectionY, -1);
            int column = 0;
            for (int i = 0; i < n; ++i) {
                Category c = recipes.get(i).category();
                if (i == 0 || recipes.get(i - 1).category() != c) {
                    if (i > 0) {
                        height += CELL;
                    }
                    sectionY[c.ordinal()] = height;
                    height += HEADER;
                    column = 0;
                } else if (column == COLUMNS) {
                    height += CELL;
                    column = 0;
                }
                cellX[i] = column++ * CELL + 1;
                cellY[i] = height + 1;
                if (recipes.get(i).object().equals(last)) {
                    selected = i;
                }
            }
            height += CELL;
            show(selected);

            infoPage.histogram(TechUI.histEnergy(tile::getEnergy, tile.getMaxEnergy())).sepline("info");
            infoPage.element(line(this::state, () -> tile.isStarving() || tile.isBlocked() ? AMBER : tile.isWorking() ? CYAN : GREEN));
            infoPage.blank(2).element(line(() -> tile.job() == null ? "" : tile.job().making().getName().getString(), () -> WHITE));
            infoPage.blank(2).element(line(() -> tile.queued() < 2 ? "" : local("waiting") + " " + (tile.queued() - 1), () -> SOFT));
            infoPage.blank(2).element(line(() -> tile.getStack(TileAssemblyUnit.OUTPUT).isEmpty() ? "" : local("on_table"), () -> SOFT));
        }

        /** A line of the information panel. */
        private static Widget line(Supplier<String> text, Supplier<Integer> color) {
            TextBox t = Resources.newTextBox(new FontOption(8));
            Widget w = new Widget(92, 9).pos(6, 0);
            w.addComponent(t);
            w.listen(FrameEvent.class, () -> {
                t.content = fit(text.get(), 90, 8);
                t.option.color = Colors.fromHexColor(color.get());
            });
            return w;
        }

        private String state() {
            TileAssemblyUnit.Job j = tile.job();
            return local(tile.isStarving() ? "no_energy" : tile.isBlocked() ? "blocked" : j == null ? "ready" : "working")
                    + (j != null && tile.isWorking() && !tile.isStarving() ? " " + Math.min(100, tile.progress * 100 / j.time()) + " %" : "");
        }

        private boolean choosing() {
            return main.currentPage().id().equals("craft");
        }

        private boolean known(int i) {
            return AssemblyData.canMake(box.player, recipes.get(i));
        }

        /** Whether an object can be copied: somebody else may want its plan. */
        private boolean copies(int i) {
            return recipes.get(i).needsPlan() && known(i);
        }

        /** The list shows this recipe. */
        private void show(int i) {
            if (i < cellY.length) {
                if (cellY[i] - scroll < HEADER) {
                    scroll = cellY[i] - HEADER;
                } else if (cellY[i] + CELL - scroll > H) {
                    scroll = cellY[i] + CELL - H;
                }
            }
            scroll = MathHelper.clamp(scroll, 0, Math.max(0, height - H));
        }

        private void choose(int i) {
            selected = i;
            last = recipes.get(i).object();
            show(i);
            click(1.4f);
        }

        private void click(float pitch) {
            client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.25f));
        }

        // ---- What the mouse is on

        private static boolean in(double mx, double my, int x0, int y0, int w, int h) {
            return mx >= x0 && my >= y0 && mx < x0 + w && my < y0 + h;
        }

        private int cell(double mouseX, double mouseY) {
            double mx = mouseX - x - X, my = mouseY - y - Y;
            for (int i = 0; i < cellX.length && my >= 0 && my < H; ++i) {
                if (in(mx, my + scroll, cellX[i] - 1, cellY[i] - 1, CELL, CELL)) {
                    return i;
                }
            }
            return -1;
        }

        /** The ingredient of the object chosen (-1: none). */
        private int ingredient(double mouseX, double mouseY) {
            if (!known(selected) || !in(mouseX - x, mouseY - y, RIGHT, LINES, WIDTH, LINE * recipes.get(selected).parts().size())) {
                return -1;
            }
            return (int) ((mouseY - y - LINES) / LINE);
        }

        private int makeWidth() {
            return copies(selected) ? WIDTH - COPY - 3 : WIDTH;
        }

        private boolean onMake(double mouseX, double mouseY) {
            return known(selected) && in(mouseX - x, mouseY - y, RIGHT, BUTTON_Y, makeWidth(), BUTTON_H);
        }

        private boolean onCopy(double mouseX, double mouseY) {
            return copies(selected) && in(mouseX - x, mouseY - y, RIGHT + WIDTH - COPY, BUTTON_Y, COPY, BUTTON_H);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (choosing() && button == 0 && !recipes.isEmpty()) {
                int c = cell(mouseX, mouseY);
                if (c >= 0) {
                    choose(c);
                    return true;
                }
                int k = ingredient(mouseX, mouseY);
                if (k >= 0) {   // an ingredient that the machine makes too
                    for (int i = 0; i < recipes.size(); ++i) {
                        if (recipes.get(selected).parts().get(k).ingredient().test(recipes.get(i).result())) {
                            choose(i);
                            break;
                        }
                    }
                    return true;
                }
                boolean copy = onCopy(mouseX, mouseY);
                if (copy || onMake(mouseX, mouseY)) {
                    int now = now(recipes.get(selected));
                    if (box.refusal(recipes.get(selected), copy) == null && now >= 0) {
                        client.interactionManager.clickButton(handler.syncId, ContainerAssemblyUnit.button(now, copy));
                        click(1);
                        looked = -1;
                    }
                    return true;
                }
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        /** Where a recipe is in the list the server reads (it changes when the recipes are loaded again), -1 if it is gone. */
        private int now(AssemblyRecipe r) {
            List<AssemblyRecipe> all = AssemblyRecipe.all(box.player.getWorld());
            for (int i = 0; i < all.size(); ++i) {
                if (all.get(i).object().equals(r.object())) {
                    return i;
                }
            }
            return -1;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double across, double amount) {
            if (choosing() && in(mouseX - x, mouseY - y, 0, 0, RIGHT, Y + H)) {
                scroll = MathHelper.clamp(scroll - (int) Math.signum(amount) * CELL, 0, Math.max(0, height - H));
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, across, amount);
        }

        // ---- Drawing

        @Override
        public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            super.render(ctx, mouseX, mouseY, delta);
            if (!choosing() || recipes.isEmpty()) {
                return;
            }
            long now = Util.getMeasuringTimeMs();
            if (looked < 0 || now - looked > 400) {
                looked = now;
                for (int i = 0; i < ready.length; ++i) {
                    ready[i] = known(i) && box.refusal(recipes.get(i), false) == null;
                }
            }
            ctx.getMatrices().push();
            ctx.getMatrices().translate(x, y, 0);
            list(ctx, cell(mouseX, mouseY));
            object(ctx, mouseX, mouseY, now);
            ctx.getMatrices().pop();
            tooltip(ctx, mouseX, mouseY);
        }

        /** The mod's font, after what was drawn before. */
        private static void text(DrawContext ctx, String s, float x, float y, float size, FontAlign align, int color) {
            ctx.draw();
            GL11.pushContext(ctx.getMatrices());
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            Resources.font().draw(s, x, y, new FontOption(size, align, Colors.fromHexColor(color)));
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.popContext();
        }

        /** Cuts a text that is too long. */
        private static String fit(String s, float width, float size) {
            IFont font = Resources.font();
            FontOption o = new FontOption(size);
            if (font.getTextWidth(s, o) <= width) {
                return s;
            }
            while (s.length() > 1 && font.getTextWidth(s + "...", o) > width) {
                s = s.substring(0, s.length() - 1);
            }
            return s.stripTrailing() + "...";
        }

        /** Its words on as many lines as needed. */
        private static List<String> wrap(String s, float width, float size) {
            IFont font = Resources.font();
            FontOption o = new FontOption(size);
            List<String> l = new ArrayList<>();
            String line = "";
            for (String word : s.split(" ")) {
                String longer = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && font.getTextWidth(longer, o) > width) {
                    l.add(line);
                    line = word;
                } else {
                    line = longer;
                }
            }
            l.add(line);
            return l;
        }

        /** An item; known: not only its shadow. */
        private static void icon(DrawContext ctx, ItemStack s, float px, float py, float scale, boolean known) {
            ctx.getMatrices().push();
            ctx.getMatrices().translate(px, py, 0);
            ctx.getMatrices().scale(scale, scale, 1);
            if (!known) {   // pale and cold, but still itself
                ctx.setShaderColor(0.40f, 0.50f, 0.62f, 1);
            }
            ctx.drawItem(s, 0, 0);
            if (!known) {
                ctx.setShaderColor(1, 1, 1, 1);
            }
            ctx.getMatrices().pop();
        }

        /** Above the items (they are drawn 150 units nearer). */
        private static void above(DrawContext ctx, Runnable r) {
            ctx.getMatrices().push();
            ctx.getMatrices().translate(0, 0, 260);
            r.run();
            ctx.getMatrices().pop();
        }

        /** A padlock, 7 pixels wide. */
        private static void padlock(DrawContext ctx, int px, int py, int color) {
            above(ctx, () -> {
                ctx.fill(px, py + 3, px + 7, py + 8, color);
                ctx.fill(px + 1, py + 1, px + 2, py + 3, color);
                ctx.fill(px + 5, py + 1, px + 6, py + 3, color);
                ctx.fill(px + 2, py, px + 5, py + 1, color);
                ctx.fill(px + 3, py + 5, px + 4, py + 7, DARK);
            });
        }

        private void list(DrawContext ctx, int over) {
            ctx.enableScissor(x + X - 1, y + Y, x + X + COLUMNS * CELL + 2, y + Y + H);
            for (Category c : Category.values()) {
                int py = Y + sectionY[c.ordinal()] - scroll;
                if (sectionY[c.ordinal()] >= 0 && py > Y - HEADER && py < Y + H) {
                    text(ctx, c.getName().getString(), X, py, 7, FontAlign.LEFT, CYAN);
                    ctx.fill(X, py + HEADER - 2, X + COLUMNS * CELL, py + HEADER - 1, 0x5074EBFF);
                }
            }
            for (int i = 0; i < cellX.length; ++i) {
                int px = X + cellX[i], py = Y + cellY[i] - scroll;
                if (py < Y - CELL || py > Y + H) {
                    continue;
                }
                ctx.fill(px, py, px + 16, py + 16, i == selected ? 0x5574EBFF : i == over ? 0x45FFFFFF : 0x22FFFFFF);
                icon(ctx, recipes.get(i).result(), px, py, 1, known(i));
                if (!known(i)) {   // a padlock in its corner
                    above(ctx, () -> ctx.fill(px + 9, py + 8, px + 17, py + 17, DARK));
                    padlock(ctx, px + 9, py + 8, 0xFFB8C6D4);
                } else if (ready[i]) {   // everything is there
                    above(ctx, () -> {
                        ctx.fill(px + 12, py + 12, px + 16, py + 16, DARK);
                        ctx.fill(px + 13, py + 13, px + 16, py + 16, GREEN);
                    });
                }
                if (i == selected) {
                    above(ctx, () -> ctx.drawBorder(px - 1, py - 1, 18, 18, CYAN));
                }
            }
            ctx.disableScissor();
            if (height > H) {   // how far it is scrolled
                int bar = Math.max(12, H * H / height), at = Y + (H - bar) * scroll / (height - H);
                ctx.fill(X + COLUMNS * CELL + 3, at, X + COLUMNS * CELL + 4, at + bar, 0x80FFFFFF);
            }
        }

        private void object(DrawContext ctx, int mouseX, int mouseY, long now) {
            AssemblyRecipe r = recipes.get(selected);
            boolean known = known(selected);
            float middle = RIGHT + WIDTH / 2f;
            List<String> name = wrap(r.result().getName().getString(), WIDTH, 9);
            for (int k = 0; k < Math.min(2, name.size()); ++k) {
                text(ctx, fit(name.get(k), WIDTH, 9), middle, (name.size() > 1 ? 7 : 11) + 9 * k, 9, FontAlign.CENTER, known ? WHITE : SOFT);
            }
            icon(ctx, r.result(), middle - 19.2f, 28 + MathHelper.sin(now % 100000 / 700f), 2.4f, known);
            if (r.result().getCount() > 1) {
                text(ctx, "x" + r.result().getCount(), RIGHT + WIDTH - 6, 58, 8, FontAlign.RIGHT, WHITE);
            }
            if (!known) {
                locked(ctx, r, middle);
                return;
            }
            int line = ingredient(mouseX, mouseY);
            for (int k = 0; k < r.parts().size(); ++k) {
                Part p = r.parts().get(k);
                ItemStack s = p.example(now / 1000);
                int py = LINES + LINE * k, have = box.count(p.ingredient());
                if (k == line) {
                    ctx.fill(RIGHT, py, RIGHT + WIDTH, py + LINE, 0x30FFFFFF);
                }
                icon(ctx, s, RIGHT, py + 1, 0.5f, true);
                if (p.count() > 1) {   // how many it takes, on the icon like a stack (how many there are: in its tooltip)
                    above(ctx, () -> text(ctx, String.valueOf(p.count()), RIGHT + 10, py + 4.5f, 5.5f, FontAlign.RIGHT, WHITE));
                }
                text(ctx, fit(s.getName().getString(), WIDTH - 12, 7), RIGHT + 12, py + 1.5f, 7, FontAlign.LEFT, have >= p.count() ? GREEN : RED);
            }
            text(ctx, String.format("%,d IF", r.energy()).replace(',', ' ') + "  -  " + MathHelper.ceil(r.time() / 20f) + " s",
                    middle, BUTTON_Y - 9, 7, FontAlign.CENTER, SOFT);
            boolean can = box.refusal(r, false) == null;
            button(ctx, RIGHT, makeWidth(), can, onMake(mouseX, mouseY));
            text(ctx, local("make"), RIGHT + makeWidth() / 2f, BUTTON_Y + 2.5f, 8, FontAlign.CENTER, can ? WHITE : GREY);
            if (copies(selected)) {
                can = box.refusal(r, true) == null;
                button(ctx, RIGHT + WIDTH - COPY, COPY, can, onCopy(mouseX, mouseY));
                int px = RIGHT + WIDTH - COPY + 4, c = can ? WHITE : GREY;   // two sheets
                ctx.drawBorder(px, BUTTON_Y + 2, 5, 7, c);
                ctx.fill(px + 2, BUTTON_Y + 4, px + 8, BUTTON_Y + 11, DARK);
                ctx.drawBorder(px + 2, BUTTON_Y + 4, 6, 7, c);
            }
        }

        private static void button(DrawContext ctx, int px, int width, boolean can, boolean over) {
            ctx.fill(px, BUTTON_Y, px + width, BUTTON_Y + BUTTON_H, !can ? 0x18FFFFFF : over ? 0x8074EBFF : 0x4074EBFF);
            ctx.drawBorder(px, BUTTON_Y, width, BUTTON_H, can ? CYAN : 0xFF5C6874);
        }

        /** Its plan is missing: who carries it. */
        private void locked(DrawContext ctx, AssemblyRecipe r, float middle) {
            padlock(ctx, (int) middle + 12, 56, AMBER);
            text(ctx, local("no_plan"), middle, LINES + 4, 8, FontAlign.CENTER, AMBER);
            int py = LINES + 18;
            for (String s : wrap(local("carried"), WIDTH, 7)) {
                text(ctx, s, RIGHT, py, 7, FontAlign.LEFT, SOFT);
                py += 9;
            }
            py += 3;
            for (Identifier id : r.holders()) {   // one line each, after a dot
                ctx.fill(RIGHT + 2, py + 3, RIGHT + 5, py + 6, CYAN);
                for (String s : wrap(Registries.ENTITY_TYPE.get(id).getName().getString(), WIDTH - 9, 7.5f)) {
                    text(ctx, s, RIGHT + 9, py, 7.5f, FontAlign.LEFT, WHITE);
                    py += 9;
                }
                py += 2;
            }
        }

        private void tooltip(DrawContext ctx, int mouseX, int mouseY) {
            int c = cell(mouseX, mouseY), k = ingredient(mouseX, mouseY);
            AssemblyRecipe r = recipes.get(selected);
            if (c >= 0) {
                if (known(c)) {
                    ctx.drawItemTooltip(textRenderer, recipes.get(c).result(), mouseX, mouseY);
                } else {
                    ctx.drawTooltip(textRenderer, List.of(recipes.get(c).result().getName(),
                            Text.translatable("ac.gui.assembly_unit.no_plan").formatted(Formatting.GOLD)), mouseX, mouseY);
                }
            } else if (k >= 0) {   // and how many there are
                Part p = r.parts().get(k);
                int have = box.count(p.ingredient());
                List<Text> l = new ArrayList<>(Screen.getTooltipFromItem(client, p.example(Util.getMeasuringTimeMs() / 1000)));
                l.add(Text.literal(Math.min(have, 999) + "/" + p.count()).formatted(have >= p.count() ? Formatting.GREEN : Formatting.RED));
                ctx.drawTooltip(textRenderer, l, mouseX, mouseY);
            } else if (onCopy(mouseX, mouseY) || onMake(mouseX, mouseY)) {
                boolean copy = onCopy(mouseX, mouseY);
                String no = box.refusal(r, copy);
                List<Text> l = new ArrayList<>();
                if (copy) {
                    l.add(Text.translatable("ac.gui.assembly_unit.copy"));
                    for (Part p : ContainerAssemblyUnit.parts(r, true)) {
                        int have = box.count(p.ingredient());
                        l.add(Text.literal(Math.min(have, 999) + "/" + p.count() + " ").append(p.example(0).getName())
                                .formatted(have >= p.count() ? Formatting.GREEN : Formatting.RED));
                    }
                }
                if (no != null) {
                    l.add(Text.translatable("ac.gui.assembly_unit.refusal." + no).formatted(Formatting.GOLD));
                }
                if (!l.isEmpty()) {
                    ctx.drawTooltip(textRenderer, l, mouseX, mouseY);
                }
            }
        }

    }

}
