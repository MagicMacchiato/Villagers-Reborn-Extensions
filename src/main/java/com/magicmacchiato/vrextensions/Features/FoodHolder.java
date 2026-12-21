package com.magicmacchiato.vrextensions.Features;

import net.minecraft.world.food.FoodData;

/**
 * Implemented (via mixin) by villager entities: the same hunger data players have (food level 0-20, saturation,
 * exhaustion), saved with the villager. {@link FoodData#tick} only accepts a player, so it is drained by {@link MoodEvents#onTick}.
 * Separate from vanilla {@code Villager.foodLevel}, which is the food reserve for breeding.
 */
public interface FoodHolder {
    FoodData getVrFood();
}
