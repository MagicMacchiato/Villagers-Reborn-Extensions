package com.magicmacchiato.vrextensions.Learning;

import net.minecraft.world.entity.npc.Villager;

import java.util.function.Function;

/**
 * One thing a villager senses, as an intensity in -1..1 (something that cannot go below "none" may use just 0..1).
 * Register it in {@link Perceptions} and it becomes a condition of action choice. One instance shared by all villagers,
 * so it holds no per-villager state.
 * <p>
 * An <em>attribute</em> is a perception of the villager itself that it wants to keep at or above its set value: actions
 * are also predicted to change it, and a deficit in it motivates them.
 */
public interface Perception {
    /** Server-side. Results outside -1..1 are cut off. */
    float sense(Villager villager);

    default boolean isAttribute() {
        return false;
    }

    static Perception attribute(Function<Villager, Float> sense) {
        return new Perception() {
            @Override
            public float sense(Villager villager) {
                return sense.apply(villager);
            }

            @Override
            public boolean isAttribute() {
                return true;
            }
        };
    }
}
