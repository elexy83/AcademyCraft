package cn.academy.cyborg.client;

import cn.academy.Resources;
import cn.academy.core.client.ui.InventoryPage;
import cn.academy.core.client.ui.TechUI;
import cn.academy.core.client.ui.TechUI.ContainerUI;
import cn.academy.core.client.ui.WirelessPage;
import cn.academy.cyborg.CyborgData;
import cn.academy.cyborg.CyborgPart;
import cn.academy.cyborg.CyborgSlot;
import cn.academy.cyborg.unit.ContainerTherapyUnit;
import cn.academy.cyborg.unit.TileTherapyUnit;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.cgui.event.FrameEvent;
import cn.lambdalib2.render.font.IFont.FontOption;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.I18n;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The screen of the Cyborg Therapy Unit (client only, see CYBORG.md), in the style of AcademyCraft's machines: the tray and the
 * battery, the patient between the places of his body where a part can go, and in the information panel the part chosen, what
 * prevents the operation, the two buttons.
 */
public final class GuiTherapyUnit {

    private GuiTherapyUnit() {}

    public static ContainerUI apply(ContainerTherapyUnit container) {
        return new TherapyScreen(container);
    }

    private static String local(String key) {
        return I18n.translateToLocal("ac.gui.cyborg_therapy_unit." + key);
    }

    /** Where each place of the body is on the page, like the slots (the same as in tools/cyborg/therapy_gui.py). */
    private static final Map<CyborgSlot, int[]> PLACES = new EnumMap<>(Map.of(
            CyborgSlot.BRAIN, new int[] { 44, 5 }, CyborgSlot.RIGHT_EYE, new int[] { 44, 24 }, CyborgSlot.BACK, new int[] { 44, 43 },
            CyborgSlot.RIGHT_ARM, new int[] { 44, 62 }, CyborgSlot.LEGS, new int[] { 44, 81 }, CyborgSlot.LEFT_EYE, new int[] { 126, 5 },
            CyborgSlot.HEART, new int[] { 126, 24 }, CyborgSlot.TORSO, new int[] { 126, 43 }, CyborgSlot.LEFT_ARM, new int[] { 126, 62 },
            CyborgSlot.SKIN, new int[] { 148, 34 }));
    /** The middle of the patient, the ground under his feet, his size. */
    private static final int PATIENT_X = 94, PATIENT_Y = 99, PATIENT_SIZE = 47;

    private static final class TherapyScreen extends ContainerUI {

        private final TileTherapyUnit tile;
        private CyborgSlot selected = CyborgSlot.BRAIN;
        @Nullable
        private CyborgPart lastTray;
        /** Which way he faces (degrees), when it was computed. */
        private float turn;
        private long lastFrame = Util.getMeasuringTimeMs();

        TherapyScreen(ContainerTherapyUnit container) {
            super(container, InventoryPage.apply("cyborg_therapy_unit"), WirelessPage.userPage(container.tile));
            tile = container.tile;
            infoPage.histogram(TechUI.histEnergy(tile::getEnergy, tile.getMaxEnergy())).sepline("info");
            infoPage.element(line(() -> {
                PlayerEntity p = tile.getPatient();
                return p == null ? local("nobody") : p.getName().getString();
            }, 0xFFFFFFFF));
            infoPage.blank(3).element(line(() -> selected.getName().getString(), 0xFF74EBFF));
            infoPage.element(line(() -> {
                CyborgPart part = installed(selected);
                return part == null ? local("empty") : part.item.getName().getString();
            }, 0xFFD8DEE8));
            infoPage.blank(3).element(line(this::state, 0xFFFFB45A));
            infoPage.blank(4).button(local("install"), () -> ask(false)).blank(3).button(local("remove"), () -> ask(true));
        }

        /** A line of the information panel. */
        private static Widget line(Supplier<String> text, int color) {
            TextBox box = Resources.newTextBox(new FontOption(8, Colors.fromHexColor(color)));
            Widget w = new Widget(92, 9).pos(6, 0);
            w.addComponent(box);
            w.listen(FrameEvent.class, () -> box.content = text.get());
            return w;
        }

        @Nullable
        private CyborgData body() {
            PlayerEntity p = tile.getPatient();
            return p == null ? null : CyborgData.find(p);
        }

        @Nullable
        private CyborgPart installed(CyborgSlot slot) {
            CyborgData d = body();
            return d == null ? null : d.get(slot);
        }

        /** What prevents the operation, or how far it is. */
        private String state() {
            if (tile.isWorking()) {
                return local("working") + " " + Math.min(100, tile.progress * 100 / TileTherapyUnit.DURATION) + " %";
            }
            String no = tile.refusal(selected, false);
            if (no != null && tile.getPart() == null && tile.refusal(selected, true) == null) {
                return local("can_remove");
            }
            return local(no == null ? "ready" : "refusal." + no);
        }

        private void ask(boolean remove) {
            if (tile.refusal(selected, remove) != null) {
                return;
            }
            tile.ask(selected, remove);
            if (client != null && client.player != null && tile.patient == client.player.getId()) {
                close();   // he watches the operation
            }
        }

        /** The part on the tray chooses its place: a free one if it can. */
        private void follow() {
            CyborgPart tray = tile.getPart();
            if (tray != lastTray && !tile.isWorking()) {
                lastTray = tray;
                if (tray != null && !tray.fits(selected)) {
                    selected = tray.slots.get(0);
                    for (int i = 0; i < tray.slots.size(); ++i) {
                        if (installed(tray.slots.get(i)) == null) {
                            selected = tray.slots.get(i);
                            break;
                        }
                    }
                }
            }
            if (tile.isWorking()) {
                selected = tile.slot;
            }
        }

        @Nullable
        private CyborgSlot at(double mouseX, double mouseY) {
            for (Map.Entry<CyborgSlot, int[]> e : PLACES.entrySet()) {
                double dx = mouseX - x - e.getValue()[0], dy = mouseY - y - e.getValue()[1];
                if (dx >= -1 && dy >= -1 && dx < 17 && dy < 17) {
                    return e.getKey();
                }
            }
            return null;
        }

        @Override
        protected void drawForeground(DrawContext ctx, int mouseX, int mouseY) {
            follow();
            PlayerEntity p = tile.getPatient();
            CyborgPart tray = tile.getPart();
            long now = Util.getMeasuringTimeMs();
            if (p == null) {
                int line = 45;
                for (StringVisitable s : textRenderer.getTextHandler().wrapLines(local("stand"), 58, Style.EMPTY)) {
                    String text = s.getString();
                    ctx.drawText(textRenderer, text, PATIENT_X - textRenderer.getWidth(text) / 2, line, 0xFF8FA2B4, false);
                    line += 10;
                }
            } else {
                boolean behind = selected == CyborgSlot.BACK || selected == CyborgSlot.BRAIN;
                float to = behind ? 155 : selected == CyborgSlot.RIGHT_ARM || selected == CyborgSlot.RIGHT_EYE ? 24 :
                        selected == CyborgSlot.LEFT_ARM || selected == CyborgSlot.LEFT_EYE ? -24 : 0;
                turn += (to - turn) * (1 - (float) Math.exp(-(now - lastFrame) / 130.0));
                patient(ctx, p);
            }
            lastFrame = now;
            CyborgSlot over = at(mouseX, mouseY);
            float pulse = 0.5f + 0.5f * MathHelper.sin(now % 100000 / 180f);
            for (Map.Entry<CyborgSlot, int[]> e : PLACES.entrySet()) {
                CyborgSlot s = e.getKey();
                int px = e.getValue()[0], py = e.getValue()[1];
                CyborgPart part = installed(s);
                if (part != null) {
                    ctx.fill(px, py, px + 16, py + 16, 0xFF1C212B);
                    ctx.drawItem(CyborgHud.icon(part), px, py);
                }
                ctx.getMatrices().push();
                ctx.getMatrices().translate(0, 0, 220);
                if (over == s) {
                    ctx.fill(px, py, px + 16, py + 16, 0x40FFFFFF);
                }
                if (tray != null && tray.fits(s) && !tile.isWorking()) {
                    ctx.drawBorder(px - 1, py - 1, 18, 18, (int) (90 + 150 * pulse) << 24 | 0x74EBFF);
                }
                if (selected == s) {
                    ctx.drawBorder(px - 2, py - 2, 20, 20, 0xFF74EBFF);
                }
                ctx.getMatrices().pop();
            }
        }

        /** The patient with his parts, turned to show the place chosen. */
        private void patient(DrawContext ctx, LivingEntity e) {
            float body = e.bodyYaw, prevBody = e.prevBodyYaw, yaw = e.getYaw(), pitch = e.getPitch(), prevPitch = e.prevPitch,
                    head = e.headYaw, prevHead = e.prevHeadYaw;
            boolean hud = client.options.hudHidden;
            e.bodyYaw = e.prevBodyYaw = 180 + turn;
            e.setYaw(180 + turn);
            e.setPitch(0);
            e.prevPitch = 0;
            e.headYaw = e.prevHeadYaw = 180 + turn;
            client.options.hudHidden = true;   // not his name
            try {
                InventoryScreen.drawEntity(ctx, PATIENT_X, PATIENT_Y, PATIENT_SIZE / e.getScale(), new Vector3f(),
                        new Quaternionf().rotateZ((float) Math.PI), null, e);
            } finally {
                client.options.hudHidden = hud;
                e.bodyYaw = body;
                e.prevBodyYaw = prevBody;
                e.setYaw(yaw);
                e.setPitch(pitch);
                e.prevPitch = prevPitch;
                e.headYaw = head;
                e.prevHeadYaw = prevHead;
            }
        }

        @Override
        public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            super.render(ctx, mouseX, mouseY, delta);
            CyborgSlot over = isSlotActive() ? at(mouseX, mouseY) : null;
            if (over != null && handler.getCursorStack().isEmpty()) {
                CyborgPart part = installed(over);
                List<Text> lines = new ArrayList<>();
                lines.add(over.getName().copy().formatted(Formatting.AQUA));
                lines.add(part == null ? Text.translatable("ac.gui.cyborg_therapy_unit.empty").formatted(Formatting.GRAY) :
                        part.item.getName().copy());
                ctx.drawTooltip(textRenderer, lines, mouseX, mouseY);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            CyborgSlot over = isSlotActive() && button == 0 && !tile.isWorking() ? at(mouseX, mouseY) : null;
            if (over != null) {
                selected = over;
                client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK.value(), 1.4f, 0.25f));
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

    }

}
