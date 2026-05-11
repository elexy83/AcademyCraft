package cn.academy.screen;

import cn.academy.AcademyCraft;
import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.block.screen.DeveloperScreenHandler;
import cn.academy.datapart.AbilityData;
import cn.academy.network.NetworkManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Literal port of Developer UI from 1.12.2.
 * HandledScreen implementation to preserve sharpness logic.
 */
@Environment(EnvType.CLIENT)
public class DeveloperScreen extends HandledScreen<DeveloperScreenHandler> {

    private static final Identifier TEX_BACK_L = AcademyCraft.id("textures/guis/parent/parent_background_developerleft.png");
    private static final Identifier TEX_BACK_R = AcademyCraft.id("textures/guis/parent/parent_background_developerright.png");
    private static final Identifier TEX_UI_L   = AcademyCraft.id("textures/guis/ui/ui_developerleft.png");
    private static final Identifier TEX_UI_L_ST = AcademyCraft.id("textures/guis/ui/ui_developerleft_skilltree.png");
    private static final Identifier TEX_UI_R   = AcademyCraft.id("textures/guis/ui/ui_developerright.png");
    
    private static final Identifier TEX_AREA_BACK = AcademyCraft.id("textures/guis/effect/effect_developer_background.png");
    private static final Identifier TEX_SKILL_BACK = AcademyCraft.id("textures/guis/developer/skill_back.png");

    private final List<String> consoleLines = new ArrayList<>();
    private String currentInput = "";

    private final int guiHeight = 187;

    public DeveloperScreen(DeveloperScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        this.backgroundWidth = 400;
        this.backgroundHeight = 187;
        
        consoleLines.add("AcademyCraft Terminal v1.1.3");
        consoleLines.add("Neural Link: INITIALIZING...");
        consoleLines.add("Ready.");
    }

    @Override
    protected void drawForeground(DrawContext context, int mouseX, int mouseY) {
        // Suppress standard inventory labels
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        RenderSystem.setShader(GameRenderer::getPositionTexProgram);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();

        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        AbilityData data = AbilityData.get(client.player);
        boolean hasCategory = data.hasCategory();

        // 1. Draw Left Panel (Drawn at EXACT 2:1 ratio for sharpness)
        Identifier texUiL = hasCategory ? TEX_UI_L_ST : TEX_UI_L;
        context.drawTexture(TEX_BACK_L, x, y, 108, 187, 0, 0, 216, 374, 217, 374);
        context.drawTexture(texUiL,     x, y, 108, 187, 0, 0, 216, 374, 217, 374);

        // 2. Draw Right Panel
        int rx = x + 118;
        context.drawTexture(TEX_BACK_R, rx, y, 278, 187, 0, 0, 556, 374, 556, 374);
        context.drawTexture(TEX_UI_R,   rx, y, 278, 187, 0, 0, 556, 374, 556, 374);

        // 3. Draw Area (relative to parent_right)
        int areaX = rx + 10;
        int areaY = y + 18;
        context.drawTexture(TEX_AREA_BACK, areaX, areaY, 128, 69, 0, 0, 256, 138, 256, 256);

        // Content
        if (!hasCategory) {
            renderConsole(context, areaX + 8, areaY + 8);
        } else {
            renderSkillTree(context, areaX, areaY, mouseX, mouseY);
            // Left panel data
            Category cat = data.getCategory();
            context.drawText(textRenderer, Text.translatable(cat.getDisplayName()), x + 35, y + 45, 0x00D6E8, false);
            context.drawText(textRenderer, "LV" + data.getLevel(), x + 35, y + 65, 0xFFFFFF, false);
        }
    }

    private void renderConsole(DrawContext context, int x, int y) {
        int color = 0x00D6E8;
        for (int i = 0; i < consoleLines.size(); i++) {
            context.drawText(textRenderer, consoleLines.get(i), x, y + i * 12, color, false);
        }
        context.drawText(textRenderer, "> " + currentInput + (System.currentTimeMillis() % 1000 < 500 ? "_" : ""), x, y + consoleLines.size() * 12, color, false);
    }

    private void renderSkillTree(DrawContext context, int x, int y, int mx, int my) {
        AbilityData data = AbilityData.get(client.player);
        Category cat = data.getCategory();
        
        for (int i = 0; i < cat.getSkillCount(); i++) {
            Skill skill = cat.getSkill(i);
            boolean learned = data.isSkillLearned(skill);
            
            // Literal positions from original CatElectromaster logic
            int sx = x + (int) skill.guiX;
            int sy = y + (int) skill.guiY;

            boolean hover = mx >= sx && mx < sx + 23 && my >= sy && my < sy + 23;
            float alpha = learned ? 1.0f : (hover ? 0.8f : 0.4f);
            
            // Skill icon background (23x23 units)
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha);
            context.drawTexture(TEX_SKILL_BACK, sx, sy, 23, 23, 0, 0, 46, 46, 256, 256);
            
            // ACTUAL SKILL ICON
            Identifier icon = skill.getHintIcon();
            if (icon != null) {
                // Skills icons are typically 32x32 or 16x16, let's draw them centered in the 23x23 slot
                context.drawTexture(icon, sx + 4, sy + 4, 15, 15, 0, 0, 32, 32, 32, 32);
            }
            
            if (hover) {
                context.drawText(textRenderer, skill.getName(), sx + 10, sy - 10, 0x00D6E8, true);
                if (!learned) {
                    context.drawText(textRenderer, "Click to LEARN", sx + 10, sy + 25, 0xFFFFFF, true);
                }
            }
        }
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
        drawMouseoverTooltip(context, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        AbilityData data = AbilityData.get(client.player);
        if (data.hasCategory()) {
            int x = (width - backgroundWidth) / 2;
            int y = (height - backgroundHeight) / 2;
            int areaX = x + 118 + 10;
            int areaY = y + 18;

            Category cat = data.getCategory();
            for (int i = 0; i < cat.getSkillCount(); i++) {
                Skill skill = cat.getSkill(i);
                int sx = areaX + (int) skill.guiX;
                int sy = areaY + (int) skill.guiY;

                if (mouseX >= sx && mouseX < sx + 23 && mouseY >= sy && mouseY < sy + 23) {
                    if (!data.isSkillLearned(skill)) {
                        ClientPlayNetworking.send(new NetworkManager.DevelopLearnSkillPayload(skill.getFullName()));
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        AbilityData data = AbilityData.get(client.player);
        if (!data.hasCategory()) {
            if (keyCode == 257 || keyCode == 335) {
                handleCommand(currentInput);
                currentInput = "";
                return true;
            }
            if (keyCode == 259 && !currentInput.isEmpty()) {
                currentInput = currentInput.substring(0, currentInput.length() - 1);
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (!AbilityData.get(client.player).hasCategory() && chr >= 32 && chr <= 126) {
            currentInput += chr;
            return true;
        }
        return super.charTyped(chr, modifiers);
    }

    private void handleCommand(String cmd) {
        consoleLines.add("> " + cmd);
        if (consoleLines.size() > 10) consoleLines.remove(0);
        if (cmd.equalsIgnoreCase("learn")) {
            consoleLines.add("Awakening neural paths...");
            ClientPlayNetworking.send(new NetworkManager.DevelopLevelUpPayload());
        } else {
            consoleLines.add("Unknown command.");
        }
    }
}
