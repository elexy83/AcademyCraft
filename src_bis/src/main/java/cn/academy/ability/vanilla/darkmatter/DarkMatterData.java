package cn.academy.ability.vanilla.darkmatter;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.vanilla.VanillaCategories;
import cn.academy.ability.vanilla.darkmatter.skill.DarkWings;
import cn.academy.ability.vanilla.darkmatter.skill.MatterBody;
import cn.academy.ability.vanilla.darkmatter.skill.SkywardWings;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.lambdalib2.datapart.DataPart;
import cn.lambdalib2.datapart.EntityData;
import cn.lambdalib2.datapart.RegDataPart;
import cn.lambdalib2.s11n.SerializeIncluded;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.MathUtils;
import cn.lambdalib2.util.Side;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerAbilities;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The wings of a Dark Matter player (not part of the original mod). The server owns the state; it is synced to every
 * client around (rendering, double jump) and saved with the player, with the white beetle he created.
 */
@RegDataPart(value = PlayerEntity.class)
public class DarkMatterData extends DataPart<PlayerEntity> {

    public static DarkMatterData get(PlayerEntity player) {
        return EntityData.get(player).getPart(DarkMatterData.class);
    }

    /** Whether the wings are out. */
    @SerializeIncluded
    public boolean wings;
    /** Whether the wings let the player fly (Skyward Wings) instead of double jumping. */
    @SerializeIncluded
    public boolean canFly;
    /** The vertical speed of the double jump. */
    @SerializeIncluded
    public float jump = 0.55f;
    /** Pairs of wings: 1 (2 wings), 2 from 33 % of Dark Wings, 3 (6 wings) from 67 %. */
    @SerializeIncluded
    public int pairs = 1;
    /** What the wings are doing (rendered for every player around). */
    @SerializeIncluded
    public boolean sphere, prism;

    // Server only
    @Nullable
    private UUID beetle;
    private boolean grantedFlight;
    private boolean dirty;
    private int ticker;

    public DarkMatterData() {
        setTick(true);
        setNBTStorage();
        setClientNeedSync();
        setServerSyncRange(64);
    }

    // ---- Server

    public void setWings(boolean value) {
        wings = value;
        if (!value) {
            sphere = prism = false;
        }
        dirty = true;
    }

    /** The wings for the experience of Dark Wings: the double jump and the number of pairs. */
    public void updateShape(float exp) {
        float j = MathUtils.lerpf(0.55f, 0.75f, exp);
        int p = Math.min(3, 1 + (int) (exp * 3 + 1e-4f));
        if (j != jump || p != pairs) {
            jump = j;
            pairs = p;
            dirty = true;
        }
    }

    public void setSphere(boolean value) {
        sphere = value;
        dirty = true;
    }

    public void setPrism(boolean value) {
        prism = value;
        dirty = true;
    }

    @Nullable
    public UUID beetle() {
        return beetle;
    }

    public void setBeetle(@Nullable UUID id) {
        beetle = id;
    }

    // ---- Client: the double jump (the movement is the client's, the server forgets the fall)

    public void doubleJump() {
        sendMessage("dm_djump");
    }

    @Listener(channel = "dm_djump", side = Side.SERVER)
    private void s_doubleJump() {
        PlayerEntity player = getEntity();
        if (wings && !canFly) {
            player.fallDistance = 0;
            DarkMatterHelper.play(player, DMSounds.FLAP, 0.6f, 1.4f);
            DMEffects.wingAction(player, DMEffects.ACTION_FLAP);
            AbilityContext.of(player, DarkWings.INSTANCE).addSkillExp(0.001f);
        }
    }

    @Override
    public void tick() {
        if (isClient()) {
            return;
        }
        PlayerEntity player = getEntity();
        AbilityData aData = AbilityData.get(player);
        if (wings && aData.getCategoryNullable() != VanillaCategories.darkMatter) {
            setWings(false); // the ability changed
        }
        boolean fly = wings && aData.isSkillLearned(SkywardWings.INSTANCE);
        if (fly != canFly) {
            canFly = fly;
            dirty = true;
        }
        updateFlight(player, fly);
        if (wings) {
            serverTick(player, aData);
        }
        ++ticker;
        if (dirty || ticker % 100 == 0) {
            dirty = false;
            sync();
        }
    }

    private void serverTick(PlayerEntity player, AbilityData aData) {
        CPData cpData = CPData.get(player);
        if (!cpData.isActivated()) {
            return; // the upkeep waits while the ability mode is off
        }
        float exp = aData.getSkillExp(DarkWings.INSTANCE);
        boolean flying = player.getAbilities().flying && canFly;
        float perSecond = MathUtils.lerpf(4, 2, exp) + (flying ? MathUtils.lerpf(6, 3, exp) : 0);
        if (!cpData.consumeUpkeep(perSecond / 20)) {
            DarkMatterHelper.fail(player, "wings_no_cp");
            setWings(false);
            return;
        }
        if (ticker % 20 == 0) {
            updateShape(exp);
            AbilityContext.of(player, DarkWings.INSTANCE).addSkillExp(0.0001f);
            if (aData.isSkillLearned(MatterBody.INSTANCE)) {
                int amp = Math.min(2, (int) (aData.getSkillExp(MatterBody.INSTANCE) * 3));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 50, amp, true, false, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 50, amp, true, false, true));
                AbilityContext.of(player, MatterBody.INSTANCE).addSkillExp(0.00015f);
            }
            if (flying) {
                AbilityContext.of(player, SkywardWings.INSTANCE).addSkillExp(0.0002f);
            }
        }
    }

    /** Skyward Wings: the flight is given while the wings are out, and taken back after (not in creative). */
    private void updateFlight(PlayerEntity player, boolean fly) {
        PlayerAbilities abilities = player.getAbilities();
        boolean special = player.isCreative() || player.isSpectator();
        if (fly && !abilities.allowFlying && !special) {
            abilities.allowFlying = true;
            grantedFlight = true;
            player.sendAbilitiesUpdate();
        } else if (!fly && grantedFlight) {
            grantedFlight = false;
            if (!special) {
                abilities.allowFlying = false;
                abilities.flying = false;
                player.sendAbilitiesUpdate();
            }
        }
    }

    @Override
    public void onPlayerDead() {
        if (!isClient()) {
            setWings(false);
        }
    }

    @Override
    public void toNBT(NbtCompound tag) {
        tag.putBoolean("Wings", wings);
        tag.putBoolean("GrantedFlight", grantedFlight);
        if (beetle != null) {
            tag.putUuid("Beetle", beetle);
        }
    }

    @Override
    public void fromNBT(NbtCompound tag) {
        wings = tag.getBoolean("Wings");
        grantedFlight = tag.getBoolean("GrantedFlight");
        beetle = tag.containsUuid("Beetle") ? tag.getUuid("Beetle") : null;
        sphere = prism = false;
    }

}
