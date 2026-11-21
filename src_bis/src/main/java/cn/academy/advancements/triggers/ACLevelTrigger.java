package cn.academy.advancements.triggers;

import com.mojang.serialization.Codec;
import net.minecraft.advancement.criterion.AbstractCriterion;
import net.minecraft.predicate.entity.LootContextPredicate;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.Optional;

/**
 * A criterion granted when {@link #trigger(ServerPlayerEntity, int)} is called with a level at least equal to the
 * level of the trigger (the level of the json conditions is ignored, like in the original).
 * <p>
 * 1.21: the listener bookkeeping of the original is done by {@link AbstractCriterion}.
 */
public class ACLevelTrigger extends AbstractCriterion<ACLevelTrigger.Instance>
{
    private final int level;
    public final Identifier ID;

    public ACLevelTrigger(String domain, String name, int level){
        this(Identifier.of(domain, name), level);
    }
    public ACLevelTrigger(String name, int level){
        this(Identifier.of("academy", name), level);
    }
    public ACLevelTrigger(Identifier rl, int level){
        ID = rl;
        this.level = level;
    }

    public Identifier getId() {
        return ID;
    }

    /** deserializeInstance of the original: an instance with the level of the trigger. */
    @Override
    public Codec<ACLevelTrigger.Instance> getConditionsCodec() {
        return Codec.unit(() -> new Instance(level));
    }

    public void trigger(ServerPlayerEntity player, int level) {
        this.trigger(player, instance -> instance.test(level));
    }

    public void trigger(ServerPlayerEntity player)
    {
    }

    public static class Instance implements AbstractCriterion.Conditions
    {
        private final int level;
        public Instance(int level)
        {
            this.level = level;
        }

        public boolean test(int level)
        {
            return level>=this.level;
        }

        @Override
        public Optional<LootContextPredicate> player() {
            return Optional.empty();
        }
    }
}
