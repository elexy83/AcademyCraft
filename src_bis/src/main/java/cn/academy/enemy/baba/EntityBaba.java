package cn.academy.enemy.baba;

import cn.academy.assembly.PlanLoot;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.FleeEntityGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;

/**
 * Baba Yoshio (not part of the original mod), the hacker of Member who controls the Great Danes and the Mantis, hiding
 * in the command center of his truck: he can't fight, he only flees from the players (and begs). He carries the
 * blueprint of the Type: Great Dane.
 */
public class EntityBaba extends PathAwareEntity {

    private int begCooldown;

    public EntityBaba(EntityType<? extends EntityBaba> type, World world) {
        super(type, world);
        experiencePoints = 20;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 20)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(1, new SwimGoal(this));
        goalSelector.add(2, new FleeEntityGoal<>(this, PlayerEntity.class, 10f, 1.0, 1.3,
                e -> !(e instanceof PlayerEntity p && (p.isCreative() || p.isSpectator()))));
        goalSelector.add(5, new WanderAroundGoal(this, 0.5));
        goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 8f));
        goalSelector.add(7, new LookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (begCooldown > 0) {
            --begCooldown;
        }
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        boolean hurt = super.damage(source, amount);
        // he begs for mercy, like after Wannai and Awatsuki defeated his dogs
        if (hurt && begCooldown <= 0 && isAlive() && getWorld() instanceof ServerWorld w) {
            begCooldown = 100;
            Text line = Text.translatable("ac.baba.beg" + random.nextInt(3));
            for (ServerPlayerEntity p : w.getPlayers(p -> p.squaredDistanceTo(this) < 24 * 24)) {
                p.sendMessage(Text.translatable("ac.baba.says", line).formatted(Formatting.YELLOW), false);
            }
        }
        return hurt;
    }

    @Override
    protected void dropLoot(DamageSource source, boolean causedByPlayer) {
        super.dropLoot(source, causedByPlayer);
        dropStack(new ItemStack(BabaContent.BLUEPRINT));
        PlanLoot.drop(this, causedByPlayer ? attackingPlayer : null, 1, null);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_PLAYER_DEATH;
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

}
