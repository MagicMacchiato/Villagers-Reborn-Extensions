package com.magicmacchiato.vrextensions.Actions;

import net.minecraft.server.level.ServerLevel;

/** One execution of a {@link VillagerAction} by one villager. */
public interface ActionRun {
    void start(ServerLevel level, long gameTime);

    /** Called every tick after {@link #start}. False once there is nothing left to do. */
    boolean tick(ServerLevel level, long gameTime);

    /** Called exactly once after {@link #start}, whether the run finished, timed out or was interrupted. */
    void stop(ServerLevel level, long gameTime);
}
