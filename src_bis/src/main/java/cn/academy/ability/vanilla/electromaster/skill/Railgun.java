package cn.academy.ability.vanilla.electromaster.skill;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.DelegateState;
import cn.academy.ability.context.KeyDelegate;
import cn.academy.client.render.misc.RailgunHandEffect;
import cn.academy.client.sound.ACSounds;
import cn.academy.cyborg.CyborgData;
import cn.academy.cyborg.CyborgPart;
import cn.academy.cyborg.CyborgSlot;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import cn.academy.datapart.PresetData;
import cn.academy.entity.EntityCoinThrowing;
import cn.academy.entity.EntityRailgunFX;
import cn.academy.event.CoinThrowEvent;
import cn.academy.util.RangedRayDamage;
import cn.lambdalib2.event.MinecraftForge;
import cn.lambdalib2.event.SubscribeEvent;
import cn.lambdalib2.renderhook.DummyRenderData;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoints;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.SideUtils;
import cn.lambdalib2.util.VecUtils;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.Set;

import static cn.lambdalib2.util.MathUtils.lerpf;

public class Railgun extends Skill {

    private static final String MSG_CHARGE_EFFECT = "charge_eff";
    private static final String MSG_PERFORM       = "perform";
    private static final String MSG_REFLECT       = "reflect";
    private static final String MSG_COIN_PERFORM  = "coin_perform";
    private static final String MSG_ITEM_PERFORM  = "item_perform";

    private static final int REFLECT_DISTANCE = 15;

    public static final Railgun INSTANCE = new Railgun();

    // Set by a reflection and never reset (like in the original)
    private boolean hitEntity = false;

    private final Set<Item> acceptedItems = new HashSet<>();

    private Railgun() {
        super("railgun", 4);
        MinecraftForge.EVENT_BUS.register(this);
        acceptedItems.add(Items.IRON_INGOT);
        acceptedItems.add(Blocks.IRON_BLOCK.asItem());
    }

    public boolean isAccepted(ItemStack stack) {
        return stack != null && acceptedItems.contains(stack.getItem());
    }

    @Override
    public void activate(ClientRuntime rt, int keyID) {
        rt.addKey(keyID, new Delegate());
    }

    @SubscribeEvent
    public void onThrowCoin(CoinThrowEvent evt) {
        CPData cpData = CPData.get(evt.getEntityPlayer());
        PresetData pData = PresetData.get(evt.getEntityPlayer());

        boolean spawn = cpData.canUseAbility() && pData.getCurrentPreset().hasControllable(this);

        if(spawn) {
            if(SideUtils.isClient()) {
                informDelegate(evt.coin);
            } else {
                NetworkMessage.sendToAllAround(
                    TargetPoints.convert(evt.getEntityPlayer(), 30),
                    this,
                    MSG_CHARGE_EFFECT,
                    evt.getEntityPlayer()
                );
            }
        }
    }

    private void informDelegate(EntityCoinThrowing coin) {
        ClientRuntime rt = ClientRuntime.instance();
        java.util.Collection<KeyDelegate> delegates = rt.getDelegates(ClientRuntime.DEFAULT_GROUP);
        if(!delegates.isEmpty()) {
            for (KeyDelegate dele : delegates) {
                if (dele instanceof Delegate) {
                    ((Delegate) dele).informThrowCoin(coin);
                    return;
                }
            }
        }
    }

    @Listener(channel=MSG_CHARGE_EFFECT, side={Side.CLIENT})
    private void hSpawnClientEffect(PlayerEntity target) {
        spawnClientEffect(target);
    }

    @Listener(channel=MSG_REFLECT, side={Side.CLIENT})
    private void hReflectClient(PlayerEntity player, Entity reflector) {
        EntityRailgunFX eff = new EntityRailgunFX(player, REFLECT_DISTANCE);

        double dist = player.distanceTo(reflector);
        Vec3d mo = VecUtils.lookingPos(player, dist);

        eff.setPosition(mo.x, mo.y, mo.z);
        eff.setYaw(reflector.getHeadYaw());
        eff.setPitch(reflector.getPitch());

        player.getWorld().spawnEntity(eff);
    }

    private void reflectServer(PlayerEntity player, Entity reflector) {
        AbilityContext ctx = AbilityContext.of(player, this);

        RayTraceResult result = Raytrace.traceLiving(reflector, REFLECT_DISTANCE);
        if(result != null && result.typeOfHit == RayTraceResult.Type.ENTITY) {
            ctx.attack(result.entityHit, 14);
            hitEntity = true;
        }

        NetworkMessage.sendToAllAround(TargetPoints.convert(player, 20),
            INSTANCE, MSG_REFLECT, player, reflector);
    }

    private void spawnClientEffect(PlayerEntity target) {
        DummyRenderData.get(target).addRenderHook(new RailgunHandEffect());
    }

    @Listener(channel=MSG_PERFORM, side={Side.CLIENT})
    private void performClient(PlayerEntity player, double length) {
        ACSounds.playClient(
            player.getWorld(),
            player.getX(), player.getY(), player.getZ(),
            "em.railgun",
            SoundCategory.AMBIENT,
            0.5f,
            1.0f
        );
        player.getWorld().spawnEntity(new EntityRailgunFX(player, length));
    }

    private void performServer(PlayerEntity player) {
        AbilityContext ctx = AbilityContext.of(player, this);

        float exp = ctx.getSkillExp();

        float cp = lerpf(200, 450, exp);
        float overload = lerpf(180, 120, exp);
        if(ctx.consume(overload, cp)) {
            float dmg = lerpf(60, 110, exp);
            float energy = lerpf(900, 2000, exp);

            double[] length = { 45d };
            RangedRayDamage damage = new RangedRayDamage.Reflectible(ctx, 2, energy, reflector -> {
                reflectServer(player, reflector);
                length[0] = Math.min(length[0], reflector.distanceTo(player));
                NetworkMessage.sendToServer(INSTANCE, MSG_REFLECT, player, reflector);
            });
            damage.startDamage = dmg;
            damage.perform();

            if(hitEntity) ctx.addSkillExp(0.01f); else ctx.addSkillExp(0.005f);

            ctx.setCooldown((int) lerpf(300, 160, exp));
            NetworkMessage.sendToAllAround(
                TargetPoints.convert(player, 20),
                INSTANCE, MSG_PERFORM,
                player, length[0]);
        }
    }

    /**
     * Port addition (cyborg parts, CYBORG.md): whether the skill can fire from a railgun arm, which needs no coin tossed:
     * learned, the ability on, rested, enough CP.
     */
    public boolean canFireFromArm(PlayerEntity player) {
        CPData cpData = CPData.get(player);
        AbilityData aData = AbilityData.get(player);
        return aData.isSkillLearned(this) && cpData.canUseAbility() && !CooldownData.of(player).isInCooldown(this) &&
                cpData.canPerform(lerpf(200, 450, aData.getSkillExp(this)) * getCPConsumeSpeed());
    }

    /** Port addition: fires from a railgun arm (server), returns how long it rests. */
    public int fireFromArm(PlayerEntity player) {
        int rest = (int) lerpf(300, 160, AbilityData.get(player).getSkillExp(this));
        performServer(player);
        return rest;
    }

    @Listener(channel=MSG_COIN_PERFORM, side={Side.SERVER})
    private void consumeCoinAtServer(PlayerEntity player, EntityCoinThrowing coin) {
        coin.discard();
        performServer(player);
    }

    @Listener(channel=MSG_ITEM_PERFORM, side={Side.SERVER})
    private void consumeItemAtServer(PlayerEntity player) {
        ItemStack equipped = player.getMainHandStack();
        if(isAccepted(equipped)) {
            if(!player.getAbilities().creativeMode) {
                equipped.setCount(equipped.getCount() - 1);
                if (equipped.getCount() == 0) {
                    // Like 1.12's setHeldItem(MAIN_HAND, null), this throws: the listener ends here and the last
                    // item is used up without shooting
                    player.setStackInHand(Hand.MAIN_HAND, null);
                }
            }

            performServer(player);
        }
    }

    private static class Delegate extends KeyDelegate {

        EntityCoinThrowing coin = null;

        int chargeTicks = -1;

        void informThrowCoin(EntityCoinThrowing _coin) {
            if(this.coin == null || this.coin.isRemoved()) {
                this.coin = _coin;
                onKeyAbort();
            }
        }

        @Override
        public void onKeyDown() {
            if(coin == null) {
                if(INSTANCE.isAccepted(getPlayer().getMainHandStack())) {
                    INSTANCE.spawnClientEffect(getPlayer());
                    chargeTicks = 20;
                } else if (CyborgData.works(getPlayer(), CyborgPart.RAILGUN_ARM)) {
                    CyborgData.get(getPlayer()).use(CyborgSlot.RIGHT_ARM); // port addition: no coin to toss
                }
            } else {
                if(coin.getProgress() > 0.7) {
                    NetworkMessage.sendToServer(INSTANCE,
                        MSG_COIN_PERFORM, getPlayer(), coin);
                }

                coin = null; // Prevent second QTE judgement
            }
        }

        @Override
        public void onKeyTick() {
            if(chargeTicks != -1) {
                chargeTicks -= 1;
                if(chargeTicks == 0) {
                    NetworkMessage.sendToServer(INSTANCE,
                        MSG_ITEM_PERFORM, getPlayer());
                }
            }
        }

        @Override
        public void onKeyUp() {
            chargeTicks = -1;
        }

        @Override
        public void onKeyAbort() {
            chargeTicks = -1;
        }

        @Override
        public DelegateState getState() {
            if(coin != null && !coin.isRemoved()) {
                return coin.getProgress() < 0.6 ? DelegateState.CHARGE : DelegateState.ACTIVE;
            } else {
                return chargeTicks == -1 ? DelegateState.IDLE : DelegateState.CHARGE;
            }
        }

        @Override
        public Identifier getIcon() {
            return INSTANCE.getHintIcon();
        }

        @Override
        public int createID() { return 0; }

        @Override
        public Skill getSkill() { return INSTANCE; }
    }
}
