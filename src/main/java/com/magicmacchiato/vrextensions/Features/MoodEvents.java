package com.magicmacchiato.vrextensions.Features;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.food.FoodData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;

/** World events that move a villager's mood. Registered on the NeoForge game bus. */
public class MoodEvents {

    /** 5 real minutes at 20 ticks per second, a quarter of a Minecraft day. */
    private static final int HUNGER_PERIOD = 6000;
    private static final int HUNGER_PER_TURN = 4;
    /** At 0 hunger: this much damage (half a heart) every {@link #STARVE_PERIOD} ticks (2 seconds). */
    private static final float STARVE_DAMAGE = 1.0f;
    private static final int STARVE_PERIOD = 40;

    // Starving hurts until the villager dies or eats. The hit also lowers security, like any other damage.
    @SubscribeEvent
    public void onStarve(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Villager villager) || villager.level().isClientSide) return;
        if (!(villager instanceof FoodHolder holder) || holder.getVrFood().getFoodLevel() > 0) return;
        if (villager.tickCount % STARVE_PERIOD != 0 || !villager.isAlive()) return;
        villager.hurt(villager.damageSources().starve(), STARVE_DAMAGE);
    }

    // TESTING ONLY - TODO: remove soon, together with VillagerEating.eatFromHandForTesting. At most one item a second.
    @SubscribeEvent
    public void onTestEating(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Villager villager) || villager.level().isClientSide) return;
        if (villager.isAlive() && villager.tickCount % 20 == 0) VillagerEating.eatFromHandForTesting(villager);
    }

    // Once per period: hunger drops, and mood drops with it (see Mood.applyHungerDecay). The turn is taken from the
    // world's game time, so it survives reloads; the UUID offset spreads villagers over the period.
    @SubscribeEvent
    public void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Villager villager) || villager.level().isClientSide) return;
        if (!(villager instanceof FoodHolder foodHolder) || !(villager instanceof MoodHolder moodHolder)) return;
        long offset = Math.floorMod(villager.getUUID().hashCode(), HUNGER_PERIOD);
        if ((villager.level().getGameTime() + offset) % HUNGER_PERIOD != 0) return;

        FoodData food = foodHolder.getVrFood();
        int before = food.getFoodLevel();
        food.setFoodLevel(Math.max(before - HUNGER_PER_TURN, 0));
        // FoodData keeps saturation at or below the food level.
        food.setSaturation(Math.min(food.getSaturationLevel(), food.getFoodLevel()));

        Mood mood = moodHolder.getVrMood();
        mood.applyHungerDecay(before - food.getFoodLevel());
        mood.logState(villager.getUUID());
        MoodSync.sendToDialoguePlayer(villager);
    }

    // Any health regeneration (Villagers Reborn passive heal, potions, ...) raises security.
    // LOWEST + receiveCanceled=false: see the final amount, skip cancelled heals.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHeal(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !(entity instanceof MoodHolder holder)) return;

        float before = entity.getHealth();
        float max = entity.getMaxHealth();
        float healed = Math.min(event.getAmount(), max - before);   // heal is capped by max health
        if (healed <= 0f) return;

        Mood mood = holder.getVrMood();
        mood.applyHeal(healed, max, before + healed);
        mood.logState(entity.getUUID());
        if (entity instanceof Villager villager) MoodSync.sendToDialoguePlayer(villager);
    }
}
