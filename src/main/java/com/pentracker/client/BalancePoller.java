package com.pentracker.client;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Silently polls /bal every 10s purely to keep current balance known
 * for the prestige remaining display. Suppresses the response from chat.
 */
public class BalancePoller {

    private static final Logger LOGGER = LoggerFactory.getLogger("PenTracker");
    private static final Pattern BALANCE_PATTERN = Pattern.compile("\\$([\\d,]+(?:\\.\\d+)?)");
    private static final long POLL_INTERVAL_MS = 10_000;

    private double currentBalance = -1;
    private long lastPollMs = 0;
    private boolean listenersRegistered = false;
    private final MoneyTracker moneyTracker;

    public BalancePoller(MoneyTracker moneyTracker) {
        this.moneyTracker = moneyTracker;
    }

    public void init() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            String text = message.getString();
            // Log every message that contains Balance and $ so we can debug
            if (text.contains("Balance") && text.contains("$")) {
                LOGGER.info("[PenTracker] BalancePoller candidate: '{}'", text);
            }
            String lowerText = text.toLowerCase();
            boolean isPayMessage = lowerText.contains("you got") || lowerText.contains("you have sent")
                || lowerText.contains("paid") || (text.contains("from") && text.contains("Balance:"))
                || (text.contains("to ") && text.contains("sent"));
            boolean isBalResponse = !isPayMessage
                && (text.contains("Balance") && text.contains("$"))
                && !text.contains("Commissary") && !text.contains("Shop") && !text.contains("AutoSell");
            if (isBalResponse) {
                handleResponse(text);
                ConfigManager cm = PenTrackerClient.getConfigManager();
                return cm == null || !cm.getDisplay().suppressBalResponse;
            }
            return true;
        });
        listenersRegistered = true;
    }

    public void tick() {
        if (!listenersRegistered) return;
        if (AfkManager.isModSuspended()) return;
        long now = System.currentTimeMillis();
        if (now - lastPollMs < POLL_INTERVAL_MS) return;
        lastPollMs = now;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.getConnection() == null) return;
        client.getConnection().sendCommand("bal");
    }

    private void handleResponse(String text) {
        Matcher m = BALANCE_PATTERN.matcher(text);
        double largest = -1;
        while (m.find()) {
            try {
                double val = Double.parseDouble(m.group(1).replace(",", ""));
                if (val > largest) largest = val;
            } catch (NumberFormatException ignored) {}
        }
        if (largest >= 0) {
            currentBalance = largest;
            moneyTracker.setCurrentBalance(largest);
            LOGGER.info("[PenTracker] Balance updated: ${}", largest);
        }
    }

    /** Forces an immediate poll on next tick after AFK resume */
    public void resetPollTimer() {
        lastPollMs = 0;
    }

    public double getCurrentBalance() { return currentBalance; }
}
