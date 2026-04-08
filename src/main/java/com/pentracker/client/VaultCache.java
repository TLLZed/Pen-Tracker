package com.pentracker.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponentPatch;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.util.*;

/**
 * Persists vault contents using a simple slot-by-slot item ID + count approach.
 * Avoids complex HolderLookup/ItemStack serialization issues.
 */
public class VaultCache {

    private static final Logger LOGGER = LoggerFactory.getLogger("PenTracker");
    private final Map<Integer, List<ItemStack>> vaultContents = new HashMap<>();
    private File cacheFile;

    public void init() {
        cacheFile = FabricLoader.getInstance().getConfigDir()
            .resolve("pen_tracker_vaults.dat").toFile();
        load();
    }

    public void setVaultContents(int vaultNumber, List<ItemStack> items) {
        vaultContents.put(vaultNumber, new ArrayList<>(items));
        save();
        LOGGER.info("[PenTracker] Cached vault #{} ({} items)", vaultNumber, items.size());
    }

    public List<ItemStack> getVaultContents(int vaultNumber) {
        return vaultContents.getOrDefault(vaultNumber, null);
    }

    public boolean isCached(int vaultNumber) {
        return vaultContents.containsKey(vaultNumber);
    }

    private void save() {
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(cacheFile))) {
            out.writeInt(vaultContents.size());
            for (Map.Entry<Integer, List<ItemStack>> entry : vaultContents.entrySet()) {
                out.writeInt(entry.getKey());
                List<ItemStack> items = entry.getValue();
                out.writeInt(items.size());
                for (ItemStack stack : items) {
                    if (stack.isEmpty()) {
                        out.writeUTF("");
                        out.writeInt(0);
                    } else {
                        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM
                            .getKey(stack.getItem()).toString();
                        out.writeUTF(id);
                        out.writeInt(stack.getCount());
                        // Write display name for custom items
                        out.writeUTF(stack.getHoverName().getString());
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to save vault cache: {}", e.getMessage());
        }
    }

    private void load() {
        if (!cacheFile.exists()) return;
        try (DataInputStream in = new DataInputStream(new FileInputStream(cacheFile))) {
            int vaultCount = in.readInt();
            for (int v = 0; v < vaultCount; v++) {
                int vaultNum = in.readInt();
                int slotCount = in.readInt();
                List<ItemStack> items = new ArrayList<>();
                for (int i = 0; i < slotCount; i++) {
                    String id = in.readUTF();
                    int count = in.readInt();
                    String displayName = in.readUTF();
                    if (id.isEmpty() || count == 0) {
                        items.add(ItemStack.EMPTY);
                    } else {
                        var itemOpt = net.minecraft.core.registries.BuiltInRegistries.ITEM
                            .getOptional(net.minecraft.resources.ResourceLocation.parse(id));
                        if (itemOpt.isPresent()) {
                            ItemStack stack = new ItemStack(itemOpt.get(), count);
                            items.add(stack);
                        } else {
                            items.add(ItemStack.EMPTY);
                        }
                    }
                }
                vaultContents.put(vaultNum, items);
            }
            LOGGER.info("[PenTracker] Loaded vault cache: {} vaults", vaultContents.size());
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to load vault cache: {}", e.getMessage());
        }
    }
}
