/**
 * Copyright (c) Lambda Innovation, 2013-2016
 * This file is part of LambdaLib modding library.
 * https://github.com/LambdaInnovation/LambdaLib
 * Licensed under MIT, see project root for more information.
 */
package cn.lambdalib2.util;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Port of LambdaLib2 EntitySelectors.
 */
public class EntitySelectors {

    public static Predicate<Entity> of(Class<? extends Entity> type) {
        // NOTE: kept identical to the original (which tests type.isInstance(type))
        return entity -> type.isInstance(type);
    }

    public static Predicate<Entity> everything() {
        return e -> true;
    }

    public static Predicate<Entity> nothing() {
        return e -> false;
    }

    public static Predicate<Entity> survivalPlayer() {
        return entity -> entity instanceof PlayerEntity && !((PlayerEntity) entity).getAbilities().creativeMode;
    }

    public static Predicate<Entity> exclude(Entity... exclusions) {
        Set<Entity> set = new HashSet<>();
        Collections.addAll(set, exclusions);
        return entity -> !set.contains(entity);
    }

    public static Predicate<Entity> within(Entity entity, double range) {
        double sq = range * range;
        return e -> e.squaredDistanceTo(entity) <= sq;
    }

    public static Predicate<Entity> within(double x, double y, double z, double range) {
        double sq = range * range;
        return e -> e.squaredDistanceTo(x, y, z) <= sq;
    }

    public static Predicate<Entity> player() {
        return entity -> entity instanceof PlayerEntity;
    }

    /**
     * @return The selector that returns living things. WARNING: Doesn't select only LivingEntity. Some special
     *  living types such as boss parts are taken into consideration.
     */
    public static Predicate<Entity> living() {
        return entity -> entity instanceof LivingEntity || entity instanceof EnderDragonEntity;
    }

}
