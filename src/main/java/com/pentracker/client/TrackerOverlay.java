package com.pentracker.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

public class TrackerOverlay {

    private boolean visible = true;
    private boolean dragging = false;
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;
    private boolean scaling = false;
    private int scaleAnchorX = 0;
    private int scaleAnchorY = 0;
    private float scaleAtStart = 1.0f;
    private List<InventoryScanner.InventoryRow> cachedRows = List.of();
    private CookieScanner.CookieScanResult cachedCookies = new CookieScanner.CookieScanResult();
    private FishingTracker.FishScanResult cachedFish = new FishingTracker.FishScanResult();
    private long lastScanTime = 0;
    private static final long SCAN_INTERVAL_MS = 500;

    private final ConfigManager configManager;
    private final InventoryScanner scanner;
    private final PrestigeTracker prestigeTracker;
    private final ShardTracker shardTracker;
    private final MoneyTracker moneyTracker;
    private final BalancePoller balancePoller;
    private final FishingTracker fishingTracker;
    private final CookieScanner cookieScanner;

    private static final int PADDING          = 6;
    private static final int ROW_HEIGHT       = 11;
    private static final int HEADER_HEIGHT    = 20;
    private static final int TOP_BAR_HEIGHT   = 18;
    private static final int WARN_BAR_HEIGHT  = 12;
    private static final int TOTALS_HEIGHT    = 22;
    private static final int COL_ITEM         = 0;
    private static final int COL_QTY          = 90;
    private static final int COL_MONEY        = 120;
    private static final int COL_SHARDS       = 185;
    private static final int WINDOW_WIDTH     = 250;

    // Prestige theme (grey/purple)
    private static final int P_BORDER      = 0xFF607080;
    private static final int P_HEADER_BG   = 0xFF1A1A2A;
    private static final int P_TOP_BAR_BG  = 0xFF151525;
    private static final int P_LABEL       = 0xFFAABBCC;
    private static final int P_ACCENT      = 0xFFAA88FF;
    private static final int P_DIM         = 0xFF667788;

    // Shards theme (blue)
    private static final int S_BORDER      = 0xFF2255AA;
    private static final int S_HEADER_BG   = 0xFF0D1A33;
    private static final int S_TOP_BAR_BG  = 0xFF0A1520;
    private static final int S_LABEL       = 0xFF88CCFF;
    private static final int S_ACCENT      = 0xFF44FFFF;
    private static final int S_DIM         = 0xFF446688;

    // Money theme (green)
    private static final int M_BORDER      = 0xFF228844;
    private static final int M_HEADER_BG   = 0xFF0D2A15;
    private static final int M_TOP_BAR_BG  = 0xFF0A1A0D;
    private static final int M_LABEL       = 0xFF88FFAA;
    private static final int M_ACCENT      = 0xFF44FF88;
    private static final int M_DIM         = 0xFF336644;

    // Mining theme (grey)
    private static final int MN_BORDER     = 0xFF666666;
    private static final int MN_HEADER_BG  = 0xFF1A1A1A;
    private static final int MN_TOP_BAR_BG = 0xFF141414;
    private static final int MN_LABEL      = 0xFFAAAAAA;
    private static final int MN_ACCENT     = 0xFFCCCCCC;
    private static final int MN_DIM        = 0xFF555555;

    // Fishing theme (teal)
    private static final int F_BORDER      = 0xFF226688;
    private static final int F_HEADER_BG   = 0xFF0D2233;
    private static final int F_TOP_BAR_BG  = 0xFF0A1A22;
    private static final int F_LABEL       = 0xFF88DDCC;
    private static final int F_ACCENT      = 0xFF44EEDD;
    private static final int F_DIM         = 0xFF335566;

    // Cookie theme (warm orange/brown)
    private static final int C_BORDER      = 0xFF886633;
    private static final int C_HEADER_BG   = 0xFF2A1A0D;
    private static final int C_TOP_BAR_BG  = 0xFF1A110A;
    private static final int C_LABEL       = 0xFFDDAA66;
    private static final int C_ACCENT      = 0xFFFFCC88;
    private static final int C_DIM         = 0xFF664422;

    // Shared
    private static final int COLOR_BG           = 0xCC0D0D0D;
    private static final int COLOR_ROW_ALT      = 0x22FFFFFF;
    private static final int COLOR_TEXT         = 0xFFEEEEEE;
    private static final int COLOR_MONEY_VAL    = 0xFFFFD700;
    private static final int COLOR_SHARDS_VAL   = 0xFF88CCFF;
    private static final int COLOR_TOTAL_MONEY  = 0xFFFFAA00;
    private static final int COLOR_TOTAL_SHARDS = 0xFF44AAFF;
    private static final int COLOR_DIM          = 0xFF888888;
    private static final int COLOR_RELOAD       = 0xFF44FF88;
    private static final int COLOR_TOTALS_BG    = 0xFF2E1A1A;
    private static final int COLOR_WARN_BG      = 0xFF3A0000;
    private static final int COLOR_WARN_TEXT    = 0xFFFF4444;

    public TrackerOverlay(ConfigManager configManager, InventoryScanner scanner,
                          PrestigeTracker prestigeTracker, ShardTracker shardTracker,
                          MoneyTracker moneyTracker, BalancePoller balancePoller,
                          FishingTracker fishingTracker, CookieScanner cookieScanner) {
        this.configManager = configManager;
        this.scanner = scanner;
        this.prestigeTracker = prestigeTracker;
        this.shardTracker = shardTracker;
        this.moneyTracker = moneyTracker;
        this.balancePoller = balancePoller;
        this.fishingTracker = fishingTracker;
        this.cookieScanner = cookieScanner;
    }

    public void toggleVisible() { visible = !visible; }
    public boolean isVisible() { return visible; }

    public void forceReload() { configManager.reload(); lastScanTime = 0; }

    public void render(GuiGraphics ctx, float tickDelta) {
        if (!visible) return;

        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;

        TomlParser.DisplayConfig display = configManager.getDisplay();
        if (!display.overlayEnabled) return;
        String mode = display.mode != null ? display.mode : "prestige";
        int prestigeLevel = prestigeTracker.getPrestige();
        String playerUuid = client.player.getGameProfile().id().toString();
        var tr = client.font;

        long now = System.currentTimeMillis();
        if (now - lastScanTime > SCAN_INTERVAL_MS) {
            TomlParser.PrestigeConfig pc = configManager.getPrestige(prestigeLevel);
            double moneyBonusPercent = pc.moneyBonusPercent;
            if ("mining".equals(mode)) cachedRows = scanner.scan(prestigeLevel);
            if ("cookies".equals(mode)) cachedCookies = cookieScanner.scan(prestigeLevel, playerUuid);
            if ("fishing".equals(mode)) cachedFish = fishingTracker.scanInventory(prestigeLevel, playerUuid);
            lastScanTime = now;
        }

        // Pick theme
        int border, headerBg, topBarBg, labelCol, accentCol, dimCol;
        switch (mode) {
            case "shards"  -> { border=S_BORDER; headerBg=S_HEADER_BG; topBarBg=S_TOP_BAR_BG; labelCol=S_LABEL; accentCol=S_ACCENT; dimCol=S_DIM; }
            case "money"   -> { border=M_BORDER; headerBg=M_HEADER_BG; topBarBg=M_TOP_BAR_BG; labelCol=M_LABEL; accentCol=M_ACCENT; dimCol=M_DIM; }
            case "fishing" -> { border=F_BORDER; headerBg=F_HEADER_BG; topBarBg=F_TOP_BAR_BG; labelCol=F_LABEL; accentCol=F_ACCENT; dimCol=F_DIM; }
            case "cookies" -> { border=C_BORDER; headerBg=C_HEADER_BG; topBarBg=C_TOP_BAR_BG; labelCol=C_LABEL; accentCol=C_ACCENT; dimCol=C_DIM; }
            case "mining"  -> { border=MN_BORDER; headerBg=MN_HEADER_BG; topBarBg=MN_TOP_BAR_BG; labelCol=MN_LABEL; accentCol=MN_ACCENT; dimCol=MN_DIM; }
            default        -> { border=P_BORDER; headerBg=P_HEADER_BG; topBarBg=P_TOP_BAR_BG; labelCol=P_LABEL; accentCol=P_ACCENT; dimCol=P_DIM; }
        }

        // Collect warnings
        List<String> warnings = new ArrayList<>();
        if ("cookies".equals(mode)) {
            if (cachedCookies.hasWrongOwner) warnings.add("⚠ Not your ingredients/cookies!");
            if (cachedCookies.hasWrongPrestige) warnings.add("⚠ Wrong prestige ingredients!");
            if (cachedCookies.hasSpoiled) warnings.add("⚠ Spoiled ingredients detected!");
        }
        if ("fishing".equals(mode)) {
            if (cachedFish.hasWrongOwner) warnings.add("⚠ Fish owned by another player!");
            if (cachedFish.hasWrongPrestige) warnings.add("⚠ Unsellable fish (wrong prestige)!");
        }

        int x = display.windowX;
        int y = display.windowY;
        int w = WINDOW_WIDTH;
        float scale = Math.max(0.25f, Math.min(2.5f, display.overlayScale));

        // Apply uniform scale transform around top-left corner of overlay
        org.joml.Matrix3x2fStack pose = ctx.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale);
        pose.translate(-x, -y);

        // Height depends on mode
        int contentHeight;
        if ("mining".equals(mode)) {
            double[] totals = InventoryScanner.getTotals(cachedRows);
            contentHeight = HEADER_HEIGHT + TOP_BAR_HEIGHT
                + (cachedRows.size() * ROW_HEIGHT) + ROW_HEIGHT + 2 + TOTALS_HEIGHT + 6;
        } else if ("cookies".equals(mode)) {
            contentHeight = HEADER_HEIGHT + TOP_BAR_HEIGHT + (4 * ROW_HEIGHT) + TOTALS_HEIGHT + 6;
        } else if ("fishing".equals(mode)) {
            contentHeight = HEADER_HEIGHT + TOP_BAR_HEIGHT + (2 * ROW_HEIGHT) + TOTALS_HEIGHT + 8;
        } else {
            contentHeight = HEADER_HEIGHT + TOP_BAR_HEIGHT + 6;
        }
        int h = contentHeight + (warnings.size() * WARN_BAR_HEIGHT);

        // Background + border
        ctx.fill(x, y, x + w, y + h, COLOR_BG);
        ctx.fill(x, y, x + w, y + 1, border);
        ctx.fill(x, y + h - 1, x + w, y + h, border);
        ctx.fill(x, y, x + 1, y + h, border);
        ctx.fill(x + w - 1, y, x + w, y + h, border);

        // Header
        ctx.fill(x + 1, y + 1, x + w - 1, y + HEADER_HEIGHT, headerBg);
        ctx.drawString(tr, "§a⛏ PEN Tracker", x + PADDING, y + 6, labelCol, false);
        long secSince = (now - configManager.getLastReloadTime()) / 1000;
        String reloadLabel = "cfg: " + (secSince < 60 ? secSince + "s ago" : (secSince / 60) + "m ago");
        ctx.drawString(tr, reloadLabel, x + w - PADDING - tr.width(reloadLabel), y + 6, COLOR_RELOAD, false);

        int curY = y + HEADER_HEIGHT;

        // Warnings
        for (String warn : warnings) {
            ctx.fill(x + 1, curY, x + w - 1, curY + WARN_BAR_HEIGHT, COLOR_WARN_BG);
            ctx.drawString(tr, warn, x + PADDING, curY + 2, COLOR_WARN_TEXT, false);
            curY += WARN_BAR_HEIGHT;
        }

        // Top bar
        ctx.fill(x + 1, curY, x + w - 1, curY + TOP_BAR_HEIGHT, topBarBg);

        if ("prestige".equals(mode)) {
            // Current level config for bonuses, next level config for requirements
            TomlParser.PrestigeConfig pc     = configManager.getPrestige(prestigeLevel);
            TomlParser.PrestigeConfig nextPc = configManager.getPrestige(prestigeLevel + 1);
            String right = String.format("+%.1f%% x%.2fsh", pc.moneyBonusPercent, pc.shardMultiplier);
            ctx.drawString(tr, right, x + w - PADDING - tr.width(right), curY + 5, dimCol, false);
            String left = "P" + prestigeLevel + "  ";
            ctx.drawString(tr, left, x + PADDING, curY + 5, accentCol, false);
            if (nextPc.moneyRequirement > 0 || nextPc.shardRequirement > 0) {
                double moneyBal = balancePoller.getCurrentBalance();
                double shardBal = shardTracker.getCurrentBalance();
                String mid = "Need: ";
                if (nextPc.moneyRequirement > 0 && moneyBal >= 0)
                    mid += formatMoney(Math.max(0, nextPc.moneyRequirement - moneyBal));
                if (nextPc.moneyRequirement > 0 && nextPc.shardRequirement > 0) mid += " & ";
                if (nextPc.shardRequirement > 0 && shardBal >= 0)
                    mid += formatShards(Math.max(0, nextPc.shardRequirement - shardBal)) + "sh";
                int midX = x + PADDING + tr.width(left);
                int rightEdge = x + w - PADDING - tr.width(right) - 4;
                if (midX + tr.width(mid) > rightEdge) {
                    while (tr.width(mid + "…") > rightEdge - midX && mid.length() > 1)
                        mid = mid.substring(0, mid.length() - 1);
                    mid += "…";
                }
                ctx.drawString(tr, mid, midX, curY + 5, labelCol, false);
            }

        } else if ("shards".equals(mode)) {
            double sph = shardTracker.getShardsPerHour();
            double earned = shardTracker.getLastWindowEarned();
            double earnedHour = shardTracker.getShardsEarnedHour();
            String rateLabel = "Shards/hr: ";
            ctx.drawString(tr, rateLabel, x + PADDING, curY + 5, labelCol, false);
            ctx.drawString(tr, formatShards(sph), x + PADDING + tr.width(rateLabel), curY + 5, accentCol, false);
            String earnedHourStr = formatShards(earnedHour) + " earned/hr";
            ctx.drawString(tr, earnedHourStr, x + w - PADDING - tr.width(earnedHourStr), curY + 5, dimCol, false);


        } else if ("money".equals(mode)) {
            double hourlyTotal = moneyTracker.getHourlyTotal();
            double lastSell = moneyTracker.getLastSell();
            int sellCount = moneyTracker.getSellCount();
            String rateLabel = "Sold/hr: ";
            ctx.drawString(tr, rateLabel, x + PADDING, curY + 5, labelCol, false);
            ctx.drawString(tr, formatMoney(hourlyTotal), x + PADDING + tr.width(rateLabel), curY + 5, accentCol, false);
            String right = sellCount + " sells";
            if (lastSell > 0) right = "+" + formatMoney(lastSell) + "  " + right;
            ctx.drawString(tr, right, x + w - PADDING - tr.width(right), curY + 5, dimCol, false);

        } else if ("mining".equals(mode)) {
            ctx.drawString(tr, "Mining — Inventory", x + PADDING, curY + 5, accentCol, false);

        } else if ("fishing".equals(mode)) {
            ctx.drawString(tr, "Fishing Tracker", x + PADDING, curY + 5, accentCol, false);

        } else if ("cookies".equals(mode)) {
            String left = "W:" + cachedCookies.bakingWheat + " C:" + cachedCookies.bakingCocoa;
            ctx.drawString(tr, left, x + PADDING, curY + 5, accentCol, false);
            String right = "Batches: " + cachedCookies.possibleBatches + " → " + cachedCookies.possibleCookiesFromIngredients + " cookies";
            ctx.drawString(tr, right, x + w - PADDING - tr.width(right), curY + 5, dimCol, false);
        }

        curY += TOP_BAR_HEIGHT;

        // Content area
        if ("mining".equals(mode)) {
            renderMiningRows(ctx, tr, x, curY, w, border, labelCol);
        } else if ("cookies".equals(mode)) {
            renderCookieRows(ctx, tr, x, curY, w, border, labelCol, accentCol);
        } else if ("fishing".equals(mode)) {
            renderFishRows(ctx, tr, x, curY, w, border, labelCol);
        }

        pose.popMatrix();
    }

    private int drawKeyCount(GuiGraphics ctx, net.minecraft.client.gui.Font tr, int count, String label, int color, int x, int y) {
        String text = count + label + " ";
        ctx.drawString(tr, text, x, y, color, false);
        return x + tr.width(text);
    }

    private void renderMiningRows(GuiGraphics ctx, net.minecraft.client.gui.Font tr, int x, int curY, int w, int border, int labelCol) {
        double[] totals = InventoryScanner.getTotals(cachedRows);

        ctx.fill(x + 1, curY, x + w - 1, curY + ROW_HEIGHT + 2, 0xFF1E1E1E);
        ctx.drawString(tr, "Item",   x + PADDING + COL_ITEM,   curY + 2, labelCol,       false);
        ctx.drawString(tr, "Qty",    x + PADDING + COL_QTY,    curY + 2, labelCol,       false);
        ctx.drawString(tr, "Money",  x + PADDING + COL_MONEY,  curY + 2, COLOR_MONEY_VAL, false);
        ctx.drawString(tr, "Shards", x + PADDING + COL_SHARDS, curY + 2, COLOR_SHARDS_VAL, false);
        curY += ROW_HEIGHT + 2;

        ctx.fill(x + 1, curY, x + w - 1, curY + 1, border);
        curY += 1;

        if (cachedRows.isEmpty()) {
            ctx.drawString(tr, "No tracked items in inventory", x + PADDING, curY + 3, COLOR_DIM, false);
            curY += ROW_HEIGHT;
        } else {
            for (int i = 0; i < cachedRows.size(); i++) {
                InventoryScanner.InventoryRow row = cachedRows.get(i);
                if (i % 2 == 0) ctx.fill(x + 1, curY, x + w - 1, curY + ROW_HEIGHT, COLOR_ROW_ALT);
                String label = row.label;
                if (tr.width(label) > 82) {
                    while (tr.width(label + "…") > 82 && label.length() > 1)
                        label = label.substring(0, label.length() - 1);
                    label += "…";
                }
                ctx.drawString(tr, label,                        x + PADDING + COL_ITEM,   curY + 2, COLOR_TEXT,      false);
                ctx.drawString(tr, String.valueOf(row.quantity),  x + PADDING + COL_QTY,    curY + 2, COLOR_DIM,       false);
                ctx.drawString(tr, formatMoney(row.totalMoney),   x + PADDING + COL_MONEY,  curY + 2, COLOR_MONEY_VAL, false);
                if (row.hasShards)
                    ctx.drawString(tr, formatShards(row.totalShards), x + PADDING + COL_SHARDS, curY + 2, COLOR_SHARDS_VAL, false);
                else
                    ctx.drawString(tr, "—", x + PADDING + COL_SHARDS, curY + 2, COLOR_DIM, false);
                curY += ROW_HEIGHT;
            }
        }

        ctx.fill(x + 1, curY, x + w - 1, curY + 1, border);
        curY += 1;

        ctx.fill(x + 1, curY, x + w - 1, curY + TOTALS_HEIGHT, COLOR_TOTALS_BG);
        ctx.drawString(tr, "TOTAL",                        x + PADDING,              curY + 6, COLOR_DIM,          false);
        ctx.drawString(tr, formatMoney(totals[0]),          x + PADDING + COL_MONEY,  curY + 6, COLOR_TOTAL_MONEY,  false);
        ctx.drawString(tr, formatShards(totals[1]),         x + PADDING + COL_SHARDS, curY + 6, COLOR_TOTAL_SHARDS, false);
    }

    private void renderCookieRows(GuiGraphics ctx, net.minecraft.client.gui.Font tr, int x, int curY, int w, int border, int labelCol, int accentCol) {
        ctx.fill(x + 1, curY, x + w - 1, curY + 1, border);
        curY += 1;

        String[][] rows = {
            {"Baking Wheat",  String.valueOf(cachedCookies.bakingWheat)},
            {"Baking Cocoa",  String.valueOf(cachedCookies.bakingCocoa)},
            {"Cookies",       String.valueOf(cachedCookies.cookies)},
            {"Super Cookies", String.valueOf(cachedCookies.superCookies)},
        };

        for (int i = 0; i < rows.length; i++) {
            if (i % 2 == 0) ctx.fill(x + 1, curY, x + w - 1, curY + ROW_HEIGHT, COLOR_ROW_ALT);
            ctx.drawString(tr, rows[i][0], x + PADDING,          curY + 2, labelCol,   false);
            ctx.drawString(tr, rows[i][1], x + PADDING + COL_QTY, curY + 2, accentCol, false);
            curY += ROW_HEIGHT;
        }

        ctx.fill(x + 1, curY, x + w - 1, curY + 1, border);
        curY += 1;

        ctx.fill(x + 1, curY, x + w - 1, curY + TOTALS_HEIGHT, COLOR_TOTALS_BG);
        ctx.drawString(tr, "Cookie value:", x + PADDING, curY + 6, COLOR_DIM, false);
        ctx.drawString(tr, formatMoney(cachedCookies.cookieSellValue), x + PADDING + COL_MONEY, curY + 6, COLOR_TOTAL_MONEY, false);
        String rateLabel = cachedCookies.isGreenThumb ? "GT 55%" : "Std 70%";
        int rateColor = cachedCookies.isGreenThumb ? 0xFFFF8844 : 0xFF44FF88;
        ctx.drawString(tr, rateLabel, x + w - PADDING - tr.width(rateLabel), curY + 6, rateColor, false);
    }

    private void renderFishRows(GuiGraphics ctx, net.minecraft.client.gui.Font tr, int x, int curY, int w, int border, int labelCol) {
        ctx.fill(x + 1, curY, x + w - 1, curY + 1, border);
        curY += 1;

        // Session key drops
        ctx.fill(x + 1, curY, x + w - 1, curY + ROW_HEIGHT, COLOR_ROW_ALT);
        ctx.drawString(tr, "Session drops:", x + PADDING, curY + 2, labelCol, false);
        int kx = x + PADDING + COL_QTY;
        kx = drawKeyCount(ctx, tr, fishingTracker.getBasicKeys(),    "B", 0xFFAAAAAA, kx, curY + 2);
        kx = drawKeyCount(ctx, tr, fishingTracker.getCommonKeys(),   "C", 0xFF44FF44, kx, curY + 2);
        kx = drawKeyCount(ctx, tr, fishingTracker.getUncommonKeys(), "U", 0xFF4444FF, kx, curY + 2);
        kx = drawKeyCount(ctx, tr, fishingTracker.getRareKeys(),     "R", 0xFFAA44FF, kx, curY + 2);
        kx = drawKeyCount(ctx, tr, fishingTracker.getEpicKeys(),     "E", 0xFFFF8800, kx, curY + 2);
             drawKeyCount(ctx, tr, fishingTracker.getLegendaryKeys(),"L", 0xFFFFDD00, kx, curY + 2);
        curY += ROW_HEIGHT;

        // Key menu balance
        ctx.drawString(tr, "Key menu:", x + PADDING, curY + 2, labelCol, false);
        if (fishingTracker.hasMenuData()) {
            kx = x + PADDING + COL_QTY;
            kx = drawKeyCount(ctx, tr, fishingTracker.getMenuBasic(),    "B", 0xFFAAAAAA, kx, curY + 2);
            kx = drawKeyCount(ctx, tr, fishingTracker.getMenuCommon(),   "C", 0xFF44FF44, kx, curY + 2);
            kx = drawKeyCount(ctx, tr, fishingTracker.getMenuUncommon(), "U", 0xFF4444FF, kx, curY + 2);
            kx = drawKeyCount(ctx, tr, fishingTracker.getMenuRare(),     "R", 0xFFAA44FF, kx, curY + 2);
            kx = drawKeyCount(ctx, tr, fishingTracker.getMenuEpic(),     "E", 0xFFFF8800, kx, curY + 2);
                 drawKeyCount(ctx, tr, fishingTracker.getMenuLegendary(),"L", 0xFFFFDD00, kx, curY + 2);
        } else {
            ctx.drawString(tr, "open /key to read", x + PADDING + COL_QTY, curY + 2, 0xFF666666, false);
        }
        curY += ROW_HEIGHT;

        ctx.fill(x + 1, curY, x + w - 1, curY + ROW_HEIGHT, COLOR_ROW_ALT);
        ctx.drawString(tr, "Fish in inventory:", x + PADDING, curY + 2, labelCol, false);
        ctx.drawString(tr, String.valueOf(cachedFish.fishCount), x + PADDING + COL_QTY, curY + 2, 0xFFEEEEEE, false);
        curY += ROW_HEIGHT;

        ctx.drawString(tr, "Unsellable fish:", x + PADDING, curY + 2, labelCol, false);
        ctx.drawString(tr, String.valueOf(cachedFish.unsellableCount), x + PADDING + COL_QTY, curY + 2,
            cachedFish.unsellableCount > 0 ? COLOR_WARN_TEXT : 0xFFEEEEEE, false);
        curY += ROW_HEIGHT;

        ctx.fill(x + 1, curY, x + w - 1, curY + 1, border);
        curY += 1;

        ctx.fill(x + 1, curY, x + w - 1, curY + TOTALS_HEIGHT, COLOR_TOTALS_BG);
        ctx.drawString(tr, "Est. sell value:", x + PADDING, curY + 6, COLOR_DIM, false);
        ctx.drawString(tr, formatMoney(cachedFish.totalSellValue), x + PADDING + COL_MONEY, curY + 6, COLOR_TOTAL_MONEY, false);
    }

    private String formatMoney(double value) {
        if (value >= 1_000_000_000) return String.format("$%.2fB", value / 1_000_000_000);
        if (value >= 1_000_000) return String.format("$%.2fM", value / 1_000_000);
        if (value >= 1_000) return String.format("$%.1fK", value / 1_000);
        return String.format("$%.2f", value);
    }

    private String formatShards(double value) {
        if (value <= 0) return "0";
        if (value >= 1_000_000) return String.format("%.2fM", value / 1_000_000);
        if (value >= 1_000) return String.format("%.1fK", value / 1_000);
        return String.format("%.1f", value);
    }

    public boolean isDragging() { return dragging; }

    public void startDrag(int mouseX, int mouseY) {
        TomlParser.DisplayConfig display = configManager.getDisplay();
        dragOffsetX = mouseX - display.windowX;
        dragOffsetY = mouseY - display.windowY;
        dragging = true;
    }

    public void updateDrag(int mouseX, int mouseY) {
        if (!dragging) return;
        TomlParser.DisplayConfig display = configManager.getDisplay();
        display.windowX = mouseX - dragOffsetX;
        display.windowY = mouseY - dragOffsetY;
    }

    public void stopDrag() {
        if (!dragging) return;
        dragging = false;
        TomlParser.DisplayConfig display = configManager.getDisplay();
        configManager.saveWindowPosition(display.windowX, display.windowY);
    }

    public int getWindowX() { return configManager.getDisplay().windowX; }
    public int getWindowY() { return configManager.getDisplay().windowY; }
    public int getWindowWidth() { return (int)(WINDOW_WIDTH * Math.max(0.25f, Math.min(2.5f, configManager.getDisplay().overlayScale))); }
    public float getScale() { return Math.max(0.25f, Math.min(2.5f, configManager.getDisplay().overlayScale)); }
    public int getWindowHeight() { return (int)(200 * getScale()); } // approx scaled height

    public boolean isScaling() { return scaling; }

    public void startScale(int mouseX, int mouseY) {
        scaleAnchorX = mouseX;
        scaleAnchorY = mouseY;
        scaleAtStart = getScale();
        scaling = true;
    }

    public void updateScale(int mouseX, int mouseY) {
        if (!scaling) return;
        // Distance from anchor determines scale delta
        int dx = mouseX - scaleAnchorX;
        int dy = mouseY - scaleAnchorY;
        float delta = (dx + dy) / 200.0f;
        float newScale = Math.max(0.25f, Math.min(2.5f, scaleAtStart + delta));
        configManager.getDisplay().overlayScale = newScale;
    }

    public void stopScale() {
        if (!scaling) return;
        scaling = false;
        configManager.saveScale(configManager.getDisplay().overlayScale);
    }
}
