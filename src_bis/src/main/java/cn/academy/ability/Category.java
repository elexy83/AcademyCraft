package cn.academy.ability;

import com.google.common.collect.ImmutableList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * An Ability Category. Describes the skills that this category contains and various info.
 * Register via {@link CategoryManager#register(Category)} at mod init stage.
 *
 * Port notes:
 * - SideUtils.isClient() replaced with FabricLoader.getInstance().getEnvironmentType().
 * - org.lwjgl.util.Color removed; colorStyle stored as packed int RGBA.
 * - Resources.getTexture() replaced with AcademyCraft.id()-based Identifier.
 * - I18n.translateToLocal() replaced with net.minecraft.text.Text.translatable().
 */
public class Category {

    private final List<Skill> skillList = new ArrayList<>();
    private final List<Controllable> ctrlList = new ArrayList<>();

    private final String name;
    int catID = -1;

    protected Identifier icon, overlay, developerIcon;

    /** RGBA color style packed as 0xRRGGBBAA. Default white (opaque). */
    @Environment(EnvType.CLIENT)
    private int colorStyle;

    public Category(String name) {
        this.name = name;
        this.icon = initIcon();
        this.overlay = initOverlayIcon();
        this.developerIcon = initDeveloperIcon();
    }

    /** Set color style (alpha defaults to 255). */
    @Environment(EnvType.CLIENT)
    public void setColorStyle(int r, int g, int b) {
        setColorStyle(r, g, b, 255);
    }

    @Environment(EnvType.CLIENT)
    public void setColorStyle(int r, int g, int b, int a) {
        this.colorStyle = ((r & 0xFF) << 24) | ((g & 0xFF) << 16) | ((b & 0xFF) << 8) | (a & 0xFF);
    }

    /** @return packed RGBA int */
    @Environment(EnvType.CLIENT)
    public int getColorStyle() {
        return colorStyle;
    }

    public void addSkill(Skill skill) {
        if (getSkill(skill.getName()) != null)
            throw new RuntimeException("Duplicate skill " + skill.getName() + " in category " + name);
        skillList.add(skill);
        addControllable(skill);
        skill.addedSkill(this, skillList.size() - 1);
    }

    public int getSkillID(Skill s) {
        return skillList.indexOf(s);
    }

    public int getSkillCount() {
        return skillList.size();
    }

    public Skill getSkill(int id) {
        return (id >= skillList.size() || id < 0) ? null : skillList.get(id);
    }

    public boolean containsSkill(Skill skill) {
        return skill == getSkill(skill.getID());
    }

    public Skill getSkill(String name) {
        for (Skill s : skillList)
            if (s.getName().equals(name))
                return s;
        return null;
    }

    public List<Skill> getSkillList() {
        return ImmutableList.copyOf(skillList);
    }

    public List<Skill> getSkillsOfLevel(int level) {
        List<Skill> ret = new ArrayList<>();
        for (Skill s : skillList)
            if (s.getLevel() == level)
                ret.add(s);
        return ret;
    }

    public int getCategoryID() {
        return catID;
    }

    public void addControllable(Controllable c) {
        ctrlList.add(c);
        c.addedControllable(this, ctrlList.size() - 1);
    }

    public Controllable getControllable(int id) {
        if (id < 0 || id >= ctrlList.size())
            return null;
        return ctrlList.get(id);
    }

    public List<Controllable> getControllableList() {
        return ImmutableList.copyOf(ctrlList);
    }

    public Identifier getIcon()           { return icon; }
    public Identifier getDeveloperIcon()  { return developerIcon; }
    public Identifier getOverlayIcon()    { return overlay; }

    public String getName() { return name; }

    public String getDisplayName() {
        return "ac.ability." + name + ".name"; // use as translation key
    }

    /**
     * @return The progress increment rate configured for this category.
     * TODO: read from TOML/JSON config once ACConfig is ported.
     */
    public float getProgIncrRate() {
        return 1.0f; // placeholder; original read from Typesafe Config
    }

    protected Identifier initIcon() {
        return Identifier.of(cn.academy.AcademyCraft.MOD_ID, "textures/abilities/" + name + "/icon.png");
    }

    protected Identifier initOverlayIcon() {
        return Identifier.of(cn.academy.AcademyCraft.MOD_ID, "textures/abilities/" + name + "/icon_overlay.png");
    }

    protected Identifier initDeveloperIcon() {
        return Identifier.of(cn.academy.AcademyCraft.MOD_ID, "textures/guis/icons/icon_" + name + ".png");
    }
}
