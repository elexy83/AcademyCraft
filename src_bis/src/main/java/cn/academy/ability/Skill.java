package cn.academy.ability;

import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.ability.context.ContextManager;
import cn.academy.ability.context.KeyDelegate;
import cn.academy.ability.develop.DeveloperType;
import cn.academy.ability.develop.condition.DevConditionDep;
import cn.academy.ability.develop.condition.DevConditionDeveloperType;
import cn.academy.ability.develop.condition.DevConditionLevel;
import cn.academy.ability.develop.condition.IDevCondition;
import cn.academy.datapart.AbilityData;
import com.google.common.collect.ImmutableList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Skill is the basic control unit of an ESPer.
 *
 * Port notes:
 * - scala.Function1 removed; pure java.util.function.Function used everywhere.
 * - @SideOnly(Side.CLIENT) replaced with @Environment(EnvType.CLIENT).
 * - I18n.translateToLocal() replaced with net.minecraft.text.Text keys.
 * - ACConfig (Typesafe Config) replaced with placeholder float methods;
 *   TODO: connect to TOML config once ACConfig is ported.
 * - ResourceLocation → Identifier.
 */
public abstract class Skill extends Controllable {

    private Category category;
    private final List<IDevCondition> learningConditions = new ArrayList<>();
    private String fullName;
    private Skill parent;
    private int id;
    private final String name;
    private Identifier icon;
    private final int level;

    /** Position in the Skill Tree UI. */
    public float guiX, guiY;

    /** If true, getSkillExp() is called to query experience instead of stored value. */
    public boolean expCustomized = false;

    /** Whether this skill appears in the preset edit UI. */
    protected boolean canControl = true;

    /**
     * If true, icon/name lookup uses "generic" as category location instead
     * of the actual category name. Used for cross-category utility skills.
     */
    protected boolean isGeneric = false;

    public Skill(String name, int atLevel) {
        this.name = name;
        this.level = atLevel;
        this.fullName = "<unassigned>." + name;
        addDevCondition(new DevConditionLevel());
    }

    final void addedSkill(Category cat, int id) {
        this.category = cat;
        this.id = id;
        this.icon = initIcon();
        this.fullName = initFullName();
        this.addDevCondition(new DevConditionDeveloperType(getMinimumDeveloperType()));
        initSkill();
    }

    public void setPosition(float x, float y) {
        guiX = x;
        guiY = y;
    }

    /** Called after the skill is added to a category. Override to do additional setup. */
    protected void initSkill() {}

    public int getID()           { return id; }
    public int getLevel()        { return level; }
    public String getName()      { return name; }
    public String getFullName()  { return fullName; }

    public String getDisplayName() {
        return getTranslationKey("name");
    }

    public String getDescription() {
        return getTranslationKey("desc");
    }

    /** Translation key for skill properties: "ac.ability.<fullName>.<key>" */
    protected String getTranslationKey(String key) {
        return "ac.ability." + getFullName() + "." + key;
    }

    // ---- Config helpers (TODO: wire to actual config) ----

    public float getDamageScale()            { return getOptionalFloat("damage_scale",         1.0f); }
    public boolean isEnabled()               { return getOptionalBool("enabled",               true); }
    public boolean shouldDestroyBlocks()     { return getOptionalBool("destroy_blocks",        true); }
    public float getCPConsumeSpeed()         { return getOptionalFloat("cp_consume_speed",     1.0f); }
    public float getOverloadConsumeSpeed()   { return getOptionalFloat("overload_consume_speed",1.0f);}
    public float getExpIncrSpeed()           { return getOptionalFloat("exp_incr_speed",       1.0f); }

    protected float getOptionalFloat(String key, float fallback)   { return fallback; }
    protected boolean getOptionalBool(String key, boolean fallback){ return fallback; }

    public boolean canControl() {
        return isEnabled() && canControl;
    }

    @Override
    public Identifier getHintIcon() {
        return icon;
    }

    @Override
    public String getHintText() {
        return getDisplayName();
    }

    // ---- Icon/Name path init ----

    protected String getCategoryLocation() {
        return isGeneric ? "generic" : category.getName();
    }

    protected String initFullName() {
        return getCategoryLocation() + "." + name;
    }

    protected Identifier initIcon() {
        return Identifier.of(cn.academy.AcademyCraft.MOD_ID,
                "textures/abilities/" + getCategoryLocation() + "/skills/" + name + ".png");
    }

    // ---- Learning / development ----

    public float getSkillExp(AbilityData data) { return 0.0f; }

    public void setParent(Skill skill) {
        setParent(skill, 0.0f);
    }

    public void setParent(Skill skill, float requiredExp) {
        if (parent != null)
            throw new IllegalStateException("Cannot set parent twice");
        if (skill.isEnabled()) {
            parent = skill;
            addDevCondition(new DevConditionDep(parent, requiredExp));
        }
    }

    public Skill getParent()  { return parent; }
    public boolean isRoot()   { return parent == null; }

    public void addDevCondition(IDevCondition cond) {
        learningConditions.add(cond);
    }

    public void addSkillDep(Skill skill, float exp) {
        if (skill.isEnabled())
            addDevCondition(new DevConditionDep(skill, exp));
    }

    public List<IDevCondition> getDevConditions() {
        return ImmutableList.copyOf(learningConditions);
    }

    public int getLearningStims() {
        return (int) (3 + level * level * 0.5f);
    }

    public DeveloperType getMinimumDeveloperType() {
        if (level <= 2) return DeveloperType.PORTABLE;
        if (level <= 3) return DeveloperType.NORMAL;
        return DeveloperType.ADVANCED;
    }

    @Override
    public String toString() {
        return getFullName();
    }

    // ---- Client key activation helpers ----

    @Environment(EnvType.CLIENT)
    protected void activateSingleKey(ClientRuntime rt, int keyID, Function<PlayerEntity, Context<?>> contextSupplier) {
        rt.addKey(keyID, new SingleKeyDelegate(contextSupplier));
    }

    @Override
    @Environment(EnvType.CLIENT)
    public void activate(ClientRuntime rt, int keyID) {
        // Default: skills that don't override this won't appear in preset slots.
        // Skills override activateSingleKey (or implement activate() directly).
    }

    // ---- Inner: SingleKeyDelegate ----

    @Environment(EnvType.CLIENT)
    public class SingleKeyDelegate extends KeyDelegate {
        private final Function<PlayerEntity, Context<?>> contextSupplier;
        private Context<?> context;

        public SingleKeyDelegate(Function<PlayerEntity, Context<?>> contextSupplier) {
            this.contextSupplier = contextSupplier;
        }

        @Override
        public void onKeyDown() {
            context = contextSupplier.apply(getPlayer());
            ContextManager.instance.activate(context);
            context.sendToSelf(Context.MSG_KEYDOWN);
        }

        @Override
        public void onKeyTick() {
            checkContext();
            if (context != null)
                context.sendToSelf(Context.MSG_KEYTICK);
        }

        @Override
        public void onKeyUp() {
            checkContext();
            if (context != null)
                context.sendToSelf(Context.MSG_KEYUP);
            context = null;
        }

        @Override
        public void onKeyAbort() {
            checkContext();
            if (context != null)
                context.sendToSelf(Context.MSG_KEYABORT);
            context = null;
        }

        private void checkContext() {
            if (context != null && context.getStatus() == Context.Status.TERMINATED)
                context = null;
        }

        @Override
        public KeyDelegate.DelegateState getState() {
            if (context == null) return KeyDelegate.DelegateState.IDLE;
            return KeyDelegate.DelegateState.ACTIVE;
        }

        @Override
        public Identifier getIcon() {
            return getHintIcon();
        }

        public Skill getSkill() { return Skill.this; }
    }
}
