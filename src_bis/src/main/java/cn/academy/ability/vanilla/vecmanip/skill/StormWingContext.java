package cn.academy.ability.vanilla.vecmanip.skill;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ClientRuntime;
import cn.academy.ability.context.Context;
import cn.academy.ability.context.DelegateState;
import cn.academy.ability.context.KeyDelegate;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.util.EntitySelectors;
import cn.lambdalib2.util.RayTraceResult;
import cn.lambdalib2.util.Raytrace;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import cn.lambdalib2.util.WorldUtils;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.function.Supplier;

import static cn.lambdalib2.util.MathUtils.lerpf;
import static cn.lambdalib2.util.MathUtils.toRadians;
import static cn.lambdalib2.util.RandUtils.ranged;
import static cn.lambdalib2.util.VecUtils.entityHeadPos;
import static cn.lambdalib2.util.VecUtils.multiply;
import static cn.lambdalib2.util.VecUtils.subtract;

/**
 * object StormWingContext + class StormWingContext of StormWing.scala.
 * <p>
 * allowFlying is changed on the server only, as in 1.12 (it keeps the server from kicking the flying player).
 * Kept from the original: the break sound of the blocks broken around a novice is World#playSound for the client,
 * silent on the server; at full experience, the push of syncState also throws the player upward.
 */
public class StormWingContext extends Context<StormWing> {

    public static final String MSG_UPDSTATE = "upd_state";
    public static final String MSG_SYNC_STATE = "sync_state";

    public static final String KEY_GROUP = "vm_storm_wing";

    public static final int STATE_CHARGE = 0;
    public static final int STATE_ACTIVE = 1;

    public static final double ACCEL = 0.16;

    private Supplier<Vec3d> currentDir = null;
    private boolean applying = false;
    private int keyid = -1;

    private int state = STATE_CHARGE;
    private int stateTick = 0;

    private boolean prevAllowFlying;

    private final float consumption = lerpf(40, 25, ctx.getSkillExp());

    private final float overload = lerpf(10, 7, ctx.getSkillExp());

    private final float speed = (ctx.getSkillExp() < 0.45f ? 0.7f : 1.2f) * lerpf(2, 3, ctx.getSkillExp());

    private final float expincr = 0.00005f; // per tick

    public final float chargeTime = lerpf(70, 30, ctx.getSkillExp());

    public StormWingContext(PlayerEntity p) {
        super(p, StormWing.INSTANCE);
    }

    @Listener(channel=MSG_MADEALIVE, side={Side.SERVER})
    private void s_makeAlive() {
        prevAllowFlying = player.getAbilities().allowFlying;
        player.getAbilities().allowFlying = true;
    }

    @Listener(channel=MSG_KEYDOWN, side={Side.CLIENT})
    private void l_keyDown(Supplier<Vec3d> dir, int _keyid) {
        if (state == STATE_ACTIVE) {
            currentDir = dir;
            keyid = _keyid;
            l_syncState();
        }
    }

    @Listener(channel=MSG_KEYUP, side={Side.CLIENT})
    private void l_keyUp(int _keyid) {
        if (currentDir != null && keyid == _keyid) {
            currentDir = null;
            l_syncState();
        }
    }

    private void l_syncState() {
        applying = currentDir != null;
        sendToServer(MSG_UPDSTATE, applying);
    }

    private double move(double from, double to, double lim) {
        double delta = to - from;
        return from + Math.min(Math.abs(delta), lim) * Math.signum(delta);
    }

    @Listener(channel=MSG_UPDSTATE, side={Side.SERVER})
    private void s_update(boolean _applying) {
        applying = _applying;
        sendToExceptLocal(MSG_UPDSTATE, applying);
    }

    @Listener(channel=MSG_UPDSTATE, side={Side.CLIENT})
    private void c_update(boolean _applying) {
        applying = _applying;
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void l_tick() {
        if (isLocal()) {
            if (currentDir != null) {
                Vec3d moveDir = VecUtils.copy(currentDir.get());

                Vec3d expectedVel = VecUtils.multiply(moveDir, speed);
                if (player.getVehicle() != null)
                    player.stopRiding();
                Vec3d motion = player.getVelocity();
                player.setVelocity(
                    move(motion.x, expectedVel.x, ACCEL),
                    move(motion.y, expectedVel.y, ACCEL),
                    move(motion.z, expectedVel.z, ACCEL)
                );
            } else {
                RayTraceResult res = Raytrace.perform(world(), VecUtils.add(player.getPos(), new Vec3d(0, 0.5, 0)),
                    VecUtils.add(player.getPos(), new Vec3d(0, -0.3, 0)),
                    EntitySelectors.nothing());
                Vec3d motion = player.getVelocity();
                if (res == null || res.typeOfHit == RayTraceResult.Type.MISS) {
                    player.setVelocity(motion.x, motion.y + 0.078, motion.z);
                } else {
                    player.setVelocity(motion.x, 0.1, motion.z); // Keep player floating on the air if near ground
                }
            }

            player.fallDistance = 0;

            doConsume();

            if (state == STATE_CHARGE && stateTick > chargeTime) {
                state = STATE_ACTIVE;
                stateTick = 0;
                initKeys();
                sendToServer(MSG_SYNC_STATE);
            }
        }
    }

    @Listener(channel=MSG_TICK, side={Side.CLIENT})
    private void c_tick() {
        stateTick += 1;
    }

    @Listener(channel=MSG_TERMINATED, side={Side.SERVER})
    private void s_terminate() {
        player.getAbilities().allowFlying = prevAllowFlying;
        ctx.setCooldown((int) lerpf(30, 10, ctx.getSkillExp()));
    }

    @Listener(channel=MSG_TICK, side={Side.SERVER})
    private void s_tick() {
        player.fallDistance = 0;

        // Break blocks nearby player
        if (ctx.getSkillExp() < 0.15f) {
            int checkArea = 10;
            for (int i = 0; i < 40; ++i) {
                BlockPos pos = new BlockPos((int) (player.getX() + ranged(-checkArea, checkArea)),
                    (int) (player.getY() + ranged(-checkArea, checkArea)),
                    (int) (player.getZ() + ranged(-checkArea, checkArea)));
                BlockState is = world().getBlockState(pos);
                Block block = is.getBlock();
                float hardness = is.getHardness(world(), pos);
                if (!is.isAir() && 0 <= hardness && hardness <= 0.3f && ctx.canBreakBlock(world(), pos.getX(), pos.getY(), pos.getZ())) {
                    world().setBlockState(pos, net.minecraft.block.Blocks.AIR.getDefaultState());

                    SoundEvent snd = is.getSoundGroup().getBreakSound();
                    world().playSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, snd, SoundCategory.BLOCKS, .5f, 1f, false);
                }
            }
        }

        if (!doConsume()) {
            terminate();
        }
    }

    private boolean doConsume() {
        if (state == STATE_ACTIVE) {
            ctx.addSkillExp(expincr);
            return ctx.consume(overload, consumption);
        } else {
            return true;
        }
    }

    private void initKeys() {
        ClientRuntime rt = clientRuntime();

        GameOptions settings = MinecraftClient.getInstance().options;
        defkey(rt, 1, keyCode(settings.forwardKey), () -> worldSpace(0, 0, 1));
        defkey(rt, 2, keyCode(settings.backKey), () -> worldSpace(0, 0, -1));
        defkey(rt, 3, keyCode(settings.leftKey), () -> worldSpace(1, 0, 0));
        defkey(rt, 4, keyCode(settings.rightKey), () -> worldSpace(-1, 0, 0));
    }

    private void defkey(ClientRuntime rt, int idx, int key, Supplier<Vec3d> dirFactory) {
        rt.addKey(KEY_GROUP, key, new KeyDelegate() {
            @Override
            public void onKeyDown() {
                sendToSelf(MSG_KEYDOWN, dirFactory, key);
            }

            @Override
            public void onKeyUp() {
                sendToSelf(MSG_KEYUP, key);
            }

            @Override
            public void onKeyAbort() {
                onKeyUp();
            }

            @Override
            public Identifier getIcon() {
                return StormWing.INSTANCE.getHintIcon();
            }

            @Override
            public DelegateState getState() {
                return applying && keyid == key ? DelegateState.ACTIVE : DelegateState.IDLE;
            }

            @Override
            public int createID() {
                return idx;
            }

            @Override
            public Skill getSkill() {
                return StormWing.INSTANCE;
            }
        });
    }

    /** KeyBinding#getKeyCode of 1.12: the bound key, as a key ID of the key system */
    private static int keyCode(KeyBinding kb) {
        return cn.lambdalib2.util.ControlOverrider.toKeyID(
            ((cn.lambdalib2.mixin.client.KeyBindingAccessor) kb).ll2$getBoundKey());
    }

    private Vec3d worldSpace(double x, double y, double z) {
        Vec3d moveDir = new Vec3d(x, y, z);
        float yaw = toRadians(player.getHeadYaw()), pitch = toRadians(player.getPitch());
        return moveDir.rotateX(-pitch).rotateY(-yaw);
    }

    @Listener(channel=MSG_SYNC_STATE, side={Side.CLIENT, Side.SERVER})
    private void syncState() {
        this.state = STATE_ACTIVE;

        if (ctx.getSkillExp() == 1.0f) {
            for (Entity ent : WorldUtils.getEntities(player, 6, EntitySelectors.everything())) {
                // Port fix: another player's Vector Reflection isn't blown away (the user himself still is, kept)
                if (ent != player && VecReflection.reflects(ent)) {
                    continue;
                }
                double modifier = ranged(0.9, 1.2);

                Vec3d delta = subtract(entityHeadPos(ent), player.getPos()).multiply(modifier);

                Vec3d move = multiply(delta.normalize(), ranged(0.5f, 1.0f));
                ent.setVelocity(move.x, move.y, move.z);
            }
        }

        if (!isRemote()) {
            sendToExceptLocal(MSG_SYNC_STATE);
        }
    }

    public int getState() {
        return state;
    }

    public int getStateTick() {
        return stateTick;
    }

    public boolean isApplying() {
        return applying;
    }

}
