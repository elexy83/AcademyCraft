package cn.academy.client.screen;

import cn.academy.AcademyCraft;
import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.ability.develop.DeveloperType;
import cn.academy.ability.develop.IDeveloper;
import cn.academy.ability.develop.LearningHelper;
import cn.academy.datapart.AbilityData;
import cn.academy.network.NetworkManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Ability developer screen for the portable developer item.
 * Layout and visual style match the original AcademyCraft developer GUI.
 *
 * Original: SkillTree.scala (Forge 1.12.2, CGUI-based, 400×187 logical px)
 * Port: Fabric 1.21.1, standard Screen API + custom vertex rendering for lines.
 */
@Environment(EnvType.CLIENT)
public class DeveloperScreen extends Screen {

    // ── Layout constants (matching original CGUI template page_developer.xml) ──
    static final int GUI_W = 400, GUI_H = 187;

    // Left panel: x=4 from GUI left, 109×187 (texture is 2× = 217×374)
    static final int LP_X = 4, LP_W = 109, LP_H = 187;
    static final int LP_TEX_W = 217, LP_TEX_H = 374;

    // Right panel: right edge at GUI_W-4=396, width=278 → left edge at x=118
    static final int RP_X = 118, RP_W = 278, RP_H = 187;
    static final int RP_TEX_W = 556, RP_TEX_H = 374;

    // Skill area within right panel: offset (10, 18), size 257×139
    static final int AR_OX = 10, AR_OY = 18, AR_W = 257, AR_H = 139;

    // ── Skill node geometry (original Scala constants) ──
    static final float W_SZ  = 16f;  // widget click area
    static final float T_SZ  = 23f;  // total drawn size
    static final float I_SZ  = 14f;  // icon size
    static final float P_SZ  = 31f;  // progress-ring size
    static final float P_OFF = (T_SZ - P_SZ) / 2;  // -4
    static final float I_OFF = (T_SZ - I_SZ) / 2;  //  4.5
    static final float D_OFF = (W_SZ - T_SZ) / 2;  // -3.5

    // ── Textures ──
    static final Identifier TX_BG_L    = ac("textures/guis/parent/parent_background_developerleft.png");
    static final Identifier TX_BG_R    = ac("textures/guis/parent/parent_background_developerright.png");
    static final Identifier TX_UI_L    = ac("textures/guis/ui/ui_developerleft_skilltree.png");
    static final Identifier TX_UI_R    = ac("textures/guis/ui/ui_developerright.png");
    static final Identifier TX_AREA    = ac("textures/guis/effect/effect_developer_background.png");
    static final Identifier TX_SK_BK   = ac("textures/guis/developer/skill_back.png");
    static final Identifier TX_SK_OU   = ac("textures/guis/developer/skill_outline.png");
    static final Identifier TX_LINE    = ac("textures/guis/developer/line.png");
    static final Identifier TX_NOCAT   = ac("textures/guis/icons/icon_nocategory.png");
    // button_learn.png: white semi-transparent rectangle, 200×64 source
    static final Identifier TX_BTN_LEARN = ac("textures/guis/button/button_learn.png");
    // developer/button.png: white button used for skill-learn, 64×32 source
    static final Identifier TX_BTN_DEV   = ac("textures/guis/developer/button.png");

    // Level-up button: from XML btn_upgrade (186×60 widget × scale 0.26 ≈ 48×16 px)
    static final int LVLUP_W = 48, LVLUP_H = 16;
    // Learn button: from newButton() (64×32 widget × scale 0.5 = 32×16 px)
    static final int LEARN_W = 32, LEARN_H = 16;

    static Identifier ac(String path) { return Identifier.of(AcademyCraft.MOD_ID, path); }

    // ── Developer stub (always full energy for portable) ──
    static final IDeveloper DEV = new IDeveloper() {
        @Override public DeveloperType getType()              { return DeveloperType.PORTABLE; }
        @Override public double getEnergy()                   { return DeveloperType.PORTABLE.getEnergy(); }
        @Override public double getMaxEnergy()                { return DeveloperType.PORTABLE.getEnergy(); }
        @Override public boolean tryPullEnergy(double amount) { return true; }
    };

    // ── State ──
    int gx, gy;   // GUI top-left in screen coords
    int arX, arY; // Skill area top-left in screen coords
    @Nullable Skill popup = null;

    // Custom buttons — bounds set in init(), rendered in render(), hit-tested in mouseClicked()
    boolean hasLvlUpBtn = false;
    int lvlUpBtnX, lvlUpBtnY;   // Level Up button (button_learn.png, 48×16)
    boolean hasLearnBtn = false;
    int learnBtnX, learnBtnY;   // Learn skill button (developer/button.png, 32×16)

    public DeveloperScreen() {
        super(Text.translatable("ac.dev.title"));
    }

    public void refresh() { clearAndInit(); }

    // ─────────────────────────────────────────────────────────────────
    //  Lifecycle
    // ─────────────────────────────────────────────────────────────────

    @Override
    protected void init() {
        gx  = (width  - GUI_W) / 2;
        gy  = (height - GUI_H) / 2;
        arX = gx + RP_X + AR_OX;
        arY = gy + AR_OY;
        hasLvlUpBtn = false;
        hasLearnBtn = false;

        PlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) return;
        AbilityData data = AbilityData.get(player);

        if (popup != null) {
            boolean learned  = data.hasCategory() && data.isSkillLearned(popup);
            boolean canLearn = !learned && LearningHelper.canLearn(data, DEV, popup);
            if (canLearn) {
                // Popup is 180×120 centred in GUI; button near popup bottom-centre
                int px = gx + (GUI_W - 180) / 2;
                int py = gy + (GUI_H - 120) / 2;
                learnBtnX = px + (180 - LEARN_W) / 2;
                learnBtnY = py + 120 - LEARN_H - 6;
                hasLearnBtn = true;
            }
        } else {
            if (LearningHelper.canLevelUp(DeveloperType.PORTABLE, data)) {
                // From XML: btn_upgrade at (60, 14.5) inside panel_ability which is
                // centred in parent_left (x=4+2=6 from GUI left, y=(187-32)/2-10=67.5)
                // → screen: x = gx+6+60=gx+66, y = gy+67.5+14.5=gy+82
                lvlUpBtnX = gx + 66;
                lvlUpBtnY = gy + 82;
                hasLvlUpBtn = true;
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────
    //  Render
    // ─────────────────────────────────────────────────────────────────

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        renderBackground(ctx, mx, my, delta);

        PlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) { super.render(ctx, mx, my, delta); return; }
        AbilityData data = AbilityData.get(player);

        // 1 ── Panel backgrounds + UI chrome
        scaledTex(ctx, TX_BG_L,  gx + LP_X, gy, LP_W, LP_H, LP_TEX_W, LP_TEX_H);
        scaledTex(ctx, TX_UI_L,  gx + LP_X, gy, LP_W, LP_H, LP_TEX_W, LP_TEX_H);
        scaledTex(ctx, TX_BG_R,  gx + RP_X, gy, RP_W, RP_H, RP_TEX_W, RP_TEX_H);
        scaledTex(ctx, TX_UI_R,  gx + RP_X, gy, RP_W, RP_H, RP_TEX_W, RP_TEX_H);

        // 2 ── Left panel: category / level info
        drawLeftPanel(ctx, data);

        // 3 ── Right panel: skill tree or no-category notice
        if (data.hasCategory()) {
            drawSkillArea(ctx, data, mx, my);
        } else {
            drawNoCategory(ctx);
        }

        // 4 ── Popup overlay
        if (popup != null) drawPopup(ctx, data);

        // 5 ── Custom buttons
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (hasLvlUpBtn) {
            boolean hov = mx >= lvlUpBtnX && mx < lvlUpBtnX + LVLUP_W
                       && my >= lvlUpBtnY && my < lvlUpBtnY + LVLUP_H;
            colorTex(ctx, TX_BTN_LEARN, lvlUpBtnX, lvlUpBtnY, LVLUP_W, LVLUP_H, 200, 64,
                1f, 1f, 1f, hov ? 1f : 178f / 255f);
            ctx.drawCenteredTextWithShadow(textRenderer,
                Text.translatable("ac.dev.levelup"),
                lvlUpBtnX + LVLUP_W / 2, lvlUpBtnY + (LVLUP_H - 8) / 2, 0xFF0A1020);
        }
        if (hasLearnBtn) {
            boolean hov = mx >= learnBtnX && mx < learnBtnX + LEARN_W
                       && my >= learnBtnY && my < learnBtnY + LEARN_H;
            float rgb = hov ? 1f : 0.6f;
            colorTex(ctx, TX_BTN_DEV, learnBtnX, learnBtnY, LEARN_W, LEARN_H, 64, 32, rgb, rgb, rgb, 1f);
            ctx.drawCenteredTextWithShadow(textRenderer,
                Text.translatable("ac.dev.learn"),
                learnBtnX + LEARN_W / 2, learnBtnY + (LEARN_H - 8) / 2, 0xFF0A1020);
        }
        RenderSystem.disableBlend();

        super.render(ctx, mx, my, delta);
    }

    // ─────────────────────────────────────────────────────────────────
    //  Left panel
    // ─────────────────────────────────────────────────────────────────

    void drawLeftPanel(DrawContext ctx, AbilityData data) {
        // panel_ability is vertically centred in left panel (h=187) at y-offset -10
        // → top = (187-32)/2 + (-10) = 67.5  ≈ 68
        int lx  = gx + LP_X;
        int top = gy + 68;

        Identifier devIcon;
        String catName;
        float prog;

        if (data.hasCategory()) {
            Category cat = data.getCategory();
            devIcon = cat.getDeveloperIcon();
            catName = Text.translatable(cat.getDisplayName()).getString();
            prog    = Math.max(0.02f, data.getLevelProgress());
        } else {
            devIcon = TX_NOCAT;
            catName = "N/A";
            prog    = 0f;
        }

        // Category developer icon  (32×32, texture is already 32×32)
        ctx.drawTexture(devIcon, lx + 4, top, 0, 0, 32, 32, 32, 32);

        // Category name  (right of icon, slightly up)
        ctx.drawTextWithShadow(textRenderer, Text.literal(catName), lx + 39, top + 2, 0xFFFFFFFF);

        // Thin EXP progress bar (70 px wide, 2 px tall)
        int barX = lx + 39, barY = top + 18, barW = 64;
        ctx.fill(barX, barY, barX + barW, barY + 2, 0x4D666666);
        ctx.fill(barX, barY, barX + (int)(barW * prog), barY + 2, 0xFFFFFFFF);

        // EXP % text
        ctx.drawTextWithShadow(textRenderer,
            Text.literal("EXP " + (int)(prog * 100) + "%"),
            lx + 39, top + 22, 0xFFFFFFFF);

        // Level text (blue) — replaced by button widget when canLevelUp
        if (data.hasCategory() && !LearningHelper.canLevelUp(DeveloperType.PORTABLE, data)) {
            ctx.drawTextWithShadow(textRenderer,
                Text.literal("Level " + data.getLevel()),
                lx + 39, top + 32, 0xFF1177D6);
        }
    }

    // ─────────────────────────────────────────────────────────────────
    //  Skill tree
    // ─────────────────────────────────────────────────────────────────

    void drawSkillArea(DrawContext ctx, AbilityData data, int mx, int my) {
        // Area background (512×279 → 257×139)
        scaledTex(ctx, TX_AREA, arX, arY, AR_W, AR_H, 512, 279);

        List<Skill> visible = data.getCategory().getSkillList().stream()
            .filter(s -> LearningHelper.canBePotentiallyLearned(data, s) && s.isEnabled())
            .toList();

        // ── Lines (behind nodes) ──
        for (Skill sk : visible) {
            if (sk.getParent() == null) continue;
            boolean lSk = data.isSkillLearned(sk);
            float alpha = masterAlpha(data, sk) * (lSk ? 1f : 0.4f);
            if (alpha < 0.05f) continue;
            drawSkillLine(ctx,
                sk.getParent().guiX + W_SZ / 2, sk.getParent().guiY + W_SZ / 2,
                sk.guiX + W_SZ / 2,             sk.guiY + W_SZ / 2,
                5.5f, alpha);
        }

        // ── Skill nodes ──
        for (Skill sk : visible) {
            boolean hovered = popup == null
                && mx >= arX + sk.guiX && mx < arX + sk.guiX + W_SZ
                && my >= arY + sk.guiY && my < arY + sk.guiY + W_SZ;
            drawSkillNode(ctx, sk, data, masterAlpha(data, sk),
                data.isSkillLearned(sk), hovered ? 1.15f : 1f);
        }

        // ── Tooltip on hover ──
        if (popup == null) {
            for (Skill sk : visible) {
                if (mx >= arX + sk.guiX && mx < arX + sk.guiX + W_SZ
                    && my >= arY + sk.guiY && my < arY + sk.guiY + W_SZ) {
                    ctx.drawTooltip(textRenderer,
                        List.of(Text.translatable(sk.getDisplayName())), mx, my);
                    break;
                }
            }
        }
    }

    void drawSkillNode(DrawContext ctx, Skill sk, AbilityData data,
                       float alpha, boolean learned, float scale) {
        float sx = arX + sk.guiX + D_OFF;
        float sy = arY + sk.guiY + D_OFF;

        MatrixStack m = ctx.getMatrices();
        m.push();
        // Scale around node centre
        m.translate(sx + T_SZ / 2, sy + T_SZ / 2, 0);
        m.scale(scale, scale, 1f);
        m.translate(-T_SZ / 2f, -T_SZ / 2f, 0);

        // skill_back circle (128→T_SZ)
        colorTex(ctx, TX_SK_BK, 0, 0, (int)T_SZ, (int)T_SZ, 128, 128, 1f, 1f, 1f, alpha);

        // Dark outline ring behind icon
        colorTex(ctx, TX_SK_OU, (int)P_OFF, (int)P_OFF, (int)P_SZ, (int)P_SZ, 128, 128,
            0.2f, 0.2f, 0.2f, alpha * 0.6f);

        // Skill icon (32→I_SZ) — desaturated when not learned
        float tint = learned ? 1f : 0.5f;
        colorTex(ctx, sk.getHintIcon(), (int)I_OFF, (int)I_OFF, (int)I_SZ, (int)I_SZ, 32, 32,
            tint, tint, tint, alpha);

        // Blue glow ring for learned skills (approximate radial progress bar)
        if (learned) {
            float exp = data.getSkillExp(sk);
            colorTex(ctx, TX_SK_OU, (int)P_OFF, (int)P_OFF, (int)P_SZ, (int)P_SZ, 128, 128,
                0.3f, 0.8f, 1.0f, Math.max(0.15f, exp));
        }

        m.pop();
    }

    static float masterAlpha(AbilityData data, Skill sk) {
        if (data.isSkillLearned(sk)) return 1f;
        if (sk.getParent() == null || data.isSkillLearned(sk.getParent())) return 0.7f;
        return 0.25f;
    }

    void drawSkillLine(DrawContext ctx, float x0, float y0, float x1, float y1,
                       float width, float alpha) {
        float ax0 = arX + x0, ay0 = arY + y0;
        float ax1 = arX + x1, ay1 = arY + y1;

        float dx = ax1 - ax0, dy = ay1 - ay0;
        float len = (float) Math.sqrt(dx*dx + dy*dy);
        if (len < 1f) return;

        // Pull endpoints away from skill centres (stay outside the circle radius ≈8px)
        float shrink = 9f;
        ax0 += dx/len*shrink; ay0 += dy/len*shrink;
        ax1 -= dx/len*shrink; ay1 -= dy/len*shrink;
        // Recompute after shrink
        dx = ax1-ax0; dy = ay1-ay0;
        len = (float)Math.sqrt(dx*dx+dy*dy);
        if (len < 1f) return;

        float nx = -dy/len * width/2;
        float ny =  dx/len * width/2;

        Matrix4f mat = ctx.getMatrices().peek().getPositionMatrix();
        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        RenderSystem.setShaderTexture(0, TX_LINE);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        int a = Math.max(0, Math.min(255, (int)(alpha * 255)));
        BufferBuilder buf = Tessellator.getInstance().begin(
            VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        buf.vertex(mat, ax0-nx, ay0-ny, 0).texture(0f,0f).color(255,255,255,a);
        buf.vertex(mat, ax0+nx, ay0+ny, 0).texture(0f,1f).color(255,255,255,a);
        buf.vertex(mat, ax1+nx, ay1+ny, 0).texture(1f,1f).color(255,255,255,a);
        buf.vertex(mat, ax1-nx, ay1-ny, 0).texture(1f,0f).color(255,255,255,a);
        BufferRenderer.drawWithGlobalProgram(buf.end());
    }

    // ─────────────────────────────────────────────────────────────────
    //  No-category notice
    // ─────────────────────────────────────────────────────────────────

    void drawNoCategory(DrawContext ctx) {
        // area background
        scaledTex(ctx, TX_AREA, arX, arY, AR_W, AR_H, 512, 279);
        ctx.drawCenteredTextWithShadow(textRenderer,
            Text.translatable("ac.dev.no_category"),
            arX + AR_W/2, arY + AR_H/2 - 8, 0xFFCCCCCC);
        ctx.drawCenteredTextWithShadow(textRenderer,
            Text.translatable("ac.dev.levelup_hint"),
            arX + AR_W/2, arY + AR_H/2 + 4, 0xFF888888);
    }

    // ─────────────────────────────────────────────────────────────────
    //  Skill detail popup (overlay)
    // ─────────────────────────────────────────────────────────────────

    void drawPopup(DrawContext ctx, AbilityData data) {
        // Darken whole GUI
        ctx.fill(gx, gy, gx + GUI_W, gy + GUI_H, 0xAA000000);

        int popW = 180, popH = 120;
        int px = gx + (GUI_W - popW) / 2;
        int py = gy + (GUI_H - popH) / 2;

        // Popup background
        ctx.fill(px, py, px+popW, py+popH, 0xDD0B1020);
        fillBorder(ctx, px, py, popW, popH, 0xFF334466);

        // Large skill node (50×50)
        int nodeX = px + (popW - 50) / 2;
        int nodeY = py + 6;
        colorTex(ctx, TX_SK_BK,   nodeX,      nodeY,      50, 50, 128, 128, 1,1,1,1);
        colorTex(ctx, popup.getHintIcon(), nodeX+11, nodeY+11, 28, 28,  32,  32, 1,1,1,1);

        boolean learned  = data.hasCategory() && data.isSkillLearned(popup);
        boolean canLearn = !learned && LearningHelper.canLearn(data, DEV, popup);

        // Skill name + level
        String name = Text.translatable(popup.getDisplayName()).getString()
                      + "  (Lv." + popup.getLevel() + ")";
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(name),
            px + popW/2, nodeY + 54, 0xFFFFFFFF);

        if (learned) {
            ctx.drawCenteredTextWithShadow(textRenderer,
                Text.literal("EXP: " + (int)(data.getSkillExp(popup)*100) + "%"),
                px + popW/2, nodeY + 65, 0xFFA1E1FF);
        } else {
            ctx.drawCenteredTextWithShadow(textRenderer,
                Text.translatable("ac.dev.not_learned"),
                px + popW/2, nodeY + 65, 0xFFFF5555);
            if (canLearn) {
                double cost = LearningHelper.getLearnCost(DeveloperType.PORTABLE, popup.getLearningStims());
                ctx.drawCenteredTextWithShadow(textRenderer,
                    Text.translatable("ac.dev.cost", (int)cost),
                    px + popW/2, nodeY + 76, 0xAAFFFFFF);
            } else {
                ctx.drawCenteredTextWithShadow(textRenderer,
                    Text.translatable("ac.dev.cond_fail"),
                    px + popW/2, nodeY + 76, 0x88FFFFFF);
            }
        }

        // Hint
        ctx.drawCenteredTextWithShadow(textRenderer,
            Text.literal("[Click to close]"),
            px + popW/2, py + popH - 10, 0x44FFFFFF);
    }

    // ─────────────────────────────────────────────────────────────────
    //  Mouse input
    // ─────────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (popup != null) {
            // Custom Learn button
            if (btn == 0 && hasLearnBtn
                && mx >= learnBtnX && mx < learnBtnX + BTN_W
                && my >= learnBtnY && my < learnBtnY + BTN_H) {
                ClientPlayNetworking.send(new NetworkManager.DevelopLearnSkillPayload(popup.getFullName()));
                popup = null;
                clearAndInit();
                return true;
            }
            // Click anywhere else closes popup
            popup = null;
            clearAndInit();
            return true;
        }

        // Custom Level Up button
        if (btn == 0 && hasLvlUpBtn
            && mx >= lvlUpBtnX && mx < lvlUpBtnX + BTN_W
            && my >= lvlUpBtnY && my < lvlUpBtnY + BTN_H) {
            ClientPlayNetworking.send(new NetworkManager.DevelopLevelUpPayload());
            return true;
        }

        // Skill node clicks
        PlayerEntity player = MinecraftClient.getInstance().player;
        if (player != null) {
            AbilityData data = AbilityData.get(player);
            if (data.hasCategory()) {
                for (Skill sk : data.getCategory().getSkillList()) {
                    if (!LearningHelper.canBePotentiallyLearned(data, sk) || !sk.isEnabled()) continue;
                    if (mx >= arX+sk.guiX && mx < arX+sk.guiX+W_SZ
                        && my >= arY+sk.guiY && my < arY+sk.guiY+W_SZ) {
                        popup = sk;
                        clearAndInit();
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mx, my, btn);
    }

    // ─────────────────────────────────────────────────────────────────
    //  Rendering helpers
    // ─────────────────────────────────────────────────────────────────

    /** Draw full texture scaled to (dw×dh) at screen pos (x,y). */
    static void scaledTex(DrawContext ctx, Identifier tex,
                           int x, int y, int dw, int dh, int tw, int th) {
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(x, y, 0);
        m.scale(dw / (float)tw, dh / (float)th, 1f);
        ctx.drawTexture(tex, 0, 0, 0, 0, tw, th, tw, th);
        m.pop();
    }

    /** Draw full texture scaled to (dw×dh) at (x,y) with RGBA color modulation. */
    static void colorTex(DrawContext ctx, Identifier tex,
                          int x, int y, int dw, int dh, int tw, int th,
                          float r, float g, float b, float a) {
        RenderSystem.setShaderColor(r, g, b, a);
        scaledTex(ctx, tex, x, y, dw, dh, tw, th);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    static void fillBorder(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x,       y,       x+w, y+1,   color);
        ctx.fill(x,       y+h-1,   x+w, y+h,   color);
        ctx.fill(x,       y,       x+1, y+h,   color);
        ctx.fill(x+w-1,   y,       x+w, y+h,   color);
    }

    void drawCustomButton(DrawContext ctx, int bx, int by, Text label, int mx, int my) {
        boolean hov = mx >= bx && mx < bx + BTN_W && my >= by && my < by + BTN_H;
        colorTex(ctx, TX_BTN_LEARN, bx, by, BTN_W, BTN_H, 200, 64, 1f, 1f, 1f, hov ? 1f : 0.8f);
        ctx.drawCenteredTextWithShadow(textRenderer, label, bx + BTN_W / 2, by + (BTN_H - 8) / 2, 0xFFFFFFFF);
    }

    @Override public boolean shouldPause() { return false; }
}
