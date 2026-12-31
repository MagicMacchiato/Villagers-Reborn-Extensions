package com.magicmacchiato.vrextensions.Behaviors;

import com.google.common.collect.ImmutableMap;
import com.magicmacchiato.vrextensions.Actions.ActionRun;
import com.magicmacchiato.vrextensions.Actions.VillagerAction;
import com.magicmacchiato.vrextensions.Actions.VillagerActions;
import com.magicmacchiato.vrextensions.Features.VillagerAttachments;
import com.magicmacchiato.vrextensions.Learning.ActionWeights;
import com.magicmacchiato.vrextensions.Learning.Perceptions;
import com.magicmacchiato.vrextensions.Utils.NamedVector;
import com.magicmacchiato.vrextensions.Utils.Random;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.magicmacchiato.vrextensions.VillagersRebornExtensionsMod.LOGGER;

/**
 * The one place a villager chooses among the registered {@link VillagerActions}. One instance per villager. Every
 * {@link #INTERVAL_TICKS} ticks, while idle and awake, it picks one of the actions that can start and runs it until it
 * finishes, times out, or the villager leaves the IDLE activity or falls asleep.
 * <p>
 * The pick is a softmax over each action's score (see {@link #score}). While the weights are all zero every score is 0,
 * so the pick is uniform.
 * <p>
 * When a run finishes by itself, the villager learns from it (see {@link #learn}). A run that is timed out or
 * interrupted teaches nothing.
 */
public class DecideActions extends Behavior<Villager> {
    public static final int INTERVAL_TICKS = 100;
    /** MOCK - softmax temperature over scores: higher spreads the choice more evenly. */
    public static final double TEMPERATURE = 0.2;

    private long nextDecision;
    private ActionRun run;
    /** The action of the current run, and what the villager sensed when it chose it. */
    private VillagerAction action;
    private Perceptions.Senses before;
    /** Game time at which the current run is stopped. */
    private long deadline;
    private boolean finished;

    public DecideActions() {
        // The time limit is per action (see deadline), so the behavior's own never applies.
        super(ImmutableMap.of(), Integer.MAX_VALUE - 1);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager owner) {
        long now = level.getGameTime();
        if (now < this.nextDecision) return false;
        this.nextDecision = now + INTERVAL_TICKS;
        if (!isFree(owner)) return false;

        List<VillagerAction> candidates = new ArrayList<>();
        for (VillagerAction action : VillagerActions.REGISTRY) {
            if (action.canStart(owner)) candidates.add(action);
        }
        if (candidates.isEmpty()) return false;
        Perceptions.Senses senses = Perceptions.sense(owner);
        // An action may still find nothing to do; then try another.
        while (!candidates.isEmpty()) {
            VillagerAction action = choose(owner, senses, candidates);
            candidates.remove(action);
            ActionRun next = action.createRun(level, owner);
            if (next != null) {
                this.run = next;
                this.action = action;
                this.before = senses;
                this.deadline = now + action.maxDurationTicks();
                return true;
            }
        }
        return false;
    }

    private static VillagerAction choose(Villager owner, Perceptions.Senses senses, List<VillagerAction> candidates) {
        double[] scores = candidates.stream().mapToDouble(action -> score(owner, senses, action)).toArray();
        return Random.pickWeighted(candidates, Random.softmax(scores, TEMPERATURE), owner.getRandom());
    }

    /** Sum over the attributes of deficit times predicted change. */
    private static double score(Villager owner, Perceptions.Senses senses, VillagerAction action) {
        ActionWeights weights = VillagerAttachments.actionWeights(owner);
        if (weights == null) return 0;
        return senses.deficits().dot(weights.predict(action, senses.conditions()));
    }

    private static boolean isFree(Villager villager) {
        return !villager.isSleeping() && villager.getBrain().isActive(Activity.IDLE);
    }

    @Override
    protected void start(ServerLevel level, Villager owner, long gameTime) {
        this.finished = false;
        this.run.start(level, gameTime);
    }

    @Override
    protected boolean canStillUse(ServerLevel level, Villager owner, long gameTime) {
        return !this.finished && gameTime <= this.deadline && isFree(owner);
    }

    @Override
    protected void tick(ServerLevel level, Villager owner, long gameTime) {
        this.finished = !this.run.tick(level, gameTime);
    }

    @Override
    protected void stop(ServerLevel level, Villager owner, long gameTime) {
        this.run.stop(level, gameTime);
        if (this.finished && this.run.teaches()) learn(owner);
        this.run = null;
        this.action = null;
        this.before = null;
    }

    /** Compares how the attributes changed over the run with the prediction, and moves the weights by the error. */
    private void learn(Villager owner) {
        ActionWeights weights = VillagerAttachments.actionWeights(owner);
        if (weights == null || !owner.isAlive()) return;
        NamedVector.Vector predicted = weights.predict(this.action, this.before.conditions());
        NamedVector.Vector measured = Perceptions.sense(owner).attributes().minus(this.before.attributes());
        NamedVector.Vector error = measured.minus(predicted);
        weights.learn(this.action, this.before.conditions(), error);
        LOGGER.info("{} learns from {}: predicted {}, measured {}, error {}", owner.getName().getString(),
                VillagerActions.REGISTRY.getKey(this.action), Arrays.toString(predicted.VECTOR),
                Arrays.toString(measured.VECTOR), Arrays.toString(error.VECTOR));
    }
}
