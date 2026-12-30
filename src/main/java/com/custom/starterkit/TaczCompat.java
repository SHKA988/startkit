package com.custom.starterkit;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Безопасная интеграция с TaCZ 1.2.0-hotfix2 через рефлексию.
 * Не требует JAR-файла TaCZ на этапе компиляции.
 */
public final class TaczCompat {
    private static boolean initialized = false;
    private static boolean available = false;

    private static Method mGetAllCommonGunIndex;
    private static Method mGetCommonGunIndex;
    private static Method mGetCommonAmmoIndex;

    private static Method mGunBuilderCreate;
    private static Method mGunBuilderSetId;
    private static Method mGunBuilderSetCount;
    private static Method mGunBuilderSetAmmoCount;
    private static Method mGunBuilderSetFireMode;
    private static Method mGunBuilderSetAmmoInBarrel;
    private static Method mGunBuilderBuild;

    private static Method mAmmoBuilderCreate;
    private static Method mAmmoBuilderSetId;
    private static Method mAmmoBuilderSetCount;
    private static Method mAmmoBuilderBuild;

    private static Method mIndexGetType;
    private static Method mIndexGetGunData;
    private static Method mAmmoIndexGetStackSize;

    private static Method mGunDataGetAmmoId;
    private static Method mGunDataGetAmmoAmount;
    private static Method mGunDataGetBolt;
    private static Method mGunDataGetFireModeSet;

    private static List<ResourceLocation> cachedPistols = null;

    private TaczCompat() {}

    public static synchronized boolean isAvailable() {
        if (initialized) {
            return available;
        }
        initialized = true;
        if (!ModList.get().isLoaded("tacz")) {
            available = false;
            return false;
        }
        try {
            Class<?> timelessApi = Class.forName("com.tacz.guns.api.TimelessAPI");
            mGetAllCommonGunIndex = timelessApi.getMethod("getAllCommonGunIndex");
            mGetCommonGunIndex = timelessApi.getMethod("getCommonGunIndex", ResourceLocation.class);
            mGetCommonAmmoIndex = timelessApi.getMethod("getCommonAmmoIndex", ResourceLocation.class);

            Class<?> fireModeCls = Class.forName("com.tacz.guns.api.item.gun.FireMode");
            Class<?> gunBuilder = Class.forName("com.tacz.guns.api.item.builder.GunItemBuilder");
            mGunBuilderCreate = gunBuilder.getMethod("create");
            mGunBuilderSetId = gunBuilder.getMethod("setId", ResourceLocation.class);
            mGunBuilderSetCount = gunBuilder.getMethod("setCount", int.class);
            mGunBuilderSetAmmoCount = gunBuilder.getMethod("setAmmoCount", int.class);
            mGunBuilderSetFireMode = gunBuilder.getMethod("setFireMode", fireModeCls);
            mGunBuilderSetAmmoInBarrel = gunBuilder.getMethod("setAmmoInBarrel", boolean.class);
            mGunBuilderBuild = gunBuilder.getMethod("build");

            Class<?> ammoBuilder = Class.forName("com.tacz.guns.api.item.builder.AmmoItemBuilder");
            mAmmoBuilderCreate = ammoBuilder.getMethod("create");
            mAmmoBuilderSetId = ammoBuilder.getMethod("setId", ResourceLocation.class);
            mAmmoBuilderSetCount = ammoBuilder.getMethod("setCount", int.class);
            mAmmoBuilderBuild = ammoBuilder.getMethod("build");

            Class<?> commonGunIndex = Class.forName("com.tacz.guns.resource.index.CommonGunIndex");
            mIndexGetType = commonGunIndex.getMethod("getType");
            mIndexGetGunData = commonGunIndex.getMethod("getGunData");

            Class<?> commonAmmoIndex = Class.forName("com.tacz.guns.resource.index.CommonAmmoIndex");
            mAmmoIndexGetStackSize = commonAmmoIndex.getMethod("getStackSize");

            Class<?> gunData = Class.forName("com.tacz.guns.resource.pojo.data.gun.GunData");
            mGunDataGetAmmoId = gunData.getMethod("getAmmoId");
            mGunDataGetAmmoAmount = gunData.getMethod("getAmmoAmount");
            mGunDataGetBolt = gunData.getMethod("getBolt");
            mGunDataGetFireModeSet = gunData.getMethod("getFireModeSet");

            available = true;
            StarterKitMod.LOGGER.info("TaCZ API successfully hooked for Starter Kit.");
        } catch (Throwable t) {
            available = false;
            StarterKitMod.LOGGER.error("Failed to initialize TaCZ reflection bridge", t);
        }
        return available;
    }

    @Nullable
    public static ResourceLocation pickRandomPistol(RandomSource random) {
        if (!isAvailable()) {
            return null;
        }
        List<ResourceLocation> pistols = getPistolPool();
        if (pistols.isEmpty()) {
            return null;
        }
        return pistols.get(random.nextInt(pistols.size()));
    }

    private static List<ResourceLocation> getPistolPool() {
        if (cachedPistols != null && !cachedPistols.isEmpty()) {
            return cachedPistols;
        }
        List<ResourceLocation> pistols = new ArrayList<>();
        try {
            @SuppressWarnings("unchecked")
            Set<Map.Entry<ResourceLocation, Object>> entries =
                    (Set<Map.Entry<ResourceLocation, Object>>) mGetAllCommonGunIndex.invoke(null);
            for (Map.Entry<ResourceLocation, Object> entry : entries) {
                Object index = entry.getValue();
                String type = String.valueOf(mIndexGetType.invoke(index));
                if ("pistol".equalsIgnoreCase(type)) {
                    pistols.add(entry.getKey());
                }
            }
        } catch (Throwable t) {
            StarterKitMod.LOGGER.error("Failed to build TaCZ pistol pool", t);
        }
        if (!pistols.isEmpty()) {
            cachedPistols = pistols;
        }
        return pistols;
    }

    public static ItemStack createGunById(ResourceLocation gunId) {
        if (!isAvailable() || gunId == null) {
            return ItemStack.EMPTY;
        }
        try {
            Optional<?> opt = (Optional<?>) mGetCommonGunIndex.invoke(null, gunId);
            if (opt.isEmpty()) {
                return ItemStack.EMPTY;
            }
            Object index = opt.get();
            Object gunData = mIndexGetGunData.invoke(index);
            int maxAmmo = Math.max(0, (int) mGunDataGetAmmoAmount.invoke(gunData));
            List<?> modes = (List<?>) mGunDataGetFireModeSet.invoke(gunData);
            Object mode = (modes != null && !modes.isEmpty()) ? modes.get(0) : null;
            Object bolt = mGunDataGetBolt.invoke(gunData);
            boolean needsBarrel = bolt != null && !"OPEN_BOLT".equals(bolt.toString()) && maxAmmo > 0;

            Object builder = mGunBuilderCreate.invoke(null);
            mGunBuilderSetId.invoke(builder, gunId);
            mGunBuilderSetCount.invoke(builder, 1);
            mGunBuilderSetAmmoCount.invoke(builder, maxAmmo);
            if (mode != null) {
                mGunBuilderSetFireMode.invoke(builder, mode);
            }
            mGunBuilderSetAmmoInBarrel.invoke(builder, needsBarrel);
            return (ItemStack) mGunBuilderBuild.invoke(builder);
        } catch (Throwable t) {
            StarterKitMod.LOGGER.error("Failed to create TaCZ pistol {}", gunId, t);
            return ItemStack.EMPTY;
        }
    }

    public static List<ItemStack> createAmmoForGunSplit(ResourceLocation gunId, int totalCount) {
        List<ItemStack> stacks = new ArrayList<>();
        if (!isAvailable() || gunId == null || totalCount <= 0) {
            return stacks;
        }
        try {
            Optional<?> opt = (Optional<?>) mGetCommonGunIndex.invoke(null, gunId);
            if (opt.isEmpty()) {
                return stacks;
            }
            Object gunData = mIndexGetGunData.invoke(opt.get());
            ResourceLocation ammoId = (ResourceLocation) mGunDataGetAmmoId.invoke(gunData);
            if (ammoId == null) {
                return stacks;
            }
            int maxStackSize = getAmmoStackSize(ammoId);
            int remaining = totalCount;
            while (remaining > 0) {
                int part = Math.min(remaining, maxStackSize);
                Object builder = mAmmoBuilderCreate.invoke(null);
                mAmmoBuilderSetId.invoke(builder, ammoId);
                mAmmoBuilderSetCount.invoke(builder, part);
                ItemStack ammoStack = (ItemStack) mAmmoBuilderBuild.invoke(builder);
                if (!ammoStack.isEmpty()) {
                    stacks.add(ammoStack);
                }
                remaining -= part;
            }
        } catch (Throwable t) {
            StarterKitMod.LOGGER.error("Failed to create TaCZ ammo for pistol {}", gunId, t);
        }
        return stacks;
    }

    private static int getAmmoStackSize(ResourceLocation ammoId) {
        try {
            Optional<?> opt = (Optional<?>) mGetCommonAmmoIndex.invoke(null, ammoId);
            if (opt.isPresent()) {
                int size = (int) mAmmoIndexGetStackSize.invoke(opt.get());
                return Math.max(1, size);
            }
        } catch (Throwable ignored) {}
        return 60;
    }
}
