package com.pentracker.client;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ShardTracker {

    private static final Logger LOGGER = LoggerFactory.getLogger("PenTracker");
    private static final Pattern BALANCE_PATTERN = Pattern.compile("Mining Shards.*?Balance.*?([\\d,]+)");
    private static final long POLL_INTERVAL_MS = 10_000;
    private static final double WINDOWS_PER_HOUR = 3600.0 / 10.0;
    private static final long ONE_HOUR_MS = 3_600_000L;

    private double prevBalance = -1;
    private double currBalance = -1;
    private double lastWindowEarned = 0;
    private double shardsPerHour = 0;

    // Rolling 1hr window of (timestamp, shardsGained) per poll
    private final Deque<long[]> earnedWindow = new ArrayDeque<>();

    private long lastPollMs = 0;
    private boolean listenersRegistered = false;

    public void init() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            String text = message.getString();
            if (text.contains("Mining Shards") && text.contains("Balance")) {
                handleBalanceResponse(text);
                ConfigManager cm = PenTrackerClient.getConfigManager();
                return cm == null || !cm.getDisplay().suppressShardBalance;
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
        LOGGER.info("[PenTracker] ShardTracker polling /shards balance");
        client.getConnection().sendCommand("shards balance");
    }

    private void handleBalanceResponse(String text) {
        Matcher m = BALANCE_PATTERN.matcher(text);
        if (!m.find()) return;
        double balance;
        try { balance = Double.parseDouble(m.group(1).replace(",", "")); }
        catch (NumberFormatException e) { return; }

        if (prevBalance < 0) {
            prevBalance = balance;
            currBalance = balance;
            return;
        }

        prevBalance = currBalance;
        currBalance = balance;
        double delta = currBalance - prevBalance;

        if (delta < 0) {
            lastWindowEarned = 0;
            shardsPerHour = 0;
        } else {
            lastWindowEarned = delta;
            shardsPerHour = delta * WINDOWS_PER_HOUR;
            // Record gain in rolling window
            earnedWindow.addLast(new long[]{System.currentTimeMillis(), (long) delta});
        }
    }

    private void purgeOldEarned() {
        long cutoff = System.currentTimeMillis() - ONE_HOUR_MS;
        while (!earnedWindow.isEmpty() && earnedWindow.peekFirst()[0] < cutoff) {
            earnedWindow.pollFirst();
        }
    }

    /** Total shards earned in the last hour from polling deltas */
    public double getShardsEarnedHour() {
        purgeOldEarned();
        long total = 0;
        for (long[] entry : earnedWindow) total += entry[1];
        return total;
    }

    public double getShardsPerHour() { return shardsPerHour; }
    public double getLastWindowEarned() { return lastWindowEarned; }
    public double getCurrentBalance() { return currBalance; }
    public boolean hasFirstSample() { return prevBalance >= 0; }

    /** Resets poll baseline without wiping earned window — used on AFK resume */
    public void resetBaseline() {
        prevBalance = -1;
        // Set lastPollMs to now so the next poll fires cleanly after one full interval,
        // giving the server time to register the player as active again
        lastPollMs = System.currentTimeMillis();
        LOGGER.info("[PenTracker] ShardTracker baseline reset — will poll in {}s", POLL_INTERVAL_MS / 1000);
    }

    public void reset() {
        prevBalance = -1; currBalance = -1;
        lastWindowEarned = 0; shardsPerHour = 0;
        lastPollMs = 0;
        earnedWindow.clear();
    }
}
