package com.magicmacchiato.vrextensions.Features.Mood;

import com.javic.slimpatch.entity.VillagerPersonality;
import com.magicmacchiato.vrextensions.Dialogue.Semantic;
import com.magicmacchiato.vrextensions.Enums.Emotion;
import com.magicmacchiato.vrextensions.Utils.NamedVector;
import com.magicmacchiato.vrextensions.Utils.Vectors;
import com.magicmacchiato.vrextensions.VillagersRebornExtensionsMod;

import static com.magicmacchiato.vrextensions.VillagersRebornExtensionsMod.LOGGER;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.food.FoodProperties;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Mood {
    /** NBT key of one axis is this prefix plus its name in {@link Vectors#MOODS}. */
    private static final String KEY_PREFIX = "vrextensions:mood.";

    /** Largest allowed magnitude of a single personality reaction value in the JSON (values above 1 amplify). */
    public static final float REACTION_LIMIT = 2.0f;

    /**
     * How each personality reacts to each semantic, as a vector in {@link Vectors#SEMANTIC} order.
     * Each value is in [-REACTION_LIMIT, REACTION_LIMIT]: negative = dislikes, positive = likes. Loaded from
     * assets/vrextensions/personality_reactions.json by {@link #loadReactions(Path)} (MOCK values - to be tuned).
     */
    private static volatile Map<VillagerPersonality, NamedVector.Vector> personalityReactions = Map.of();

    public static Map<VillagerPersonality, NamedVector.Vector> getPersonalityReactions() {
        return personalityReactions;
    }

    /**
     * Loads personality reactions from JSON of the form
     * {@code {"FRIENDLY": {"friendly": 0.8, "mean": -0.6, "flirt": 0.2, "joke": 0.5}, ...}}.
     * Entries that are unknown, incomplete, non-finite or outside +-REACTION_LIMIT are skipped with an error, and every
     * personality missing afterwards is reported (its reaction then counts as 0).
     */
    public static void loadReactions(Path file) {
        Map<VillagerPersonality, NamedVector.Vector> map = new EnumMap<>(VillagerPersonality.class);
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            for (var entry : root.entrySet()) {
                VillagerPersonality personality = parsePersonality(entry.getKey());
                if (personality == null) {
                    LOGGER.error("personality_reactions: unknown personality '{}'.", entry.getKey());
                    continue;
                }
                NamedVector.Vector vector = parseReaction(personality, entry.getValue());
                if (vector != null) map.put(personality, vector);
            }
        } catch (Exception e) {
            LOGGER.error("Failed to read personality reactions {}", file, e);
        }
        for (VillagerPersonality p : VillagerPersonality.values()) {
            if (!map.containsKey(p)) LOGGER.error("personality_reactions: no valid entry for {}; its reactions count as 0.", p);
        }
        personalityReactions = Collections.unmodifiableMap(map);
        LOGGER.info("Loaded personality reactions for {} personalities.", map.size());
    }

    private static VillagerPersonality parsePersonality(String name) {
        for (VillagerPersonality p : VillagerPersonality.values()) {
            if (p.name().equalsIgnoreCase(name)) return p;
        }
        return null;
    }

    private static NamedVector.Vector parseReaction(VillagerPersonality personality, JsonElement element) {
        if (!element.isJsonObject()) {
            LOGGER.error("personality_reactions: {} must be an object.", personality);
            return null;
        }
        JsonObject obj = element.getAsJsonObject();
        for (String key : obj.keySet()) {
            if (!List.of(Vectors.SEMANTIC).contains(key)) {
                LOGGER.error("personality_reactions: {} has unknown semantic '{}'.", personality, key);
                return null;
            }
        }
        float[] values = new float[Vectors.SEMANTIC.length];
        for (int i = 0; i < values.length; i++) {
            String name = Vectors.SEMANTIC[i];
            JsonElement v = obj.get(name);
            if (v == null || !v.isJsonPrimitive() || !v.getAsJsonPrimitive().isNumber()) {
                LOGGER.error("personality_reactions: {} is missing a numeric '{}'.", personality, name);
                return null;
            }
            float f = v.getAsFloat();
            if (!Float.isFinite(f) || Math.abs(f) > REACTION_LIMIT) {
                LOGGER.error("personality_reactions: {}.{} = {} is outside +-{}.", personality, name, f, REACTION_LIMIT);
                return null;
            }
            values[i] = f;
        }
        return Vectors.SEMANTIC_VECTOR.newVector(values);
    }

    /** How strongly a reaction score (about -2..2) shifts the mood. */
    public static final float POSITIVENESSS_SCALE = 0.5f;
    /** MOCK - how strongly a reaction score shifts eagerness (wanting to keep talking). Same sign as the reaction. */
    public static final float EAGERNESS_SCALE = 1.0f;
    /** MOCK - how strongly a reaction score shifts security through conversation. Kept small: world events dominate. */
    public static final float CONVERSATION_SECURITY_SCALE = 0.5f;
    public static final float MOOD_LIMIT = 5.0f;

    /** MOCK - damage multiplier bonus in 0..1: security drop = damage * (1 + DAMAGE_COEFFICIENT) + ... */
    public static final float DAMAGE_COEFFICIENT = 0.5f;
    /** Avoids division by zero when current health reaches 0. */
    public static final float HEALTH_EPSILON = 0.1f;
    /** MOCK - scales the raw drop down to the +-MOOD_LIMIT range. */
    public static final float SECURITY_SCALE = 0.1f;

    /** One value per {@link Vectors#MOODS} axis, each kept within +-MOOD_LIMIT by {@link #add}. */
    private NamedVector.Vector values;

    public Mood(float positiveness, float eagerness, float security) {
        this.values = Vectors.MOOD_VECTOR.newVector(new float[]{positiveness, eagerness, security});
    }

    public Mood() {
        this(0f, 0f, 0f);
    }

    /** A copy of the current values; changing it does not change the mood. */
    public NamedVector.Vector getValues() {
        return this.values.copy();
    }

    public float getPositiveness() {
        return this.values.at(Vectors.POSITIVENESS);
    }

    public float getEagerness() {
        return this.values.at(Vectors.EAGERNESS);
    }

    public float getSecurity() {
        return this.values.at(Vectors.SECURITY);
    }

    /** Positiveness + eagerness + security. */
    public float total() {
        return this.values.sum();
    }

    /** Adds a change to the mood, each axis clamped to +-MOOD_LIMIT. */
    public void add(NamedVector.Vector delta) {
        this.values = this.values.plus(delta).clamp(-MOOD_LIMIT, MOOD_LIMIT);
    }

    /** A mood change in {@link Vectors#MOODS} order. */
    private static NamedVector.Vector delta(float positiveness, float eagerness, float security) {
        return Vectors.MOOD_VECTOR.newVector(new float[]{positiveness, eagerness, security});
    }

    /** Reaction of a personality to a dialogue's semantics: dot(personality reaction, semantic). */
    public static float reaction(VillagerPersonality personality, Semantic semantic) {
        NamedVector.Vector reaction = personalityReactions.get(personality);
        if (reaction == null || semantic == null) return 0f;
        return reaction.dot(semantic.getVector());
    }

    /** MOCK - mood lost per turn for the normalized hunger lost in it, per {@link Vectors#MOODS} axis. */
    private static final NamedVector.Vector HUNGER_DECAY_WEIGHT =
            Vectors.MOOD_VECTOR.newVector(new float[]{0.6f, 0.3f, 0.5f});

    /** {@code mood - HUNGER_DECAY_WEIGHT * (hungerLost / 20)}, each axis clamped to +-MOOD_LIMIT. */
    public void applyHungerDecay(int hungerLost) {
        add(HUNGER_DECAY_WEIGHT.scale(-hungerLost * HUNGER_NORMALIZER));
    }

    /**
     * Applies a reaction score to the mood, each axis clamped to +-MOOD_LIMIT. A good conversation (reaction > 0)
     * raises positiveness, eagerness and security together; a bad one lowers them. Each axis has its own scale.
     */
    public void applyReaction(float reaction) {
        if (Float.isNaN(reaction)) return;
        add(delta(reaction * POSITIVENESSS_SCALE, reaction * EAGERNESS_SCALE, reaction * CONVERSATION_SECURITY_SCALE));
    }

    /**
     * Raises eagerness for hearing about interests: {@code matchSum * EAGERNESS_SCALE}, clamped to +-MOOD_LIMIT.
     * Independent of how the line was received ({@link #applyReaction}).
     */
    public void applyInterest(float matchSum) {
        if (Float.isNaN(matchSum)) return;
        add(delta(0f, matchSum * EAGERNESS_SCALE, 0f));
    }

    /** MOCK - weights of the food transform, per {@link Vectors#FOOD} element. No bias vector yet. */
    private static final NamedVector.Vector FOOD_WEIGHT =
            Vectors.FOOD_VECTOR.newVector(new float[]{0.8f, 0.7f, 0.3f});
    /** Normalizes hunger and saturation by the vanilla maximum of 20. */
    private static final float HUNGER_NORMALIZER = 1f / 20f;

    /**
     * Applies a meal to the mood: {@code FOOD_WEIGHT.matmul(<saturation, 0, hunger> / 20)}. Uses the food's own values,
     * whatever the villager had room for. Preference is 0 until favorite food exists.
     */
    public void applyFood(FoodProperties meal) {
        NamedVector.Vector food = Vectors.FOOD_VECTOR
                .newVector(new float[]{meal.saturation(), 0f, meal.nutrition()})
                .scale(HUNGER_NORMALIZER);
        add(FOOD_WEIGHT.matmul(food));
    }

    /**
     * Security drop from damage that actually got through (after armor etc.):
     * {@code damage * (1 + DAMAGE_COEFFICIENT) + (1 + maxHealth / (currentHealth + epsilon))}, times
     * {@link #SECURITY_SCALE}. {@code currentHealth} is the health left after the hit.
     * MOCK formula - to be redesigned.
     */
    public static float securityDrop(float damage, float maxHealth, float currentHealth) {
        if (!(damage > 0f)) return 0f;
        float raw = damage * (1f + DAMAGE_COEFFICIENT)
                + (1f + maxHealth / (Math.max(currentHealth, 0f) + HEALTH_EPSILON));
        return raw * SECURITY_SCALE;
    }

    /**
     * Security gain from healing: {@code healed * (1 + currentHealth / maxHealth)}, times
     * {@link #SECURITY_SCALE}. No flat term and no damage coefficient, so recovery is slower than the
     * drop from the same amount of damage. {@code currentHealth} is the health after the heal.
     * MOCK formula - to be redesigned.
     */
    public static float securityGain(float healed, float maxHealth, float currentHealth) {
        if (!(healed > 0f) || !(maxHealth > 0f)) return 0f;
        return healed * (1f + Math.min(currentHealth / maxHealth, 1f)) * SECURITY_SCALE;
    }

    /** Raises security by the gain for this heal, clamped to +-MOOD_LIMIT. */
    public void applyHeal(float healed, float maxHealth, float currentHealth) {
        add(delta(0f, 0f, securityGain(healed, maxHealth, currentHealth)));
    }

    /** Lowers security by the drop for this hit, clamped to +-MOOD_LIMIT. */
    public void applyDamage(float damage, float maxHealth, float currentHealth) {
        add(delta(0f, 0f, -securityDrop(damage, maxHealth, currentHealth)));
    }

    /** Console line after a mood update: {@code <npc_uuid>: positiveness: <p>, security: <s>, emotion: <e>}. */
    public void logState(UUID npcUuid) {
        VillagersRebornExtensionsMod.LOGGER.info("{}: positiveness: {}, eagerness: {}, security: {}, emotion: {}",
                npcUuid, getPositiveness(), getEagerness(), getSecurity(),
                Emotion.fromMood(getPositiveness(), getEagerness(), getSecurity()));
    }

    public void save(CompoundTag tag) {
        for (String axis : Vectors.MOODS) tag.putFloat(KEY_PREFIX + axis, this.values.at(axis));
    }

    public void load(CompoundTag tag) {
        // getFloat gives 0 for a missing key.
        for (String axis : Vectors.MOODS) this.values.set(axis, tag.getFloat(KEY_PREFIX + axis));
    }
}
