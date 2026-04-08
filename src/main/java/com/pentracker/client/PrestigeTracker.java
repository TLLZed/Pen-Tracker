package com.pentracker.client;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Listens for server chat announcing a prestige-up for the local player.
 * Format: "»»» PlayerName has prestiged to Prestige 27 and earned..."
 * Saves the new level to the toml so it persists across sessions.
 */
public class PrestigeTracker {

    private static final Logger LOGGER = LoggerFactory.getLogger("PenTracker");
    private static final Pattern PRESTIGE_PATTERN = Pattern.compile("has prestiged to Prestige (\\d+)");

    private final ConfigManager configManager;
    private String localPlayerName = null;

    public PrestigeTracker(ConfigManager configManager) {
        this.configManager = configManager;
    }

    public void init(String playerName) {
        this.localPlayerName = playerName;

        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receptionTimestamp) -> {
            handleMessage(message.getString());
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) handleMessage(message.getString());
        });

        LOGGER.info("[PenTracker] PrestigeTracker initialized for player: {}", playerName);
    }

    private void handleMessage(String text) {
        if (localPlayerName == null) return;
        if (!text.contains(localPlayerName)) return;

        Matcher m = PRESTIGE_PATTERN.matcher(text);
        if (m.find()) {
            int newPrestige = Integer.parseInt(m.group(1));
            int oldPrestige = getPrestige();
            LOGGER.info("[PenTracker] Prestige up detected: {} -> {}", oldPrestige, newPrestige);
            configManager.savePrestigeLevel(newPrestige);
        }
    }

    public boolean isInitialized() {
        return localPlayerName != null;
    }

    /** Always reads from config so R-key reload is respected. */
    public int getPrestige() {
        return configManager.getDisplay().prestigeLevel;
    }
}
