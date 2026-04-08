package com.pentracker.client;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tracks money earned from sells over a rolling 1-hour window.
 * Listens for 3 server sell message formats.
 * /phmoney clear wipes all data.
 */
public class MoneyTracker {

    private static final Logger LOGGER = LoggerFactory.getLogger("PenTracker");
    private static final long ONE_HOUR_MS = 3_600_000L;

    // [AutoSell] Autosold: x items for +$xxx,xxx
    private static final Pattern AUTOSELL = Pattern.compile(
        "\\[AutoSell\\].*?\\+\\$([\\d,]+(?:\\.\\d+)?)"
    );
    // Commissary >> You have successfully sold x items for $xxx,xxx.xx
    private static final Pattern COMMISSARY = Pattern.compile(
        "Commissary.*?sold.*?\\$([\\d,]+(?:\\.\\d+)?)"
    );
    // [Shop] You sold x [item] to [gameid] for $xxx,xxx.xx
    private static final Pattern SHOP = Pattern.compile(
        "\\[Shop\\].*?for \\$([\\d,]+(?:\\.\\d+)?)"
    );
    // [Elite Fish Merchant] You have sold your fish for a Total: $171,600.
    private static final Pattern FISH_SELL = Pattern.compile(
        "You have sold your fish for a Total:\\s*\\$([\\d,]+(?:\\.\\d+)?)"
    );

    // Rolling window: each entry is (timestamp, amount)
    private final Deque<long[]> sells = new ArrayDeque<>();
    private String lastMessage = "";

    private boolean listenersRegistered = false;

    public void init() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            String text = message.getString();
            handleMessage(text);
            handleFishSell(lastMessage + " " + text);
            lastMessage = text;
            // Suppress fish sell messages if configured
            ConfigManager cm = PenTrackerClient.getConfigManager();
            if (cm != null && cm.getDisplay().suppressFishSell) {
                if (text.contains("You have sold your fish") || text.contains("sold your fish for a Total")) {
                    return false;
                }
            }
            return true;
        });
        listenersRegistered = true;
        LOGGER.info("[PenTracker] MoneyTracker initialized");
    }

    private void handleMessage(String text) {
        double amount = -1;

        Matcher m = AUTOSELL.matcher(text);
        if (m.find()) amount = parseAmount(m.group(1));

        if (amount < 0) {
            m = COMMISSARY.matcher(text);
            if (m.find()) amount = parseAmount(m.group(1));
        }

        if (amount < 0) {
            m = SHOP.matcher(text);
            if (m.find()) amount = parseAmount(m.group(1));
        }

        if (amount > 0) recordSell(amount);
    }

    private void handleFishSell(String combined) {
        Matcher m = FISH_SELL.matcher(combined);
        if (m.find()) recordSell(parseAmount(m.group(1)));
    }

    private void recordSell(double amount) {
        if (amount <= 0) return;
        long now = System.currentTimeMillis();
        // Deduplicate — don't record same amount within 500ms
        if (!sells.isEmpty()) {
            long[] last = sells.peekLast();
            if (now - last[0] < 500 && last[1] == (long)(amount * 100)) return;
        }
        sells.addLast(new long[]{now, (long)(amount * 100)});
        LOGGER.info("[PenTracker] Sell recorded: ${} (total window: ${})", amount, getHourlyTotal());
    }

    private double parseAmount(String s) {
        try { return Double.parseDouble(s.replace(",", "")); }
        catch (NumberFormatException e) { return -1; }
    }

    /** Remove entries older than 1 hour */
    private void purgeOld() {
        long cutoff = System.currentTimeMillis() - ONE_HOUR_MS;
        while (!sells.isEmpty() && sells.peekFirst()[0] < cutoff) {
            sells.pollFirst();
        }
    }

    /** Total money earned in the last hour */
    public double getHourlyTotal() {
        purgeOld();
        double total = 0;
        for (long[] entry : sells) total += entry[1] / 100.0;
        return total;
    }

    /** Most recent sell amount */
    public double getLastSell() {
        purgeOld();
        if (sells.isEmpty()) return 0;
        return sells.peekLast()[1] / 100.0;
    }

    public int getSellCount() {
        purgeOld();
        return sells.size();
    }

    public boolean hasData() { return !sells.isEmpty(); }

    public void clear() {
        sells.clear();
        LOGGER.info("[PenTracker] MoneyTracker cleared.");
    }

    // Kept for prestige remaining display — not used for hourly tracking
    private double currentBalance = -1;
    public void setCurrentBalance(double bal) { this.currentBalance = bal; }
    public double getCurrentBalance() { return currentBalance; }
}
