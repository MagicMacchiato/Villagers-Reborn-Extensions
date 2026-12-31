package com.magicmacchiato.vrextensions.Actions;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;

import static com.magicmacchiato.vrextensions.VillagersRebornExtensionsMod.MOD_ID;

/** The registry of {@link VillagerAction}s. Server-side only, so it is not synced to clients. */
public final class VillagerActions {
    private VillagerActions() {}

    public static final ResourceKey<Registry<VillagerAction>> KEY = ResourceKey.createRegistryKey(
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "villager_action"));

    public static final Registry<VillagerAction> REGISTRY = new RegistryBuilder<>(KEY).create();

    private static final DeferredRegister<VillagerAction> ACTIONS = DeferredRegister.create(REGISTRY, MOD_ID);

    public static final DeferredHolder<VillagerAction, TalkAction> TALK = ACTIONS.register("talk", TalkAction::new);
    public static final DeferredHolder<VillagerAction, EatAction> EAT = ACTIONS.register("eat", EatAction::new);

    /** Call from the mod constructor. */
    public static void init(IEventBus modBus) {
        modBus.addListener((NewRegistryEvent event) -> event.register(REGISTRY));
        ACTIONS.register(modBus);
    }
}
