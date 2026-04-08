package com.pentracker.client;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public class PdcHelper {

    private static CompoundTag getBukkitValues(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return null;
        CompoundTag tag = customData.copyTag();
        if (!tag.contains("PublicBukkitValues")) return null;
        return (CompoundTag) tag.get("PublicBukkitValues");
    }

    public static boolean hasKey(ItemStack stack, String key) {
        CompoundTag bv = getBukkitValues(stack);
        return bv != null && bv.contains(key);
    }

    public static String getString(ItemStack stack, String key) {
        CompoundTag bv = getBukkitValues(stack);
        if (bv == null || !bv.contains(key)) return null;
        return bv.getString(key).orElse(null);
    }

    public static int getInt(ItemStack stack, String key) {
        CompoundTag bv = getBukkitValues(stack);
        if (bv == null || !bv.contains(key)) return -1;
        return bv.getInt(key).orElse(-1);
    }

    public static boolean getBoolean(ItemStack stack, String key) {
        CompoundTag bv = getBukkitValues(stack);
        if (bv == null || !bv.contains(key)) return false;
        return bv.getByte(key).orElse((byte)0) == 1;
    }
}
