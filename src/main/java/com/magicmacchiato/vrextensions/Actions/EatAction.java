package com.magicmacchiato.vrextensions.Actions;

import com.javic.slimpatch.entity.VillagerEquipmentHolder;
import com.magicmacchiato.vrextensions.Features.VillagerAttachments;
import com.magicmacchiato.vrextensions.Features.VillagerEating;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

import static com.magicmacchiato.vrextensions.VillagersRebornExtensionsMod.LOGGER;

/**
 * The eat action: the villager eats one item of food it carries, taken from its main hand, else its equipment inventory,
 * else its vanilla inventory (where picked-up food goes). The first food found is taken; there is no preference yet.
 * <p>
 * Food from an inventory is held in the main hand while eating. What the hand held waits in the equipment inventory
 * meanwhile, and both go back afterwards, also when the run is interrupted. Everything stays in saved slots, so nothing
 * is lost if the villager unloads mid-meal (it then keeps the food in hand).
 * <p>
 * Particles and sound are sent from here instead of using {@code startUsingItem}: the base mod's combat tick stops item
 * use every tick for a villager without a weapon.
 */
public class EatAction implements VillagerAction {
    private static final int FULL = 20;
    private static final int CHEW_INTERVAL_TICKS = 4;
    private static final int MAX_DURATION_TICKS = 100;

    @Override
    public boolean canStart(Villager villager) {
        FoodData food = VillagerAttachments.food(villager);
        return food != null && food.getFoodLevel() < FULL && villager.getTarget() == null
                && villager instanceof VillagerEquipmentHolder;
    }

    @Override
    @Nullable
    public ActionRun createRun(ServerLevel level, Villager villager) {
        VillagerEquipmentHolder equipment = (VillagerEquipmentHolder) villager;
        if (isFood(equipment.getPersistentMainHandItem(), villager)) return new Run(villager, equipment, null, -1, -1);

        for (Container source : new Container[]{equipment.getEquipmentInventory(), villager.getInventory()}) {
            for (int slot = 0; slot < source.getContainerSize(); slot++) {
                if (!isFood(source.getItem(slot), villager)) continue;
                // Where the hand item waits: the slot the food leaves, or else a free equipment slot.
                int park = source == equipment.getEquipmentInventory() ? slot : emptySlot(equipment.getEquipmentInventory());
                if (park < 0 && !equipment.getPersistentMainHandItem().isEmpty()) continue;
                return new Run(villager, equipment, source, slot, park);
            }
        }
        return null;
    }

    @Override
    public int maxDurationTicks() {
        return MAX_DURATION_TICKS;
    }

    private static boolean isFood(ItemStack stack, Villager villager) {
        return !stack.isEmpty() && stack.getFoodProperties(villager) != null;
    }

    private static int emptySlot(Container container) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).isEmpty()) return slot;
        }
        return -1;
    }

    /** One meal. */
    private static final class Run implements ActionRun {
        private final Villager owner;
        private final VillagerEquipmentHolder equipment;
        /** Where the food came from, or null if it was in the hand already. */
        private final Container source;
        private final int sourceSlot;
        /** Equipment slot holding the former hand item, -1 if the hand was empty and no slot is used. */
        private final int parkSlot;
        /** The former hand item. */
        private ItemStack former = ItemStack.EMPTY;
        /** What this run last put in the hand; anything else there means someone else changed it. */
        private ItemStack held = ItemStack.EMPTY;
        private long finishAt;

        private Run(Villager owner, VillagerEquipmentHolder equipment, @Nullable Container source, int sourceSlot,
                    int parkSlot) {
            this.owner = owner;
            this.equipment = equipment;
            this.source = source;
            this.sourceSlot = sourceSlot;
            this.parkSlot = parkSlot;
        }

        @Override
        public void start(ServerLevel level, long gameTime) {
            if (this.source != null) {
                this.former = this.equipment.getPersistentMainHandItem();
                ItemStack food = this.source.getItem(this.sourceSlot).copy();
                this.source.setItem(this.sourceSlot, ItemStack.EMPTY);
                if (this.parkSlot >= 0) this.equipment.getEquipmentInventory().setItem(this.parkSlot, this.former.copy());
                hold(food);
            } else {
                this.held = this.equipment.getPersistentMainHandItem();
                this.equipment.syncPersistentMainHand();
            }
            this.finishAt = gameTime + this.held.getUseDuration(this.owner);
            LOGGER.info("{} starts eating {}", this.owner.getName().getString(), this.held.getHoverName().getString());
        }

        @Override
        public boolean tick(ServerLevel level, long gameTime) {
            // Taken away, for example through the equipment menu.
            if (!ItemStack.matches(this.equipment.getPersistentMainHandItem(), this.held)) return false;
            this.owner.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            if (gameTime >= this.finishAt) {
                swallow(level);
                return false;
            }
            if (gameTime % CHEW_INTERVAL_TICKS == 0) chew(level);
            return true;
        }

        private void chew(ServerLevel level) {
            Vec3 mouth = this.owner.getEyePosition().add(this.owner.getLookAngle().scale(0.35)).subtract(0, 0.2, 0);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, this.held.copy()),
                    mouth.x, mouth.y, mouth.z, 5, 0.08, 0.08, 0.08, 0.03);
            level.playSound(null, this.owner.blockPosition(), this.held.getEatingSound(), SoundSource.NEUTRAL,
                    0.7F, 0.9F + this.owner.getRandom().nextFloat() * 0.2F);
        }

        /** Uses up one item (with its effects and leftovers, such as a bowl) and applies the meal. */
        private void swallow(ServerLevel level) {
            ItemStack food = this.held.copy();
            FoodProperties meal = food.getFoodProperties(this.owner);
            if (meal == null) return;
            hold(food.finishUsingItem(level, this.owner));
            VillagerEating.eat(this.owner, meal);
        }

        private void hold(ItemStack stack) {
            this.held = stack.copy();
            this.equipment.setPersistentMainHandItem(stack);
            this.equipment.syncPersistentMainHand();
        }

        /** Puts the leftover food and the former hand item back, unless either place was changed by someone else. */
        @Override
        public void stop(ServerLevel level, long gameTime) {
            if (this.source == null) return;
            if (!ItemStack.matches(this.equipment.getPersistentMainHandItem(), this.held)) return;
            if (!this.source.equals(this.equipment.getEquipmentInventory()) || this.sourceSlot != this.parkSlot) {
                if (!this.source.getItem(this.sourceSlot).isEmpty()) return;
            }
            Container equipmentInventory = this.equipment.getEquipmentInventory();
            if (this.parkSlot >= 0) {
                if (!ItemStack.matches(equipmentInventory.getItem(this.parkSlot), this.former)) return;
                equipmentInventory.setItem(this.parkSlot, ItemStack.EMPTY);
            }
            this.source.setItem(this.sourceSlot, this.held.copy());
            hold(this.former);
        }
    }
}
