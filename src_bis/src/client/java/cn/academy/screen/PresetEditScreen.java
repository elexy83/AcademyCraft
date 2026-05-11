package cn.academy.screen;

import cn.academy.AcademyCraft;
import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.block.screen.PresetEditScreenHandler;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.PresetData;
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
 * Literal port of PresetEditUI from 1.12.2.
 * HandledScreen implementation to preserve sharpness logic.
 */
@Environment(EnvType.CLIENT)
public class PresetEditScreen extends HandledScreen<PresetEditScreenHandler> {

    private static final Identifier TEX_BACK = AcademyCraft.id("textures/guis/parent/parent_background.png");
    private static final Identifier TEX_UI = AcademyCraft.id("textures/guis/ui/ui_info.png");
    private static final Identifier TEX_SKILL_BACK = AcademyCraft.id("textures/guis/developer/skill_back.png");

    private int selectedSlot = -1;

    public PresetEditScreen(PresetEditScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        this.backgroundWidth = 176;
        this.backgroundHeight = 187;
    }

    @Override
    protected void drawForeground(DrawContext context, int mouseX, int mouseY) {
        // Suppress labels
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        RenderSystem.setShader(GameRenderer::getPositionTexProgram);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();

        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        // Ratio 2.0 Sharpness mapping
        context.drawTexture(TEX_BACK, x, y, 176, 187, 0, 0, 352, 374, 512, 512);
        context.drawTexture(TEX_UI,   x, y, 176, 187, 0, 0, 352, 374, 512, 512);

        AbilityData aData = AbilityData.get(client.player);
        PresetData pData = PresetData.get(client.player);
        int activePreset = pData.getActivePreset();

        context.drawText(textRenderer, "PRESET " + (activePreset + 1), x + 15, y + 15, 0x00D6E8, false);

        for (int i = 0; i < 4; i++) {
            int sx = x + 30;
            int sy = y + 40 + i * 35;
            
            boolean hover = mouseX >= sx && mouseX < sx + 120 && mouseY >= sy && mouseY < sy + 25;
            int backColor = selectedSlot == i ? 0x8800D6E8 : (hover ? 0x4400D6E8 : 0x22000000);
            context.fill(sx, sy, sx + 120, sy + 25, backColor);

            int skillID = pData.getSlot(activePreset, i);
            String label = "Slot " + (i + 1) + ": ";
            if (skillID >= 0 && aData.hasCategory()) {
                Skill skill = aData.getCategory().getSkill(skillID);
                label += skill.getName();
                context.drawTexture(skill.getHintIcon(), sx + 5, sy + 5, 15, 15, 0, 0, 32, 32, 32, 32);
            } else {
                label += "<Empty>";
            }
            context.drawText(textRenderer, label, sx + 25, sy + 8, 0xFFFFFF, false);
        }

        if (selectedSlot != -1) {
            renderSkillSelector(context, x + 180, y, mouseX, mouseY);
        }
    }

    private void renderSkillSelector(DrawContext context, int x, int y, int mx, int my) {
        AbilityData aData = AbilityData.get(client.player);
        if (!aData.hasCategory()) return;

        Category cat = aData.getCategory();
        context.fill(x, y, x + 120, y + 180, 0xCC000000);
        context.drawText(textRenderer, "Select Skill:", x + 5, y + 5, 0x00D6E8, false);

        int count = 0;
        for (int i = 0; i < cat.getSkillCount(); i++) {
            Skill s = cat.getSkill(i);
            if (aData.isSkillLearned(s)) {
                int sy = y + 20 + count * 20;
                boolean hover = mx >= x && mx < x + 120 && my >= sy && my < sy + 18;
                context.drawText(textRenderer, s.getName(), x + 10, sy, hover ? 0x00D6E8 : 0xFFFFFF, false);
                count++;
            }
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
        drawMouseoverTooltip(context, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        for (int i = 0; i < 4; i++) {
            int sx = x + 30;
            int sy = y + 40 + i * 35;
            if (mouseX >= sx && mouseX < sx + 120 && mouseY >= sy && mouseY < sy + 25) {
                selectedSlot = (selectedSlot == i) ? -1 : i;
                return true;
            }
        }

        if (selectedSlot != -1) {
            int sx = x + 180;
            AbilityData aData = AbilityData.get(client.player);
            Category cat = aData.getCategory();
            int count = 0;
            for (int i = 0; i < cat.getSkillCount(); i++) {
                Skill s = cat.getSkill(i);
                if (aData.isSkillLearned(s)) {
                    int sy = y + 20 + count * 20;
                    if (mouseX >= sx && mouseX < sx + 120 && mouseY >= sy && mouseY < sy + 18) {
                        PresetData pData = PresetData.get(client.player);
                        int pIdx = pData.getActivePreset();
                        ClientPlayNetworking.send(new NetworkManager.PresetEditPayload(pIdx, selectedSlot, i));
                        selectedSlot = -1;
                        return true;
                    }
                    count++;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
