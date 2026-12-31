package com.magicmacchiato.vrextensions.Learning;

import com.magicmacchiato.vrextensions.Actions.VillagerAction;
import com.magicmacchiato.vrextensions.Actions.VillagerActions;
import com.magicmacchiato.vrextensions.Utils.NamedTensor;
import com.magicmacchiato.vrextensions.Utils.NamedVector;
import net.minecraft.nbt.CompoundTag;

/**
 * One villager's W[action][condition][attribute], with actions named by their registry name. Starts all zero, so every
 * action is predicted to change nothing until the villager has tried it.
 */
public class ActionWeights {
    private static final String KEY = "weights";
    /** MOCK - learning rate. Updates overshoot if rate times the sum of x squared reaches 2. */
    public static final float RATE = 0.2f;

    private final NamedTensor tensor = new NamedTensor(
            new NamedVector(VillagerActions.REGISTRY.keySet().stream().map(Object::toString).toArray(String[]::new)),
            Perceptions.conditions(),
            Perceptions.attributes());

    /** The predicted change of each attribute if the villager does this action under conditions x. */
    public NamedVector.Vector predict(VillagerAction action, NamedVector.Vector x) {
        return this.tensor.apply(name(action), x);
    }

    /**
     * Delta rule for the action that was done: {@code W[action][c][k] += RATE * x[c] * error[k]}, where error is the
     * measured change minus the predicted one. Other actions do not change.
     */
    public void learn(VillagerAction action, NamedVector.Vector x, NamedVector.Vector error) {
        this.tensor.addOuter(name(action), x, error, RATE);
    }

    private static String name(VillagerAction action) {
        return String.valueOf(VillagerActions.REGISTRY.getKey(action));
    }

    public void save(CompoundTag tag) {
        this.tensor.save(tag, KEY);
    }

    public void load(CompoundTag tag) {
        this.tensor.load(tag, KEY);
    }
}
