package com.magicmacchiato.vrextensions.Learning;

import com.magicmacchiato.vrextensions.Features.Mood.Mood;
import com.magicmacchiato.vrextensions.Features.VillagerAttachments;
import com.magicmacchiato.vrextensions.Utils.NamedVector;
import com.magicmacchiato.vrextensions.Utils.Vectors;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static com.magicmacchiato.vrextensions.VillagersRebornExtensionsMod.MOD_ID;

/**
 * The registry of {@link Perception}s, and the vectors built from them. Server-side only, so it is not synced to
 * clients. To add a perception, register it here. See docs/action-choice.md.
 */
public final class Perceptions {
    private Perceptions() {}

    public static final ResourceKey<Registry<Perception>> KEY = ResourceKey.createRegistryKey(
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "perception"));

    public static final Registry<Perception> REGISTRY = new RegistryBuilder<>(KEY).create();

    private static final DeferredRegister<Perception> PERCEPTIONS = DeferredRegister.create(REGISTRY, MOD_ID);

    /** The first condition, always 1. Not a registered perception. */
    public static final String BIAS = "bias";

    /** MOCK - set value of every attribute: neutral mood, half hunger. */
    public static final float SET_VALUE = 0f;

    private static final float HALF_FOOD = 10f;
    private static final double PEOPLE_RADIUS = 16.0D;
    /** MOCK - this many people around is full intensity. */
    private static final float CROWD = 10f;

    static {
        for (String axis : Vectors.MOODS) {
            PERCEPTIONS.register(axis, () -> Perception.attribute(villager -> mood(villager, axis)));
        }
        PERCEPTIONS.register("hunger", () -> Perception.attribute(Perceptions::hunger));
        PERCEPTIONS.register("people_around", () -> Perceptions::peopleAround);
    }

    /** Call from the mod constructor. */
    public static void init(IEventBus modBus) {
        modBus.addListener((NewRegistryEvent event) -> event.register(REGISTRY));
        PERCEPTIONS.register(modBus);
    }

    /** Mood / 5. */
    private static float mood(Villager villager, String axis) {
        Mood mood = VillagerAttachments.mood(villager);
        return mood == null ? 0f : mood.getValues().at(axis) / Mood.MOOD_LIMIT;
    }

    /** (Food level - 10) / 10. */
    private static float hunger(Villager villager) {
        FoodData food = VillagerAttachments.food(villager);
        return food == null ? 0f : (food.getFoodLevel() - HALF_FOOD) / HALF_FOOD;
    }

    /** 0 for nobody, 1 for {@link #CROWD} or more villagers and players within {@link #PEOPLE_RADIUS} blocks. */
    private static float peopleAround(Villager villager) {
        double radiusSqr = PEOPLE_RADIUS * PEOPLE_RADIUS;
        int people = villager.level().getEntitiesOfClass(Villager.class, villager.getBoundingBox().inflate(PEOPLE_RADIUS),
                other -> other != villager && other.isAlive() && villager.distanceToSqr(other) <= radiusSqr).size();
        for (Player player : villager.level().players()) {
            if (player.isAlive() && !player.isSpectator() && villager.distanceToSqr(player) <= radiusSqr) people++;
        }
        return people / CROWD;
    }

    /** The names of the input x: bias and every perception. Only valid once registration is over. */
    public static NamedVector conditions() {
        return Schemas.CONDITIONS;
    }

    /** The names of what actions are predicted to change. Only valid once registration is over. */
    public static NamedVector attributes() {
        return Schemas.ATTRIBUTES;
    }

    /** What one villager senses right now: x for a prediction, and how far each attribute is below its set value. */
    public record Senses(NamedVector.Vector conditions, NamedVector.Vector deficits) {}

    public static Senses sense(Villager villager) {
        NamedVector.Vector x = conditions().newVector();
        NamedVector.Vector deficits = attributes().newVector();
        x.set(BIAS, 1f);
        REGISTRY.holders().forEach(holder -> {
            String name = holder.key().location().toString();
            Perception perception = holder.value();
            float value = Math.max(-1f, Math.min(1f, perception.sense(villager)));
            x.set(name, value);
            if (perception.isAttribute()) deficits.set(name, Math.max(0f, SET_VALUE - value));
        });
        return new Senses(x, deficits);
    }

    /** Built on first use, when the registry is complete. */
    private static final class Schemas {
        static final NamedVector CONDITIONS = schema(perception -> true, BIAS);
        static final NamedVector ATTRIBUTES = schema(Perception::isAttribute);

        private static NamedVector schema(Predicate<Perception> include, String... first) {
            List<String> names = new ArrayList<>(List.of(first));
            REGISTRY.holders().filter(holder -> include.test(holder.value()))
                    .forEach(holder -> names.add(holder.key().location().toString()));
            return new NamedVector(names.toArray(String[]::new));
        }
    }
}
