package com.custom.starterkit;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.List;

@Mod(StarterKitMod.MOD_ID)
public class StarterKitMod {
    public static final String MOD_ID = "starterkit";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final String TAG_KIT_GIVEN = "starterkit_given";
    private static final int TOTAL_AMMO = 60;

    public StarterKitMod() {
        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("Starter Kit Mod initialized.");
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        CompoundTag persistent = player.getPersistentData();
        CompoundTag persisted = persistent.getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.getBoolean(TAG_KIT_GIVEN)) {
            return;
        }

        persisted.putBoolean(TAG_KIT_GIVEN, true);
        persistent.put(Player.PERSISTED_NBT_TAG, persisted);

        giveStarterKit(player);
    }

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        // Сохраняем флаг выдачи набора после смерти игрока
        CompoundTag oldPersisted = event.getOriginal().getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (oldPersisted.getBoolean(TAG_KIT_GIVEN)) {
            CompoundTag newPersistent = event.getEntity().getPersistentData();
            CompoundTag newPersisted = newPersistent.getCompound(Player.PERSISTED_NBT_TAG);
            newPersisted.putBoolean(TAG_KIT_GIVEN, true);
            newPersistent.put(Player.PERSISTED_NBT_TAG, newPersisted);
        }
    }

    private void giveStarterKit(ServerPlayer player) {
        RandomSource random = player.getRandom();

        // 1. Случайный пистолет из TaCZ + 60 патронов к нему
        if (TaczCompat.isAvailable()) {
            ResourceLocation pistolId = TaczCompat.pickRandomPistol(random);
            if (pistolId != null) {
                ItemStack pistolStack = TaczCompat.createGunById(pistolId);
                if (!pistolStack.isEmpty()) {
                    giveOrDrop(player, pistolStack);
                }

                List<ItemStack> ammoStacks = TaczCompat.createAmmoForGunSplit(pistolId, TOTAL_AMMO);
                for (ItemStack ammoStack : ammoStacks) {
                    giveOrDrop(player, ammoStack);
                }
            } else {
                LOGGER.warn("No TaCZ pistols found when giving starter kit to {}", player.getGameProfile().getName());
            }
        } else {
            LOGGER.warn("TaCZ is not available when giving starter kit to {}", player.getGameProfile().getName());
        }

        // 2. Кожаный нагрудник
        giveOrDrop(player, new ItemStack(Items.LEATHER_CHESTPLATE));

        // 3. Деревянный топор
        giveOrDrop(player, new ItemStack(Items.WOODEN_AXE));

        // 4. Стейк 2 шт.
        giveOrDrop(player, new ItemStack(Items.COOKED_BEEF, 2));

        // 5. Бутылочка воды
        ItemStack waterBottle = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
        giveOrDrop(player, waterBottle);
    }

    private void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        boolean added = player.getInventory().add(stack);
        if (!added && !stack.isEmpty()) {
            player.drop(stack, false);
        }
    }
}
