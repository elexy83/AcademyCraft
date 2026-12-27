package cn.academy.ability.vanilla.hydrohand.entity;

import cn.academy.ability.vanilla.hydrohand.HydroData;
import cn.academy.ability.vanilla.hydrohand.client.Currents;
import cn.academy.entity.ACEntities;
import cn.lambdalib2.render.mc.IRenderPass;
import cn.lambdalib2.util.GameTimer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/**
 * The water currents of a player (client only effect, never saved): follows him while his HydroData is active and
 * holds what his currents are doing (Currents, drawn by SerpentsRender). Spawned by HydroClient. When the currents end
 * it stays a moment, for them to dive back into the bucket or to fall apart.
 */
public class EntitySerpents extends Entity implements IRenderPass {

    /** How the currents end: back into the bucket, or falling apart (their water lost). */
    public static final int END_DISMISS = Currents.END_DISMISS, END_COLLAPSE = Currents.END_COLLAPSE;

    public PlayerEntity player;
    public Currents currents;

    /** The last end announced by the server (HydroEffects), and when: played if the currents end soon after. */
    public int markKind;
    public double markTime = -100;

    public EntitySerpents(EntityType<? extends EntitySerpents> type, World world) {
        super(type, world);
        noClip = true;
        ignoreCameraFrustum = true;
    }

    /** @param summoned whether the currents were just summoned (they come out of the bucket) */
    public EntitySerpents(World world, PlayerEntity player, boolean summoned) {
        this(ACEntities.SERPENTS, world);
        this.player = player;
        follow();
        currents = new Currents(player);
        currents.start(HydroData.get(player), summoned);
    }

    private void follow() {
        setPosition(player.getX(), player.getY(), player.getZ());
    }

    /** The server announced how the currents end (HydroEffects): played if they end soon after. */
    public void markEnd(int kind) {
        markKind = kind;
        markTime = GameTimer.getTime();
    }

    @Override
    public void tick() {
        super.tick();
        if (player == null || player.isRemoved() || currents == null) {
            discard();
            return;
        }
        HydroData data = HydroData.get(player);
        double now = GameTimer.getTime();
        if (currents.endStart >= 0) {
            if (data.active) {                       // summoned again while ending
                currents.start(data, true);
            } else if (currents.ended(now) || now - currents.endStart > 8) {
                discard();
                return;
            }
        } else if (!data.active) {
            currents.end(now - markTime < 1.5 ? markKind : END_COLLAPSE);
        } else {
            currents.tick(data);
        }
        follow();
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {}

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        discard();
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {}

    @Override
    public boolean shouldSave() {
        return false;
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 96 * 96;
    }

    /** Rendered after the translucent terrain (see IRenderPass). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 1;
    }

}
