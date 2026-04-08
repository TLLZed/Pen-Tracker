package com.pentracker.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.world.item.ItemStack;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Called from mixin when a container content packet arrives.
 * If a vault GUI is open, caches the contents.
 */
public class VaultCacheInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger("PenTracker");
    private static final Pattern VAULT_TITLE = Pattern.compile("Vault #(\\d+)");

    private static VaultCache vaultCache;
    private static FishingTracker fishingTracker;

    public static void init(VaultCache cache) {
        vaultCache = cache;
    }

    public static void init(VaultCache cache, FishingTracker tracker) {
        vaultCache = cache;
        fishingTracker = tracker;
    }

    public static void onContainerContent(ClientboundContainerSetContentPacket packet) {
        Minecraft client = Minecraft.getInstance();
        if (client.screen == null) return;

        String title = client.screen.getTitle().getString();

        // Handle vault caching
        if (vaultCache != null) {
            Matcher m = VAULT_TITLE.matcher(title);
            if (m.find()) {
                int vaultNum = Integer.parseInt(m.group(1));
                List<ItemStack> items = packet.items();
                int vaultSlots = Math.min(54, items.size());
                vaultCache.setVaultContents(vaultNum, items.subList(0, vaultSlots));
                LOGGER.info("[PenTracker] Intercepted vault #{} contents ({} slots)", vaultNum, vaultSlots);
            }
        }

        // Handle key menu scanning
        if (fishingTracker != null && title.equals("Your Keys")) {
            fishingTracker.setKeyMenuContents(packet.items());
        }
    }
}
