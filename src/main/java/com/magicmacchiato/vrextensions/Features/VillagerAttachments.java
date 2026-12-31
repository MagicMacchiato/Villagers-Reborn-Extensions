package com.magicmacchiato.vrextensions.Features;

import com.javic.slimpatch.entity.FamilyVillager;
import com.magicmacchiato.vrextensions.Actions.TalkHistory;
import com.magicmacchiato.vrextensions.Learning.ActionWeights;
import com.magicmacchiato.vrextensions.Learning.SetValues;
import com.magicmacchiato.vrextensions.Features.Mood.Mood;
import com.magicmacchiato.vrextensions.Features.Mood.MoodEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.food.FoodData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import javax.annotation.Nullable;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import static com.magicmacchiato.vrextensions.VillagersRebornExtensionsMod.MOD_ID;

/**
 * The data this mod keeps on each Villagers Reborn villager, as data attachments saved with the entity. The getters
 * return null for any other entity; for a villager they create the default value on first use.
 * To add new per-villager data: give its class save / load methods, then register it here.
 */
public final class VillagerAttachments {
    private VillagerAttachments() {}

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);

    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Mood>> MOOD =
            register("mood", Mood::new, Mood::save, Mood::load);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<VillagerRelationship>> RELATIONSHIP =
            register("relationship", VillagerRelationship::new, VillagerRelationship::save, VillagerRelationship::load);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<VillagerInterests>> INTERESTS =
            register("interests", VillagerInterests::new, VillagerInterests::save, VillagerInterests::load);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<TalkHistory>> TALK_HISTORY =
            register("talk_history", TalkHistory::new, TalkHistory::save, TalkHistory::load);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<ActionWeights>> ACTION_WEIGHTS =
            register("action_weights", ActionWeights::new, ActionWeights::save, ActionWeights::load);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<SetValues>> SET_VALUES =
            register("set_values", SetValues::new, SetValues::save, SetValues::load);
    /**
     * The same hunger data players have (food level 0-20, saturation, exhaustion). {@link FoodData#tick} only accepts a
     * player, so it is drained by {@link MoodEvents#onTick}. Separate from vanilla {@code Villager.foodLevel}, which is
     * the food reserve for breeding.
     */
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<FoodData>> FOOD =
            register("food", FoodData::new, FoodData::addAdditionalSaveData, FoodData::readAdditionalSaveData);

    /** Call from the mod constructor. */
    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    @Nullable
    public static Mood mood(Entity entity) {
        return get(entity, MOOD);
    }

    @Nullable
    public static VillagerRelationship relationship(Entity entity) {
        return get(entity, RELATIONSHIP);
    }

    @Nullable
    public static VillagerInterests interests(Entity entity) {
        return get(entity, INTERESTS);
    }

    @Nullable
    public static TalkHistory talkHistory(Entity entity) {
        return get(entity, TALK_HISTORY);
    }

    @Nullable
    public static ActionWeights actionWeights(Entity entity) {
        return get(entity, ACTION_WEIGHTS);
    }

    @Nullable
    public static SetValues setValues(Entity entity) {
        return get(entity, SET_VALUES);
    }

    @Nullable
    public static FoodData food(Entity entity) {
        return get(entity, FOOD);
    }

    @Nullable
    private static <T> T get(Entity entity, Supplier<AttachmentType<T>> type) {
        return entity instanceof FamilyVillager ? entity.getData(type) : null;
    }

    private static <T> DeferredHolder<AttachmentType<?>, AttachmentType<T>> register(
            String name, Supplier<T> factory, BiConsumer<T, CompoundTag> save, BiConsumer<T, CompoundTag> load) {
        IAttachmentSerializer<CompoundTag, T> serializer = new IAttachmentSerializer<>() {
            @Override
            public T read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
                T value = factory.get();
                load.accept(value, tag);
                return value;
            }

            @Override
            public CompoundTag write(T value, HolderLookup.Provider provider) {
                CompoundTag tag = new CompoundTag();
                save.accept(value, tag);
                return tag;
            }
        };
        return ATTACHMENTS.register(name, () -> AttachmentType.builder(factory).serialize(serializer).build());
    }
}
