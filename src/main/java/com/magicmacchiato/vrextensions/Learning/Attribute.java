package com.magicmacchiato.vrextensions.Learning;

import net.minecraft.util.RandomSource;

/**
 * A perception of the villager itself that it wants to keep at or above a set value of its own: actions are also
 * predicted to change it, and a deficit in it motivates them.
 */
public interface Attribute extends Perception {
    /** Survival comes before safety, safety before inner state: only the lowest tier with a deficit motivates. */
    int tier();

    /** A new set value for one villager, on the same scale as {@link #sense} but not limited to -1..1. */
    float rollSetValue(RandomSource random);
}
