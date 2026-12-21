package com.magicmacchiato.vrextensions.Features;

import com.javic.slimpatch.entity.VillagerEquipmentHolder;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/** How a meal changes a villager. There is no real food source or eating behavior yet, only the testing one. */
public final class VillagerEating {
    private VillagerEating() {}

    /**
     * Server-side. Feeds the villager and moves its mood by the meal's values ({@link Mood#applyFood}). Does nothing for
     * a villager without hunger or mood data.
     */
    public static void eat(Villager villager, FoodProperties meal) {
        if (villager.level().isClientSide) return;
        if (!(villager instanceof FoodHolder foodHolder) || !(villager instanceof MoodHolder moodHolder)) return;

        foodHolder.getVrFood().eat(meal);

        Mood mood = moodHolder.getVrMood();
        mood.applyFood(meal);
        mood.logState(villager.getUUID());
        MoodSync.sendToDialoguePlayer(villager);
    }

    /**
     * TESTING ONLY - TODO: remove soon, once villagers have a real way to get food.
     * <p>
     * Once hunger is down to half, the villager eats one item of the food in its main hand (put it there through the
     * villager's equipment menu). Meal side effects and leftovers such as bowls are ignored.
     */
    public static void eatFromHandForTesting(Villager villager) {
        if (!(villager instanceof FoodHolder holder) || holder.getVrFood().getFoodLevel() > 10) return;
        if (!(villager instanceof VillagerEquipmentHolder equipment)) return;

        ItemStack held = villager.getMainHandItem();
        FoodProperties meal = held.getFoodProperties(villager);
        if (meal == null) return;

        ItemStack rest = held.copy();
        rest.shrink(1);
        eat(villager, meal);
        // The base mod restores the hand from its own saved copy every tick, so that copy has to change.
        equipment.setPersistentMainHandItem(rest);
        equipment.syncPersistentMainHand();
    }
}
