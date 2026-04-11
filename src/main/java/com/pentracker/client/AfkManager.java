package com.pentracker.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tracks genuine player activity (movement + real chat).
 * Suspends mod polling 15s before going AFK to prevent commands from
 * pulling the player out of AFK mode.
 * Resumes only when the server broadcasts that the player is no longer AFK.
 */
public class AfkManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("PenTracker");
    private static final long AFK_THRESHOLD_MS   = 10 * 60 * 1000; // 10 minutes
    private static final long PRE_AFK_SUSPEND_MS = 15 * 1000;       // suspend 15s before /afk
    private static final double MOVE_THRESHOLD   = 0.01;

    private long lastActivityMs = -1; // -1 = not yet connected to a server
    private boolean isAfk = false;
    private Vec3 lastPos = null;
    private String cachedPlayerName = null;

    private static boolean suspended = false;
    private static boolean tradeSuspended = false;

    private MoneyTracker moneyTracker;
    private ShardTracker shardTracker;
    private FishingTracker fishingTracker;
    private BalancePoller balancePoller;

    public AfkManager(MoneyTracker moneyTracker, ShardTracker shardTracker,
                      FishingTracker fishingTracker, BalancePoller balancePoller) {
        this.moneyTracker   = moneyTracker;
        this.shardTracker   = shardTracker;
        this.fishingTracker = fishingTracker;
        this.balancePoller  = balancePoller;
    }

    public static boolean isSuspended()    { return suspended; }
    public static boolean isModSuspended() { return suspended || tradeSuspended; }
    public static void setTradeSuspended(boolean value) { tradeSuspended = value; }

    private String getPlayerName() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return null;
        return client.player.getGameProfile().name();
    }

    public void init() {
        // Reset idle timer when player joins a server
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            lastActivityMs = System.currentTimeMillis();
            isAfk = false;
            suspended = false;
            cachedPlayerName = null;
            LOGGER.info("[PenTracker] Joined server — AFK timer started");
        });

        // Clear state on disconnect so it doesn't carry over between sessions
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            lastActivityMs = -1;
            isAfk = false;
            suspended = false;
            tradeSuspended = false;
            cachedPlayerName = null;
            LOGGER.info("[PenTracker] Disconnected — AFK state reset");
        });

        // Real player chat = activity
        ClientSendMessageEvents.CHAT.register(message -> {
            if (!isAfk) onActivity("chat");
        });

        // Player manually typed /afk — suspend immediately, don't resume until server says so
        ClientSendMessageEvents.COMMAND.register(command -> {
            if (command.trim().equalsIgnoreCase("afk")) {
                LOGGER.info("[PenTracker] Player sent /afk — suspending mod and clearing trackers");
                suspended = true;
                isAfk = true;
                clearTrackers();
            }
        });

        // Use server broadcast as the source of truth for AFK state.
        // The server uses a nickname plugin so getGameProfile().name() won't match
        // the broadcast. Instead we extract the nickname from the "is now AFK"
        // broadcast the moment we know it's ours (isAfk already true from our own
        // timer/command), then use that cached nickname to match the return broadcast.
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            String text = message.getString();

            if (text.contains("is now AFK") && isAfk) {
                // We know this is ours — extract the nickname from the broadcast
                // Format: "AFK » <nickname> is now AFK"
                if (cachedPlayerName == null) {
                    int idx = text.indexOf(" is now AFK");
                    if (idx > 0) {
                        String before = text.substring(0, idx);
                        int spaceIdx = before.lastIndexOf(' ');
                        if (spaceIdx >= 0) {
                            cachedPlayerName = before.substring(spaceIdx + 1).trim();
                            LOGGER.info("[PenTracker] Captured AFK nickname from broadcast: '{}'", cachedPlayerName);
                        }
                    }
                }
                LOGGER.info("[PenTracker] Server confirmed AFK");
                suspended = true;
            } else if (text.contains("is no longer AFK") && (isAfk || suspended)) {
                boolean mentionsPlayer = cachedPlayerName != null && text.contains(cachedPlayerName);
                if (mentionsPlayer) {
                    LOGGER.info("[PenTracker] Server confirmed no longer AFK — resuming mod");
                    suspended = false;
                    isAfk = false;
                    lastActivityMs = System.currentTimeMillis();
                    resumeTrackers();
                }
            }
            return true;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || lastActivityMs == -1) return;

            // Track movement — only counts as activity if not already AFK
            Vec3 pos = client.player.position();
            if (lastPos != null && pos.distanceTo(lastPos) > MOVE_THRESHOLD && !isAfk) {
                onActivity("movement");
            }
            lastPos = pos;

            long idle = System.currentTimeMillis() - lastActivityMs;

            // Step 1: suspend polling 15s before threshold so no in-flight commands
            if (!suspended && !isAfk && idle >= AFK_THRESHOLD_MS - PRE_AFK_SUSPEND_MS) {
                LOGGER.info("[PenTracker] Pre-AFK: suspending mod polling");
                suspended = true;
            }

            // Step 2: send /afk at the 10 minute mark
            if (!isAfk && idle >= AFK_THRESHOLD_MS) {
                isAfk = true;
                clearTrackers();
                LOGGER.info("[PenTracker] 10 min idle — sending /afk and clearing trackers");
                if (client.getConnection() != null) {
                    client.getConnection().sendCommand("afk");
                }
            }
        });
    }

    private void onActivity(String reason) {
        if (suspended || isAfk) {
            LOGGER.info("[PenTracker] Activity detected ({}) but waiting for server AFK broadcast to resume", reason);
        }
        lastActivityMs = System.currentTimeMillis();
    }

    private void clearTrackers() {
        if (moneyTracker  != null) moneyTracker.clear();
        if (shardTracker  != null) shardTracker.reset();
        if (fishingTracker != null) fishingTracker.clear();
        LOGGER.info("[PenTracker] Trackers cleared for AFK");
    }

    private void resumeTrackers() {
        // Reset shard baseline so first post-AFK poll doesn't spike with AFK gains
        if (shardTracker  != null) shardTracker.resetBaseline();
        // Reset balance poller poll timer so it polls immediately on return
        if (balancePoller != null) balancePoller.resetPollTimer();
        LOGGER.info("[PenTracker] Trackers resumed after AFK");
    }
}
