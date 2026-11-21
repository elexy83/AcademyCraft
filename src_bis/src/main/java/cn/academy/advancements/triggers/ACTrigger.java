package cn.academy.advancements.triggers;

import com.mojang.serialization.Codec;
import net.minecraft.advancement.criterion.AbstractCriterion;
import net.minecraft.predicate.entity.LootContextPredicate;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.Optional;

/**
 * A criterion without condition, granted to the player when {@link #trigger(ServerPlayerEntity)} is called.
 * <p>
 * 1.21: the listener bookkeeping of the original (a Listeners set per PlayerAdvancements, tested then granted) is
 * done by {@link AbstractCriterion}.
 */
public class ACTrigger extends AbstractCriterion<ACTrigger.Instance>
{
    public final Identifier ID;

    public ACTrigger(String domain, String name){
        this(Identifier.of(domain, name));
    }
    public ACTrigger(String name){
        this(Identifier.of("academy", name));
    }
    public ACTrigger(Identifier rl){
        ID = rl;
    }

    public Identifier getId() {
        return ID;
    }

    /** deserializeInstance of the original: the conditions of the json are ignored. */
    @Override
    public Codec<ACTrigger.Instance> getConditionsCodec() {
        return Instance.CODEC;
    }

    public void trigger(ServerPlayerEntity player) {
        this.trigger(player, Instance::test);
    }

    public static class Instance implements AbstractCriterion.Conditions
    {
        static final Codec<Instance> CODEC = Codec.unit(Instance::new);

        public Instance()
        {
        }

        public boolean test()
        {
            return true;
        }

        @Override
        public Optional<LootContextPredicate> player() {
            return Optional.empty();
        }
    }
}
