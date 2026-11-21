package cn.academy.ability.client.ui;

import cn.academy.ACItems;
import cn.academy.Resources;
import cn.academy.ability.AbilityLocalization;
import cn.academy.ability.Category;
import cn.academy.ability.Skill;
import cn.academy.ability.develop.DevelopData;
import cn.academy.ability.develop.DevelopData.DevState;
import cn.academy.ability.develop.DeveloperType;
import cn.academy.ability.develop.IDeveloper;
import cn.academy.ability.develop.LearningHelper;
import cn.academy.ability.develop.action.DevelopActionLevel;
import cn.academy.ability.develop.action.DevelopActionReset;
import cn.academy.ability.develop.action.DevelopActionSkill;
import cn.academy.ability.develop.condition.DevConditionDep;
import cn.academy.ability.develop.condition.IDevCondition;
import cn.academy.block.tileentity.TileDeveloper;
import cn.academy.core.client.ui.WirelessPage;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.util.LocalHelper;
import cn.lambdalib2.cgui.CGui;
import cn.lambdalib2.cgui.CGuiScreen;
import cn.lambdalib2.cgui.Widget;
import cn.lambdalib2.cgui.component.Component;
import cn.lambdalib2.cgui.component.DrawTexture;
import cn.lambdalib2.cgui.component.ProgressBar;
import cn.lambdalib2.cgui.component.TextBox;
import cn.lambdalib2.cgui.component.Tint;
import cn.lambdalib2.cgui.event.FrameEvent;
import cn.lambdalib2.cgui.event.GuiEvent;
import cn.lambdalib2.cgui.event.KeyEvent;
import cn.lambdalib2.cgui.event.LeftClickEvent;
import cn.lambdalib2.cgui.loader.CGUIDocument;
import cn.lambdalib2.render.font.IFont;
import cn.lambdalib2.render.font.IFont.FontAlign;
import cn.lambdalib2.render.font.IFont.FontOption;
import cn.lambdalib2.render.legacy.LegacyShaderProgram;
import cn.lambdalib2.render.legacy.ShaderMono;
import cn.lambdalib2.s11n.network.Future;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.util.Colors;
import cn.lambdalib2.util.GameTimer;
import cn.lambdalib2.util.HudUtils;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.RenderUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.StringHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.function.DoubleConsumer;
import java.util.stream.Collectors;

import static cn.lambdalib2.render.legacy.GL11.*;
import static cn.lambdalib2.render.legacy.GL13.*;
import static cn.lambdalib2.render.legacy.GL20.*;
import static cn.lambdalib2.util.MathUtils.*;

/**
 * private object Common of SkillTree.scala (client only).
 */
final class Common {

    private Common() {}

    private static Widget template_;

    private static Widget template() {
        if (template_ == null) {
            template_ = CGUIDocument.read(Resources.getGui("rework/page_developer")).getWidget("main");
        }
        return template_;
    }

    private static final Identifier texAreaBack = Resources.preloadTexture("guis/effect/effect_developer_background");
    private static final Identifier texSkillBack = Resources.preloadMipmapTexture("guis/developer/skill_back");
    private static final Identifier texSkillMask = Resources.preloadMipmapTexture("guis/developer/skill_radial_mask");
    private static final Identifier texSkillOutline = Resources.preloadMipmapTexture("guis/developer/skill_outline");
    private static final Identifier texLine = Resources.preloadMipmapTexture("guis/developer/line");
    private static final Identifier texViewOutline = Resources.preloadMipmapTexture("guis/developer/skill_view_outline");
    private static final Identifier texViewOutlineGlow = Resources.preloadMipmapTexture("guis/developer/skill_view_outline_glow");
    private static final Identifier texButtonLearn = Resources.getTexture("guis/button/button_learn");
    private static final Identifier texButtonReset = Resources.getTexture("guis/button/button_reset");
    private static final Identifier texButton      = Resources.getTexture("guis/developer/button");

    private static final FontOption foSkillTitle = new FontOption(12, FontAlign.CENTER);
    private static final FontOption foSkillDesc = new FontOption(9, FontAlign.CENTER);
    private static final FontOption foSkillProg = new FontOption(8, FontAlign.CENTER, Colors.fromHexColor(0xffa1e1ff));
    private static final FontOption foSkillUnlearned = new FontOption(10, FontAlign.CENTER, Colors.fromHexColor(0xffff5555));
    private static final FontOption foSkillUnlearned2 = new FontOption(10, FontAlign.CENTER, Colors.fromHexColor(0xaaffffff));
    private static final FontOption foSkillReq = new FontOption(9, FontAlign.RIGHT, Colors.fromHexColor(0xaaffffff));
    private static final FontOption foSkillReqDetail = new FontOption(9, FontAlign.LEFT, Colors.fromHexColor(0xeeffffff));
    private static final FontOption foSkillReqDetail2 = new FontOption(9, FontAlign.LEFT, Colors.fromHexColor(0xffee5858));
    private static final FontOption foLevelTitle = new FontOption(12, FontAlign.CENTER);
    private static final FontOption foLevelReq = new FontOption(9, FontAlign.CENTER);

    private static final IFont Font = Resources.font();
    private static final IFont FontBold = Resources.fontBold();

    private static final LegacyShaderProgram shaderProg = new LegacyShaderProgram();

    static {
        shaderProg.linkShader(Resources.getShader("skill_progbar.frag"), GL_FRAGMENT_SHADER);
        shaderProg.linkShader(Resources.getShader("skill_progbar.vert"), GL_VERTEX_SHADER);
        shaderProg.compile();
    }

    private static final ShaderMono shaderMono = ShaderMono.instance();

    private static final int posProgress = shaderProg.getUniformLocation("progress");

    private static final LocalHelper local = LocalHelper.at("ac.skill_tree");

    static {
        shaderProg.useProgram();

        {
            glUniform1i(shaderProg.getUniformLocation("texCircle"), 0);
            glUniform1i(shaderProg.getUniformLocation("texGradient"), 1);
            glUniform1f(posProgress, 0.7f);
        }
        glUseProgram(0);
    }

    // This event is posted on global GuiEventBus to query for widget reload. Each gui instance must by itself respond to it.
    static class RebuildEvent implements GuiEvent {}

    static PlayerEntity player() {
        return MinecraftClient.getInstance().player;
    }

    static Widget initialize(CGui gui) {
        return initialize(null, gui);
    }

    static Widget initialize(IDeveloper developer, CGui gui) {
        Widget ret = template().copy();

        AbilityData aData = AbilityData.get(player());
        IDeveloper developer_ = developer;
        DevelopData devData = DevelopData.get(player());

        Widget area = ret.getWidget("parent_right/area");

        ItemStack held = player().getStackInHand(Hand.MAIN_HAND);
        if (!aData.hasCategory()) {
            initConsole(area, devData, developer_);
        } else if (held != null && held.getItem() == ACItems.magnetic_coil) {
            initReset(area, devData, developer_);
        } else { // Initialize skill area
            final double back_scale = 1.01;
            final double back_scale_inv = 1 / back_scale;
            final double max_du = back_scale - 1;
            final int max_du_skills = 10;

            float[] dxy = { 0.0f, 0.0f };

            area.listen(FrameEvent.class, (w, evt) -> {
                CGui gui2 = area.getGui();

                dxy[0] = clampf(0, 1, gui2.getMouseX() / gui2.getWidth()) - 0.5f;
                dxy[1] = clampf(0, 1, gui2.getMouseY() / gui2.getHeight()) - 0.5f;

                // Draw background
                RenderUtils.loadTexture(texAreaBack);
                HudUtils.rawRect(0, 0, scale(dxy[0] * max_du, back_scale_inv), scale(dxy[1] * max_du, back_scale_inv),
                    area.transform.width, area.transform.height,
                    back_scale_inv, back_scale_inv);
            });

            if (aData.hasCategory()) {
                List<Skill> skills = aData.getCategory().getSkillList().stream()
                    .filter(skill -> LearningHelper.canBePotentiallyLearned(aData, skill))
                    .filter(Skill::isEnabled)
                    .collect(Collectors.toList());

                for (int idx = 0; idx < skills.size(); ++idx) {
                    Skill skill = skills.get(idx);
                    final int StateIdle = 0;
                    final int StateHover = 1;
                    final double TransitTime = 0.1;

                    final float WidgetSize = 16.0f;
                    final float ProgSize = 31.0f;
                    final float TotalSize = 23.0f;
                    final float IconSize = 14.0f;
                    final float ProgAlign = (TotalSize - ProgSize) / 2;
                    final float Align = (TotalSize - IconSize) / 2;
                    final float DrawAlign = (WidgetSize - TotalSize) / 2;

                    boolean learned = aData.isSkillLearned(skill);

                    Widget widget = new Widget();
                    float sx = skill.guiX, sy = skill.guiY;

                    double[] lastTransit = { GameTimer.getTime() - 2 };
                    int[] state = { StateIdle };
                    double creationTime = GameTimer.getTime();
                    double blendOffset = idx * 0.08 + 0.1;

                    boolean parentLearned = skill.getParent() == null || aData.isSkillLearned(skill.getParent());
                    double mAlpha = learned ? 1.0 : parentLearned ? 0.7 : 0.25;

                    List<Skill> linked = new ArrayList<>();
                    if (skill.getParent() != null) {
                        linked.add(skill.getParent());
                    }
                    // Port addition: in the categories added by the port (Mental Out), the other dependencies of a
                    // skill are linked too, so that the tree shows every requirement. The original ones are unchanged.
                    if (skill.getCategory() != null && skill.getCategory().isAddedContent()) {
                        for (IDevCondition cond : skill.getDevConditions()) {
                            if (cond instanceof DevConditionDep dep && !linked.contains(dep.dependency) &&
                                    dep.dependency.getCategory() == skill.getCategory()) {
                                linked.add(dep.dependency);
                            }
                        }
                    }
                    List<DoubleConsumer> lineDrawers = new ArrayList<>();
                    for (Skill parent : linked) {
                        double cx = skill.guiX + WidgetSize / 2, cy = skill.guiY + WidgetSize / 2;
                        double pcx = parent.guiX + WidgetSize / 2, pcy = parent.guiY + WidgetSize / 2;
                        double px = pcx - cx, py = pcy - cy;
                        double norm = Math.sqrt(px * px + py * py);
                        double ldx = px/norm*12.2, ldy = py/norm*12.2;

                        lineDrawers.add(drawLine(px + WidgetSize / 2 - ldx, py + WidgetSize / 2 - ldy,
                            WidgetSize / 2 + ldx, WidgetSize / 2 + ldy, 5.5, mAlpha * (learned ? 1.0 : 0.4)));
                    }

                    widget.pos(sx, sy).size(WidgetSize, WidgetSize);
                    widget.listen(FrameEvent.class, (w, evt) -> {
                        double time = GameTimer.getTime();

                        widget.pos(sx - dxy[0] * max_du_skills, sy - dxy[1] * max_du_skills);
                        widget.dirty = true;

                        double transitProgress = clampd(0, 1, (time - lastTransit[0]) / TransitTime);
                        double scale;
                        if (state[0] == StateIdle) {
                            scale = lerp(1.2, 1, clampd(0, 1, transitProgress));
                        } else if (state[0] == StateHover) {
                            scale = lerp(1, 1.2, clampd(0, 1, transitProgress));
                        } else {
                            throw new IllegalStateException("MatchError: " + state[0]);
                        }

                        // Transit state
                        if (transitProgress == 1) {
                            if (state[0] == StateIdle && evt.hovering) {
                                state[0] = StateHover;
                                lastTransit[0] = GameTimer.getTime();
                            } else if (state[0] == StateHover && !evt.hovering) {
                                state[0] = StateIdle;
                                lastTransit[0] = GameTimer.getTime();
                            }
                        }

                        double dt = Math.max(0, time - creationTime - blendOffset);
                        double backAlpha = mAlpha * clampd(0, 1, dt * 10.0);
                        double iconAlpha = mAlpha * clampd(0, 1, (dt - 0.08) * 10.0);
                        float progressBlend = (float) clampd(0, 1, (dt - 0.12) * 2.0);
                        double lineBlend = clampd(0, 1, dt * 5.0);

                        glEnable(GL_DEPTH_TEST);
                        glPushMatrix();

                        glTranslated(DrawAlign, DrawAlign, 10);

                        glTranslated(TotalSize/2, TotalSize/2, 0);
                        glScaled(scale, scale, 1);
                        glTranslated(-TotalSize/2, -TotalSize/2, 0);

                        // Draw back without depth writing
                        glColor4d(1, 1, 1, backAlpha);
                        glDepthMask(false);
                        RenderUtils.loadTexture(texSkillBack);
                        HudUtils.rect(0, 0, TotalSize, TotalSize);

                        // Draw outline back
                        RenderUtils.loadTexture(texSkillOutline);
                        glColor4d(0.2, 0.2, 0.2, backAlpha * 0.6);
                        HudUtils.rect(ProgAlign, ProgAlign, ProgSize, ProgSize);
                        glColor4f(1, 1, 1, 1);

                        // Draw back as a depth mask
                        glDepthMask(true);
                        glEnable(GL_ALPHA_TEST);
                        glColorMask(false, false, false, false);
                        glAlphaFunc(GL_GREATER, 0.3f);

                        RenderUtils.loadTexture(texSkillBack);
                        HudUtils.rect(0, 0, TotalSize, TotalSize);

                        glPushMatrix();
                        glTranslated(0, 0, 1);
                        RenderUtils.loadTexture(texSkillOutline);
                        glAlphaFunc(GL_GREATER, 0.5f);
                        HudUtils.rect(ProgAlign, ProgAlign, ProgSize, ProgSize);
                        glPopMatrix();

                        glDisable(GL_ALPHA_TEST);
                        glColorMask(true, true, true, true);
                        glDepthMask(false);

                        // Draw skill
                        glColor4d(1, 1, 1, iconAlpha);
                        glDepthFunc(GL_EQUAL);
                        RenderUtils.loadTexture(skill.getHintIcon());
                        if (!learned) {
                            glUseProgram(shaderMono.getProgramID());
                        }
                        HudUtils.rect(Align, Align, IconSize, IconSize);
                        glUseProgram(0);
                        glDepthFunc(GL_LEQUAL);

                        // Progress bar (if learned)
                        glColor4d(1, 1, 1, 1);
                        if (learned) {
                            glDisable(GL_DEPTH_TEST);

                            shaderProg.useProgram();
                            glUniform1f(posProgress, progressBlend * aData.getSkillExp(skill));

                            glActiveTexture(GL_TEXTURE0);
                            RenderUtils.loadTexture(texSkillOutline);

                            glActiveTexture(GL_TEXTURE1);
                            int texture1Binding = glGetInteger(GL_TEXTURE_BINDING_2D);
                            RenderUtils.loadTexture(texSkillMask);

                            HudUtils.rect(ProgAlign, ProgAlign, ProgSize, ProgSize);

                            glBindTexture(GL_TEXTURE_2D, texture1Binding);
                            glActiveTexture(GL_TEXTURE0);

                            glUseProgram(0);
                            glEnable(GL_DEPTH_TEST);
                        }

                        glPopMatrix();

                        glDepthFunc(GL_NOTEQUAL);
                        glPushMatrix();
                        glTranslated(0, 0, 11);
                        for (DoubleConsumer lineDrawer : lineDrawers) {
                            lineDrawer.accept(lineBlend);
                        }
                        glPopMatrix();

                        glDepthFunc(GL_LEQUAL);
                        glDisable(GL_DEPTH_TEST);
                    });

                    widget.listen(LeftClickEvent.class, () -> {
                        Widget cover = skillViewArea(skill, aData, gui, developer_);

                        widget.getGui().addWidget(cover);
                    });


                    area.addWidget(widget);
                }
            }
        }

        { // Initialize left ability panel
            Widget panel = ret.getWidget("parent_left/panel_ability");

            Identifier icon;
            String name;
            float prog;
            Category cat = aData.getCategoryNullable();
            if (cat != null) {
                icon = cat.getDeveloperIcon();
                name = cat.getDisplayName();
                prog = Math.max(0.02f, aData.getLevelProgress());
            } else {
                icon = Resources.getTexture("guis/icons/icon_nocategory");
                name = "N/A";
                prog = 0.0f;
            }

            panel.getWidget("logo_ability").getComponent(DrawTexture.class).setTex(icon);
            panel.getWidget("text_abilityname").getComponent(TextBox.class).setContent(name);
            panel.getWidget("logo_progress").getComponent(ProgressBar.class).progress = prog;
            panel.getWidget("text_level").getComponent(TextBox.class).setContent(AbilityLocalization.instance.levelDesc(aData.getLevel()));

            {
                CPData cpData = CPData.get(player());
                panel.getWidget("text_exp").getComponent(TextBox.class).setContent("EXP " + (int) (aData.getLevelProgress() * 100)+"%");

            }

            if (developer != null && aData.hasCategory() && LearningHelper.canLevelUp(developer.getDeveloperType(), aData)) {
                Widget btn = panel.getWidget("btn_upgrade");
                btn.transform.doesDraw = true;
                btn.listen(LeftClickEvent.class, () -> {
                    Widget cover = levelUpArea(aData, gui, developer_);

                    gui.addWidget(cover);
                });
                panel.removeWidget("text_level");
            }
        }

        { // Initialize machine panel
            Widget panel = ret.getWidget("parent_left/panel_machine");

            Widget wProgPower = panel.getWidget("progress_power");
            ProgressBar progPower = wProgPower.getComponent(ProgressBar.class);

            Widget wProgRate = panel.getWidget("progress_syncrate");
            ProgressBar progRate = wProgRate.getComponent(ProgressBar.class);

            Widget wirelessButton = panel.getWidget("button_wireless");

            if (developer != null) {
                wProgPower.listen(FrameEvent.class, () -> {
                    progPower.progress = developer.getEnergy() / developer.getMaxEnergy();
                });
                progRate.progress = developer.getDeveloperType().syncRate;
                if (developer instanceof TileDeveloper) {
                    TileDeveloper tile = (TileDeveloper) developer;
                    send(SkillTreeNetDelegate.MSG_GET_NODE, tile, Future.create((String result) -> {
                        panel.getWidget("button_wireless/text_nodename").getComponent(TextBox.class).content =
                            result != null ? result : "N/A";
                    }));
                    panel.getWidget("button_wireless").listen(LeftClickEvent.class, () -> {
                        Widget wirelessPage = WirelessPage.userPage(tile).window().centered();
                        Widget cover = blackCover(gui);
                        cover.addWidget(wirelessPage);

                        cover.listen(LeftClickEvent.class, () -> cover.getComponent(Cover.class).end());
                        cover.listen(CloseEvent.class, () -> gui.postEvent(new RebuildEvent()));

                        gui.addWidget("link_page", cover);
                    });
                } else {
                    panel.getWidget("button_wireless").transform.doesDraw = false;
                    panel.getWidget("text_wireless").transform.doesDraw = false;
                }

            } else {
                ret.getWidget("parent_left/ui_left").getComponent(DrawTexture.class).setTex(Resources.getTexture("guis/ui/ui_developerleft_skilltree"));
                panel.transform.doesDraw = false;
            }
        }

        return ret;
    }

    /** def scale(x) of initialize */
    private static double scale(double x, double back_scale_inv) {
        return (x - 0.5) * back_scale_inv + 0.5;
    }

    private static DoubleConsumer drawLine(double x0, double y0, double x1, double y1,
                                           double width, double alpha) {
        double dx = x1 - x0, dy = y1 - y0;
        double norm = Math.sqrt(dx * dx + dy * dy);
        double nx = -dy/norm/2*width, ny = dx/norm/2*width;

        return (progress) -> {
            double xx = lerp(x0, x1, progress), yy = lerp(y0, y1, progress);

            RenderUtils.loadTexture(texLine);
            glColor4d(1, 1, 1, alpha);

            glBegin(GL_QUADS);

            glTexCoord2d(0, 0);
            glVertex2d(x0 - nx, y0 - ny);

            glTexCoord2d(0, 1);
            glVertex2d(x0 + nx, y0 + ny);

            glTexCoord2d(1, 1);
            glVertex2d(xx + nx, yy + ny);

            glTexCoord2d(1, 0);
            glVertex2d(xx - nx, yy - ny);

            glEnd();
        };
    }

    private static double normalize(double x, double absmax) {
        return Math.min(Math.abs(x), absmax) * Math.signum(x);
    }

    private static Widget blackCover(CGui gui) {
        Widget ret = new Widget();
        ret.addComponent(new Cover());
        ret.size(gui.getWidth(), gui.getHeight());

        return ret;
    }

    private static Widget levelUpArea(AbilityData data, CGui gui, IDeveloper developer) {
        Widget ret = blackCover(gui);

        {
            Widget wid = new Widget();
            wid.centered().size(50, 50);

            DevelopActionLevel action = new DevelopActionLevel();
            double estmCons = LearningHelper.getEstimatedConsumption(player(), developer.getDeveloperType(), action);

            Widget textArea = new Widget().size(0, 10).centered().pos(0, 25);

            String[] hint = { local.get("level_question") };
            double[] progress = { 0 };
            boolean[] canClose = { true };
            boolean[] shouldRebuild = { false };

            Identifier icon = Resources.getTexture("abilities/condition/any" + (data.getLevel()+1));

            wid.listen(FrameEvent.class, () -> {
                drawActionIcon(icon, progress[0], progress[0] == 1);
            });

            String lvltext = local.getFormatted("uplevel", AbilityLocalization.instance.levelDesc(data.getLevel()+1));
            String reqtext = local.get("req") + String.format(" %.0f", estmCons);
            textArea.listen(FrameEvent.class, () -> {
                Font.draw(lvltext, 0, 3, foLevelTitle);
                Font.draw(reqtext, 0, 16, foLevelReq);
                Font.draw(hint[0], 0, 26, foLevelReq);
            });

            Widget button = newButton().centered().pos(0, 40);
            button.listen(LeftClickEvent.class, () -> {
                if (developer.getEnergy() < estmCons) {
                    hint[0] = local.get("noenergy");
                } else {
                    DevelopData devData = DevelopData.get(player());
                    devData.reset();
                    canClose[0] = false;

                    send(SkillTreeNetDelegate.MSG_START_LEVEL, devData, developer);
                    ret.listen(FrameEvent.class, () -> {
                        switch (devData.getState()) {
                            case IDLE:
                                break;

                            case DEVELOPING:
                                hint[0] = local.get("dev_developing");
                                progress[0] = devData.getDevelopProgress();
                                break;

                            case DONE:
                                hint[0] = local.get("dev_successful");
                                progress[0] = 1;
                                canClose[0] = true;
                                shouldRebuild[0] = true;
                                break;

                            case FAILED:
                                hint[0] = local.get("dev_failed");
                                canClose[0] = true;
                                break;
                        }
                    });
                }

                button.dispose();
            });

            textArea.addWidget(button);
            ret.addWidget(textArea);
            ret.listen(LeftClickEvent.class, () -> {
                if (canClose[0]) {
                    if (shouldRebuild[0]) {
                        gui.postEvent(new RebuildEvent());
                    } else {
                        ret.getComponent(Cover.class).end();
                    }
                }
            });
            ret.addWidget(wid);
        }

        return ret;
    }

    /** case class CondTag(cond: IDevCondition, accepted: Boolean) extends Component("CondTag") */
    static class CondTag extends Component {
        final IDevCondition cond;
        final boolean accepted;

        CondTag(IDevCondition cond, boolean accepted) {
            super("CondTag");
            this.cond = cond;
            this.accepted = accepted;
        }
    }

    private static Widget skillViewArea(Skill skill, AbilityData data, CGui gui, IDeveloper developer) {
        Widget ret = blackCover(gui);

        {
            Widget skillWid = new Widget();
            skillWid.centered().size(50, 50);

            boolean learned = data.isSkillLearned(skill);
            boolean[] canClose = { true };
            boolean[] shouldRebuild = { false };

            Widget textArea = new Widget().size(0, 10).centered().pos(0, 25);
            if (learned) {
                skillWid.listen(FrameEvent.class, () -> {
                    drawActionIcon(skill.getHintIcon(), 0, false);
                });
                textArea.listen(FrameEvent.class, () -> {
                    FontBold.draw(skill.getDisplayName(), 0, 3, foSkillTitle);
                    Font.draw(local.get("skill_exp") + (int) (data.getSkillExp(skill) * 100) + "%", 0, 15, foSkillProg);
                    Font.drawSeperated(skill.getDescription(), 0, 24, 200, foSkillDesc);
                });
            } else {
                double[] progress = { 0 };
                String[] message = { null };  // Option[String]

                skillWid.listen(FrameEvent.class, () -> {
                    drawActionIcon(skill.getHintIcon(), progress[0], progress[0] == 1);
                });

                String skillNameText = skill.getDisplayName() + " (LV " + skill.getLevel() + ")";
                textArea.listen(FrameEvent.class, () -> {
                    FontBold.draw(skillNameText, 0, 3, foSkillTitle);
                    Font.draw(local.get("skill_not_learned"), 0, 15, foSkillUnlearned);
                });

                if (developer != null) {
                    DevelopActionSkill action = new DevelopActionSkill(skill);
                    double estmCons = LearningHelper.getEstimatedConsumption(player(), developer.getDeveloperType(), action);

                    List<IDevCondition> conditions = skill.getDevConditions().stream()
                        .filter(IDevCondition::shouldDisplay)
                        .collect(Collectors.toList());
                    final int CondIconSize = 14;
                    final int CondIconStep = 16;
                    final int len = CondIconStep * conditions.size();

                    textArea.listen(FrameEvent.class, () -> {
                        Font.draw(local.get("req"), -len/2 - 2, 28, foSkillReq);
                    });

                    for (int idx = 0; idx < conditions.size(); ++idx) {
                        IDevCondition cond = conditions.get(idx);
                        Widget widget = new Widget().size(CondIconSize, CondIconSize)
                            .pos(-len/2 + CondIconStep * idx, 25).size(CondIconSize, CondIconSize);

                        DrawTexture tex = new DrawTexture(cond.getIcon());
                        boolean accepted = cond.accepts(data, developer, skill);

                        if (!accepted) {
                            tex.setShaderId(shaderMono.getProgramID());
                        }

                        widget.addComponent(tex);

                        widget.addComponent(new CondTag(cond, accepted));
                        textArea.addWidget(widget);
                    }

                    textArea.listen(FrameEvent.class, () -> {
                        Widget w = gui.getHoveringWidget();
                        if (w != null) {
                            CondTag tag = w.getComponent(CondTag.class);
                            if (tag != null) {
                                Font.draw("(" + tag.cond.getHintText() + ")", len/2 + 3, 27,
                                    tag.accepted ? foSkillReqDetail : foSkillReqDetail2);
                            }
                        }
                    });

                    textArea.listen(FrameEvent.class, () -> {
                        if (message[0] != null) {
                            Font.draw(message[0], 0, 40, foSkillUnlearned2);
                        } else {
                            Font.draw(String.format(local.get("learn_question"), String.format("%.0f", estmCons)),
                                0, 40, foSkillUnlearned2);
                        }
                    });

                    Widget button = newButton().centered().pos(0, 55);

                    button.listen(LeftClickEvent.class, () -> {
                        if (developer.getEnergy() < estmCons) {
                            message[0] = local.get("noenergy");
                        } else if (skill.getLevel() > data.getLevel()) {
                            message[0] = local.getFormatted("level_fail", skill.getLevel());
                        } else if (!action.validate(player(), developer)) {
                            message[0] = local.get("condition_fail");
                        } else {
                            // start developing
                            DevelopData devData = DevelopData.get(player());
                            devData.reset();

                            send(SkillTreeNetDelegate.MSG_START_SKILL, devData, developer, skill);
                            canClose[0] = false;
                            ret.listen(FrameEvent.class, () -> {
                                switch (devData.getState()) {
                                    case IDLE:
                                        break;
                                    case DEVELOPING:
                                        message[0] = local.get("progress") + String.format(" %.0f%%", devData.getDevelopProgress() * 100);
                                        progress[0] = devData.getDevelopProgress();
                                        break;
                                    case DONE:
                                        message[0] = local.get("dev_successful");
                                        shouldRebuild[0] = true;
                                        progress[0] = 1.0;
                                        canClose[0] = true;
                                        break;

                                    case FAILED:
                                        canClose[0] = true;
                                        message[0] = local.get("dev_failed");
                                        break;
                                }
                            });
                        }

                        button.dispose();
                    });

                    textArea.addWidget(button);
                }
            }

            ret.addWidget(textArea);
            ret.addWidget(skillWid);

            ret.listen(LeftClickEvent.class, () -> {
                if (canClose[0]) {
                    if (shouldRebuild[0]) {
                        gui.postEvent(new RebuildEvent());
                    } else {
                        ret.getComponent(Cover.class).end();
                    }
                }
            });
        }

        return ret;
    }

    private static Widget newButton() {
        return new Widget()
            .size(64, 32).scale(.5f)
            .addComponent(new DrawTexture(texButton))
            .addComponent(new Tint(Colors.monoBlend(1, .6f), Colors.monoBlend(1, 1), true));
    }

    private static void drawActionIcon(Identifier icon, double progress, boolean glow) {
        final int BackSize = 50;
        final int IconSize = 27;
        final int IconAlign = (BackSize - IconSize) / 2;

        glPushMatrix();
        glTranslated(0, 0, 11);
        glColor4f(1, 1, 1, 1);

        RenderUtils.loadTexture(texSkillBack);
        HudUtils.rect(0, 0, BackSize, BackSize);

        RenderUtils.loadTexture(icon);
        HudUtils.rect(IconAlign, IconAlign, IconSize, IconSize);

        glUseProgram(shaderProg.getProgramID());

        glActiveTexture(GL_TEXTURE1);
        int texture1Binding = glGetInteger(GL_TEXTURE_BINDING_2D);
        RenderUtils.loadTexture(texSkillMask);

        glActiveTexture(GL_TEXTURE0);
        RenderUtils.loadTexture(glow ? texViewOutlineGlow : texViewOutline);

        glUniform1f(posProgress, (float) progress);
        HudUtils.rect(0, 0, BackSize, BackSize);

        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, texture1Binding);
        glActiveTexture(GL_TEXTURE0);

        glUseProgram(0);

        glPopMatrix();
    }

    private static String fmt(int x) {
        return x < 10 ? "0" + x : Integer.toString(x);
    }

    private static void initConsole(Widget area, DevelopData data, IDeveloper developer) {
        Console console = new Console(false, developer != null);

        if (developer != null) {
            console.add(new Command("learn", () -> {

                console.enqueue(printTask(Console.localized("dev_begin"), console));
                console.enqueue(printTask(Console.localized("progress", fmt(0)), console));
                send(SkillTreeNetDelegate.MSG_START_LEVEL, data, developer);
                data.reset();

                console.enqueue(new Task() {
                    @Override
                    public boolean isFinished() {
                        return data.getState() == DevState.FAILED || data.getState() == DevState.DONE;
                    }
                    @Override
                    public void update() {
                        console.output("\b\b\b" + fmt((int) (data.getDevelopProgress()*100)) + "%");
                    }
                    @Override
                    public void finish() {
                        console.outputln();
                        if (data.getState() == DevState.DONE) {
                            console.output(Console.localized("dev_succ"));
                        } else {
                            console.output(Console.localized("dev_fail"));
                        }

                        console.pause(0.5);
                        console.enqueueRebuild();
                    }
                });
            }));
        }

        area.addComponent(console);
    }

    private static void initReset(Widget area, DevelopData data, IDeveloper developer) {
        Console console = new Console(true, true);

        console.add(new Command("reset", () -> {
            if (DevelopActionReset.canReset(data.getEntity(), developer)) {
                console.enqueue(printTask(Console.localized("reset_begin"), console));
                console.enqueue(printTask(Console.localized("progress", fmt(0)), console));
                send(SkillTreeNetDelegate.MSG_RESET, data, developer);
                data.reset();

                console.enqueue(new Task() {
                    @Override
                    public boolean isFinished() {
                        return data.getState() == DevState.FAILED || data.getState() == DevState.DONE;
                    }
                    @Override
                    public void update() {
                        console.output("\b\b\b" + fmt((int) (data.getDevelopProgress()*100)) + "%");
                    }
                    @Override
                    public void finish() {
                        console.outputln();
                        if (data.getState() == DevState.DONE) {
                            console.output(Console.localized("reset_succ"));
                        } else {
                            console.output(Console.localized("reset_fail"));
                        }

                        console.pause(0.5);
                        console.enqueueRebuild();
                    }
                });
            } else {
                if (developer.getDeveloperType() != DeveloperType.ADVANCED) {
                    console.enqueue(printTask(Console.localized("reset_fail_dev"), console));
                } else {
                    console.enqueue(printTask(Console.localized("reset_fail_other"), console));
                }
            }
        }));

        area.addComponent(console);
    }

    static class CloseEvent implements GuiEvent {}

    static class Cover extends Component {

        private double lastTransit = GameTimer.getTime();
        private boolean ended = false;

        Cover() {
            super("cover");

            this.listen(FrameEvent.class, (w, e) -> {
                double time = GameTimer.getTime();
                double dt = time - lastTransit;

                widget.transform.width = widget.getGui().getWidth();
                widget.transform.height = widget.getGui().getHeight();

                double src = clampd(0, 1, dt / 0.2);
                double alpha = ended ? 1 - src : src;

                glColor4d(0, 0, 0, alpha * 0.7);
                HudUtils.colorRect(0, 0, widget.transform.width, widget.transform.height);

                if (ended && alpha == 0) {
                    widget.post(new CloseEvent());
                    widget.dispose();
                }

                widget.dirty = true;
            });
        }

        void end() {
            ended = true;
            lastTransit = GameTimer.getTime();
        }

    }

    static CGuiScreen newScreen() {
        return new TreeScreen();
    }

    static class TreeScreen extends CGuiScreen {
        // getGui.setDebug()

        @Override
        public boolean shouldPause() {
            return false;
        }
    }

    /** case class Command(name: String, callback: ()=>Any) */
    record Command(String name, Runnable callback) {}

    interface Task {
        default void begin() {}
        default void update() {}
        default void finish() {}

        boolean isFinished();
    }

    static abstract class TimedTask implements Task {
        abstract double life();

        private double creationTime = -1;

        double getCreationTime() {
            return creationTime;
        }

        @Override
        public void begin() {
            creationTime = GameTimer.getTime();
        }

        @Override
        public boolean isFinished() {
            return (GameTimer.getTime() - creationTime) >= life();
        }
    }

    static Task printTask(String str, Console console) {
        return new Task() {
            @Override
            public void begin() {
                console.output(str);
            }

            @Override
            public boolean isFinished() {
                return true;
            }
        };
    }

    static Task slowPrintTask(String str, Console console) {
        return new Task() {
            final double PerCharTime = 0.01;

            private int idx = 0;
            private double last = -1;

            @Override
            public void finish() {}

            @Override
            public void begin() {
                last = GameTimer.getTime();
            }

            @Override
            public void update() {
                double time = GameTimer.getTime();
                int n = (int) ((time - last) / PerCharTime);
                if (n > 0) {
                    int end = Math.min(str.length(), idx + n);
                    console.output(str.substring(idx, end));

                    last += n * PerCharTime;
                    idx = end;
                }
            }

            @Override
            public boolean isFinished() {
                return idx == str.length();
            }
        };
    }

    static class Console extends Component {
        private static final int MaxLines = 10;
        private static final FontOption FO = new FontOption(8);

        private static final String ConsoleHead = "OS >";

        private static final LocalHelper consoleLocal = local.subPath("console");

        static String localized(String id, Object... args) {
            return consoleLocal.getFormatted(id, args).replace("\\n", "\n");
        }

        final boolean emergency;
        final boolean hasDeveloper;

        private final Task inputTask = new Task() {
            @Override
            public void finish() {}
            @Override
            public void update() {}
            @Override
            public boolean isFinished() {
                return false;
            }
            @Override
            public void begin() {
                output(ConsoleHead);
            }
        };

        private final List<Command> commands = new ArrayList<>();
        private final Deque<String> outputs = new LinkedList<>();
        private final Queue<Task> taskQueue = new LinkedList<>();
        private Task currentTask = null;
        private String input = "";

        final List<String> numSeq;

        Console(boolean emergency, boolean hasDeveloper) {
            super("Console");
            this.emergency = emergency;
            this.hasDeveloper = hasDeveloper;

            enqueue(slowPrintTask(localized("init", player().getName().getString()), this));
            pause(0.4);

            numSeq = new ArrayList<>();
            for (int i = 1; i <= 6; ++i) {
                numSeq.add((i * 10 + RandUtils.nextInt(6) - 3) + "%");
            }
            numSeq.add((64 + RandUtils.nextInt(4)) + "%");
            numSeq.add(localized("boot_failed"));

            animSequence(0.3, numSeq.toArray(new String[0]));

            {
                String startupText;
                if (emergency) {
                    startupText = localized("override");
                } else if (hasDeveloper) {
                    startupText = localized("invalid_cat") + localized("learn_hint");
                } else {
                    startupText = localized("invalid_cat");
                }
                enqueue(slowPrintTask(startupText, this));
            }

            this.listen(FrameEvent.class, (w, e) -> {
                if (currentTask != null && currentTask.isFinished()) {
                    currentTask.finish();
                    currentTask = null;
                }

                if (currentTask != null) {
                    currentTask.update();
                }

                if (currentTask == null) {
                    if (taskQueue.isEmpty()) {
                        currentTask = inputTask;
                    } else {
                        currentTask = taskQueue.remove();
                    }
                    currentTask.begin();
                }

                int x = 5;
                IFont font = Resources.font();
                int y = 5;

                int idx = 0;
                for (String line : outputs) {
                    if (idx == outputs.size() - 1 && currentTask == inputTask) {
                        font.draw(line + input + ((((int) (GameTimer.getTime()*1000)) % 1000) < 500 ? "_" : ""), x, y, FO);
                    } else {
                        font.draw(line, x, y, FO);
                    }

                    y += 10;
                    ++idx;
                }

                if (this.widget.getGui().getWidget("link_page") == null) {
                    widget.gainFocus();
                }
            });

            // 1.12 Keyboard codes → GLFW (KEY_BACK, KEY_RETURN, KEY_NUMPADENTER); characters arrive with key 0
            this.listen(KeyEvent.class, (w, evt) -> {
                if (evt.keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                    if (input.length() > 0) {
                        input = input.substring(0, input.length() - 1);
                    }
                } else if (evt.keyCode == GLFW.GLFW_KEY_ENTER || evt.keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                    parseCommand(input);
                    input = "";
                } else if (StringHelper.isValidChar(evt.inputChar)) {
                    input += evt.inputChar;
                }
            });
        }

        void enqueue(Task task) {
            taskQueue.offer(task);
            if (currentTask == inputTask) {
                outputln(input);
                currentTask = null;
            }
        }

        void output(String content) {
            StringBuilder[] current = { refresh() };

            for (char ch : content.toCharArray()) {
                switch (ch) {
                    case '\b':
                        current[0].setLength(Math.max(0, current[0].length() - 1));
                        break;
                    case '\n':
                        outputs.addLast(current[0].toString());
                        outputs.addLast("");
                        current[0] = refresh();
                        break;
                    default:
                        current[0].append(ch);
                }
            }

            outputs.addLast(current[0].toString());

            while (outputs.size() > MaxLines) outputs.removeFirst();
        }

        private StringBuilder refresh() {
            return new StringBuilder(outputs.isEmpty() ? "" : outputs.removeLast());
        }

        void outputln(String content) {
            output(content + '\n');
        }

        void outputln() {
            output("\n");
        }

        void animSequence(double time, String... strs) {
            for (int i = 0; i < strs.length; ++i) {
                String s = strs[i];
                int idx = i;
                enqueue(new TimedTask() {
                    @Override
                    double life() {
                        return time;
                    }

                    @Override
                    public void finish() {
                        if (idx != strs.length - 1) {
                            output("\b".repeat(s.length()));
                        }
                    }

                    @Override
                    public void update() {}

                    @Override
                    public void begin() {
                        super.begin();
                        output(s);
                    }
                });
            }
        }

        void pause(double time) {
            enqueue(new TimedTask() {
                @Override
                double life() {
                    return time;
                }
            });
        }

        void enqueueRebuild() {
            enqueue(new Task() {
                @Override
                public boolean isFinished() {
                    return true;
                }

                @Override
                public void begin() {
                    widget.getGui().postEvent(new RebuildEvent());
                }
            });
        }

        /** += of the original */
        void add(Command command) {
            commands.add(command);
        }

        private void parseCommand(String cmd) {
            List<Command> matched = commands.stream().filter(c -> c.name().equals(cmd)).collect(Collectors.toList());
            if (matched.isEmpty()) {
                enqueue(printTask(localized("invalid_command"), this));
            } else {
                matched.get(0).callback().run();
            }
        }

    }

    private static void send(String channel, Object... pars) {
        NetworkMessage.sendToServer(SkillTreeNetDelegate.INSTANCE, channel, pars);
    }

}
