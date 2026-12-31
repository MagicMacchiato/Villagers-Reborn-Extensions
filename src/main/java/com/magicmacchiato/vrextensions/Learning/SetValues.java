package com.magicmacchiato.vrextensions.Learning;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

import java.util.HashMap;
import java.util.Map;

import static com.magicmacchiato.vrextensions.VillagersRebornExtensionsMod.LOGGER;

/**
 * One villager's set value of each attribute, by attribute name. Each is rolled the first time it is needed and then
 * kept, so villagers saved before an attribute existed get one too.
 */
public class SetValues {
    private final Map<String, Float> values = new HashMap<>();

    public float get(String name, Attribute attribute, RandomSource random) {
        return this.values.computeIfAbsent(name, key -> {
            float value = attribute.rollSetValue(random);
            LOGGER.info("Rolled set value of {}: {}", key, value);
            return value;
        });
    }

    public void save(CompoundTag tag) {
        this.values.forEach(tag::putFloat);
    }

    public void load(CompoundTag tag) {
        for (String name : tag.getAllKeys()) this.values.put(name, tag.getFloat(name));
    }
}
