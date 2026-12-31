package com.magicmacchiato.vrextensions.Features;

import com.magicmacchiato.vrextensions.Features.Mood.Mood;
import com.magicmacchiato.vrextensions.Features.Mood.MoodSync;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;

/** How a meal changes a villager. Villagers eat through {@code EatAction}. */
public final class VillagerEating {
    private VillagerEating() {}

    /**
     * Server-side. Feeds the villager and moves its mood by the meal's values ({@link Mood#applyFood}). Does nothing for
     * a villager without hunger or mood data.
     */
    public static void eat(Villager villager, FoodProperties meal) {
        if (villager.level().isClientSide) return;
        FoodData food = VillagerAttachments.food(villager);
        Mood mood = VillagerAttachments.mood(villager);
        if (food == null || mood == null) return;

        food.eat(meal);
        mood.applyFood(meal);
        mood.logState(villager.getUUID());
        MoodSync.sendToDialoguePlayer(villager);
    }
}
