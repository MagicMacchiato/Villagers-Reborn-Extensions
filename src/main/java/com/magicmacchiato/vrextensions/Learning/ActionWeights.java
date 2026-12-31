package com.magicmacchiato.vrextensions.Learning;

import com.magicmacchiato.vrextensions.Actions.VillagerAction;
import com.magicmacchiato.vrextensions.Actions.VillagerActions;
import com.magicmacchiato.vrextensions.Utils.NamedTensor;
import com.magicmacchiato.vrextensions.Utils.NamedVector;
import net.minecraft.nbt.CompoundTag;

/**
 * One villager's W[action][condition][attribute], with actions named by their registry name. All zero until learning
 * exists, so every action is predicted to change nothing.
 */
public class ActionWeights {
    private static final String KEY = "weights";

    private final NamedTensor tensor = new NamedTensor(
            new NamedVector(VillagerActions.REGISTRY.keySet().stream().map(Object::toString).toArray(String[]::new)),
            Perceptions.conditions(),
            Perceptions.attributes());

    /** The predicted change of each attribute if the villager does this action under conditions x. */
    public NamedVector.Vector predict(VillagerAction action, NamedVector.Vector x) {
        return this.tensor.apply(String.valueOf(VillagerActions.REGISTRY.getKey(action)), x);
    }

    public void save(CompoundTag tag) {
        this.tensor.save(tag, KEY);
    }

    public void load(CompoundTag tag) {
        this.tensor.load(tag, KEY);
    }
}
