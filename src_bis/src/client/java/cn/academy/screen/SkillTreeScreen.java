package cn.academy.screen;

import cn.academy.AcademyCraft;
import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public class SkillTreeScreen extends Screen {

    private static final Identifier TEX_BACK = AcademyCraft.id("textures/guis/parent/parent_background.png");
    private static final Identifier TEX_UI   = AcademyCraft.id("textures/guis/ui/ui_developerleft_skilltree.png");

    private int backgroundWidth = 176;
    private int backgroundHeight = 187;

    public SkillTreeScreen() {
        super(Text.translatable("ac.app.skill_tree.name"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        
        RenderSystem.setShader(GameRenderer::getPositionTexProgram);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();

        int x = (width - backgroundWidth) / 2;
        int y = (height - backgroundHeight) / 2;

        // Draw faithful AcademyCraft background
        context.drawTexture(TEX_BACK, x, y, 0, 0, 176, 187, 176, 187);
        context.drawTexture(TEX_UI,   x, y, 0, 0, 176, 187, 256, 256);

        AbilityData data = AbilityData.get(client.player);
        if (data.hasCategory()) {
            Category cat = data.getCategory();
            context.drawText(textRenderer, Text.translatable(cat.getDisplayName()), x + 10, y + 10, 0x00D6E8, false);
            
            // Render basic skill list
            for (int i = 0; i < cat.getSkillCount(); i++) {
                Skill skill = cat.getSkill(i);
                boolean learned = data.isSkillLearned(skill);
                int color = learned ? 0xFFFFFF : 0x444444;
                context.drawText(textRenderer, skill.getName(), x + 20, y + 30 + i * 12, color, false);
                if (learned) {
                    float exp = data.getSkillExp(skill);
                    context.drawText(textRenderer, String.format("%.1f%%", exp * 100), x + 120, y + 30 + i * 12, 0x00D6E8, false);
                }
            }
        }

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() { return false; }
}
