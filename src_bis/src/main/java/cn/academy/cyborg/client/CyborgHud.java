package cn.academy.cyborg.client;

import cn.academy.cyborg.CyborgData;
import cn.academy.cyborg.CyborgData.Act;
import cn.academy.cyborg.CyborgEffects;
import cn.academy.cyborg.CyborgPart;
import cn.academy.cyborg.CyborgSlot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The cyborg parts on the player's screen (client only): at the bottom left, the parts that a key uses, with their key and
 * their rest, and the heart (how long until it can save him again). Red during a short circuit.
 */
public final class CyborgHud {

    private CyborgHud() {}

    private static final int SIZE = 20;
    private static final CyborgSlot[] ORDER = { CyborgSlot.RIGHT_ARM, CyborgSlot.LEFT_ARM, CyborgSlot.RIGHT_EYE, CyborgSlot.LEFT_EYE,
            CyborgSlot.HEART };
    private static final Map<CyborgPart, ItemStack> ICONS = new EnumMap<>(CyborgPart.class);

    static ItemStack icon(CyborgPart part) {
        return ICONS.computeIfAbsent(part, p -> new ItemStack(p.item));
    }

    static void draw(DrawContext ctx, float tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.options.hudHidden || p.isSpectator()) {
            return;
        }
        CyborgData d = CyborgData.find(p);
        if (d == null || !d.any()) {
            return;
        }
        List<CyborgSlot> shown = new ArrayList<>();
        for (CyborgSlot s : ORDER) {
            CyborgPart part = d.get(s);
            if (part != null && (part == CyborgPart.CRYOGENIC_HEART || CyborgKeys.active(part))) {
                shown.add(s);
            }
        }
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        // under the chat, next to the hotbar: a second row if the window is too narrow
        int columns = Math.max(2, (w / 2 - 91 - 29 - 4) / (SIZE + 2));
        boolean shorted = d.shorted > 0;
        boolean blink = shorted && p.age / 3 % 2 == 0;
        TextRenderer font = mc.textRenderer;
        for (int i = 0; i < shown.size(); ++i) {
            CyborgSlot s = shown.get(i);
            CyborgPart part = d.get(s);
            int x = 4 + i % columns * (SIZE + 2), y = h - SIZE - 3 - i / columns * (SIZE + 2);
            int frame = shorted ? blink ? 0xFFFF4A3D : 0xFF7A2A26 : on(d, part, tick) ? 0xFF74EBFF : 0xB0C8D2E0;
            ctx.fill(x, y, x + SIZE, y + SIZE, 0x90141820);
            ctx.drawBorder(x, y, SIZE, SIZE, frame);
            ctx.drawItem(icon(part), x + 2, y + 2);
            ctx.getMatrices().push();
            ctx.getMatrices().translate(0, 0, 200);   // over the item
            float rest = part == CyborgPart.CRYOGENIC_HEART ? d.heart / (float) CyborgEffects.HEART : d.resting(part, tick);
            if (rest > 0) {
                ctx.fill(x + 1, y + 1 + Math.round((SIZE - 2) * (1 - rest)), x + SIZE - 1, y + SIZE - 1, 0xA0000000);
            }
            String text = part == CyborgPart.CRYOGENIC_HEART ? d.heart > 0 ? time(d.heart) : "" : CyborgKeys.name(s);
            if (!text.isEmpty()) {
                float k = Math.min(1, (SIZE - 2) / (float) font.getWidth(text)) * 0.75f;
                ctx.getMatrices().translate(x + SIZE - 1.5f - font.getWidth(text) * k, y + SIZE - 1.5f - 7 * k, 0);
                ctx.getMatrices().scale(k, k, 1);
                ctx.drawText(font, text, 0, 0, shorted ? 0xFFFF8A80 : 0xFFFFFFFF, true);
            }
            ctx.getMatrices().pop();
        }
        pulse(ctx, d, w, h, tick);
    }

    private static boolean on(CyborgData d, CyborgPart part, float tick) {
        return switch (part) {
            case NIGHT_VISION_EYE -> d.night;
            case RAILGUN_ARM -> CyborgPartsRender.aiming(d, tick) > 0.1f;
            case WATER_CUTTER -> CyborgPartsRender.watering(d, tick) > 0.1f;
            case ULTRASONIC_BLADE -> CyborgPartsRender.slashing(d, tick) > 0.1f;
            case ECHO_FILTER_EYE -> d.since(Act.ECHO, tick) < CyborgFx.ECHO_TIME;
            default -> false;
        };
    }

    private static String time(int ticks) {
        int s = (ticks + 19) / 20;
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    /** The eye that hears sends its pulse: a ring leaves the crosshair. */
    private static void pulse(DrawContext ctx, CyborgData d, int w, int h, float tick) {
        float t = d.since(Act.ECHO, tick) / 12;
        if (t < 0 || t >= 1) {
            return;
        }
        float r = MathHelper.lerp(t * (2 - t), 6, h * 0.62f), thick = 3.5f + 5 * t, a = 0.75f * (1 - t) * (1 - t);
        CyborgFx.ring(ctx, w / 2f, h / 2f, r, thick, 0.45f, 0.92f, 1, a);
    }

}
