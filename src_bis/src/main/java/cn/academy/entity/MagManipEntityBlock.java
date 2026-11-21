package cn.academy.entity;

import cn.academy.ability.AbilityContext;
import cn.academy.ability.vanilla.electromaster.skill.MagManip;
import cn.lambdalib2.s11n.network.NetworkMessage;
import cn.lambdalib2.s11n.network.NetworkMessage.Listener;
import cn.lambdalib2.s11n.network.TargetPoint;
import cn.lambdalib2.util.RandUtils;
import cn.lambdalib2.util.Side;
import cn.lambdalib2.util.VecUtils;
import cn.lambdalib2.util.entityx.MotionHandler;
import cn.lambdalib2.util.entityx.event.CollideEvent;
import cn.lambdalib2.util.entityx.handlers.Rigidbody;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class MagManipEntityBlock extends EntityBlock
{
    public static final int ActNothing=0, ActMoveTo=1;
    public float damage;
    // Shadows EntityBlock#placeWhenCollide (the collide handler of EntityBlock still reads EntityBlock's field)
    public boolean placeWhenCollide = false;
    PlayerEntity player2 = null;
    float yawSpeed = RandUtils.rangef(1, 3);
    float pitchSpeed = RandUtils.rangef(1, 3);
    private int tick =0;
    private final int MAXTICK = 5;

    public int actionType;
    float tx, ty, tz;

    public MagManipEntityBlock(PlayerEntity _player, float damage)
    {
        super(ACEntities.MAG_MANIP_ENTITY_BLOCK, _player);
        this.damage = damage;
        this.player2 = _player;
    }

    public MagManipEntityBlock(World world)
    {
        this(ACEntities.MAG_MANIP_ENTITY_BLOCK, world);
    }

    public MagManipEntityBlock(EntityType<? extends MagManipEntityBlock> type, World world)
    {
        super(type, world);
    }

    public void setMoveTo(double x, double y, double z)
    {
        actionType = ActMoveTo;
        tx = (float) x;
        ty = (float) y;
        tz = (float) z;
    }

    public void stopMoveTo()
    {
        actionType = ActNothing;
    }

    @Override
    public void onFirstUpdate()
    {
        super.onFirstUpdate();
        Rigidbody rb = getMotionHandler(Rigidbody.class);
        rb.entitySel = entity -> entity != player2;

        regEventHandler(new CollideEvent.CollideHandler()
        {
            @Override
            public void onEvent(CollideEvent event)
            {
                if(!getWorld().isClient && event.result!=null && event.result.entityHit!=null)
                {
                    AbilityContext.of(player2, MagManip.INSTANCE).attack(event.result.entityHit, damage);
                }
            }
        });

        if( getWorld().isClient)
        {
            startClient();
        }
        else
        {
            NetworkMessage.sendToAllAround(new TargetPoint(getWorld().getRegistryKey().getValue(), getX(), getY(), getZ(), 40),
                    this, "MSG_ENT_SYNC", player2.getId(), actionType, tx, ty, tz);
        }
    }

    @Listener(channel = "MSG_ENT_SYNC", side= Side.CLIENT)
    public void onClientSyncEntity(int id, int actType, float _tx, float _ty, float _tz)
    {
        player2 = (PlayerEntity) getWorld().getEntityById(id);
        actionType = actType;
        tx = _tx;
        ty = _ty;
        tz = _tz;
    }

    @Override
    public void tick()
    {
        if(!getWorld().isClient)
        {
            tick++;
            if(tick>MAXTICK)
            {
                tick=0;
                NetworkMessage.sendToAllAround(new TargetPoint(getWorld().getRegistryKey().getValue(), getX(), getY(), getZ(), 40),
                        this, "MSG_ENT_SYNC", player2.getId(), actionType, tx, ty, tz);
            }
        }
        super.tick();

        yaw+=yawSpeed;
        pitch += pitchSpeed;
        switch(actionType)
        {
            case ActMoveTo:
                double dist = this.squaredDistanceTo(tx, ty, tz);
                Vec3d delta = new Vec3d(tx - getX(), ty - getY(), tz - getZ()).normalize();
                Vec3d mo = delta.multiply(0.2).multiply(dist<4?dist/4:1.0);
                VecUtils.setMotion(this, mo);
                break;
            case ActNothing:
                setVelocity(getVelocity().add(0, -0.04, 0));
        }
        // posX += motionX ... (a second move, after the Rigidbody's one)
        Vec3d motion = getVelocity();
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);
    }

    private double move(double fr, double to, double max)
    {
        double delta = to-fr;
        return fr + Math.min(Math.abs(delta), max) * Math.signum(delta);
    }

    private void startClient()
    {
        EntitySurroundArc surrounder = new EntitySurroundArc(this);
        surrounder.life = 233333;
        surrounder.addMotionHandler(new MotionHandler<EntitySurroundArc>()
        {
            @Override
            public String getID() { return "killer"; }

            @Override
            public void onStart() { }

            @Override
            public void onUpdate()
            {
                if (MagManipEntityBlock.this.isRemoved()) getTarget().discard();
            }
        });
        surrounder.setArcType(EntitySurroundArc.ArcType.THIN);
        getWorld().spawnEntity(surrounder);
    }
}
