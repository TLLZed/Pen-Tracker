package com.pentracker.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Dumps NBT/custom data of the held item to the log every 2 seconds.
 * Used to find PDC keys for baking ingredients, cookies, and fish.
 */
public class ItemDebugger {

    private static final Logger LOGGER = LoggerFactory.getLogger("PenTracker");
    private static final long DUMP_INTERVAL_MS = 2_000;

    private long lastDumpMs = 0;
    private String lastDumpedItem = "";

    public void tick() {
        long now = System.currentTimeMillis();
        if (now - lastDumpMs < DUMP_INTERVAL_MS) return;
        lastDumpMs = now;

        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;

        ItemStack held = client.player.getMainHandItem();
        if (held.isEmpty()) return;

        String displayName = held.getHoverName().getString();
        String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM
            .getKey(held.getItem()).toString();

        // Only log if item changed or every 2s for same item
        String key = displayName + "|" + itemId;
        if (key.equals(lastDumpedItem)) return;
        lastDumpedItem = key;

        LOGGER.info("[PenTracker-Debug] =============================");
        LOGGER.info("[PenTracker-Debug] Held item: '{}'", displayName);
        LOGGER.info("[PenTracker-Debug] Item ID:   {}", itemId);
        LOGGER.info("[PenTracker-Debug] Count:     {}", held.getCount());

        // Dump custom data (PDC is stored here by Paper/Spigot servers)
        CustomData customData = held.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            LOGGER.info("[PenTracker-Debug] Custom Data (PDC):");
            dumpTag(tag, "  ");
        } else {
            LOGGER.info("[PenTracker-Debug] Custom Data: none");
        }

        // Also dump any other components that might be relevant
        LOGGER.info("[PenTracker-Debug] Components: {}", held.getComponents());
        LOGGER.info("[PenTracker-Debug] =============================");
    }

    private void dumpTag(CompoundTag tag, String indent) {
        for (String key : tag.keySet()) {
            var value = tag.get(key);
            if (value instanceof CompoundTag nested) {
                LOGGER.info("[PenTracker-Debug] {}{}: {{", indent, key);
                dumpTag(nested, indent + "  ");
                LOGGER.info("[PenTracker-Debug] {}}}", indent);
            } else {
                LOGGER.info("[PenTracker-Debug] {}{}: {}", indent, key, value);
            }
        }
    }
}
