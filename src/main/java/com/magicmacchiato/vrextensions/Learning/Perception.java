package com.magicmacchiato.vrextensions.Learning;

import net.minecraft.world.entity.npc.Villager;

/**
 * One thing a villager senses, as an intensity in -1..1 (something that cannot go below "none" may use just 0..1).
 * Register it in {@link Perceptions} and it becomes a condition of action choice. One instance shared by all villagers,
 * so it holds no per-villager state.
 * <p>
 * One that the villager wants to keep up is an {@link Attribute}.
 */
public interface Perception {
    /** Server-side. Results outside -1..1 are cut off. */
    float sense(Villager villager);
}
