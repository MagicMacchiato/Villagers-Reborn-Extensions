package com.magicmacchiato.vrextensions.Actions;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;

import javax.annotation.Nullable;

/**
 * Something a villager can choose to do. One instance per kind of action, shared by all villagers, so it holds no
 * per-villager state. Register it in {@link VillagerActions}; {@code DecideActions} runs it.
 */
public interface VillagerAction {
    /** The hard rules: false means the action is not a candidate right now. */
    boolean canStart(Villager villager);

    /**
     * A new execution for this villager, or null if there turns out to be nothing to do (no target, ...). Changes
     * nothing: that happens from {@link ActionRun#start}. Only called after {@link #canStart} returned true.
     */
    @Nullable
    ActionRun createRun(ServerLevel level, Villager villager);

    /** A run still going after this many ticks is stopped. */
    int maxDurationTicks();
}
