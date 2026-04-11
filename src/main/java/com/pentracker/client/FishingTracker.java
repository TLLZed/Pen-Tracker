package com.pentracker.client;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class FishingTracker {

    private static final Logger LOGGER = LoggerFactory.getLogger("PenTracker");
    // "Delivering 1x Basic Key into your /key menu."
    private static final Pattern KEY_DELIVER = Pattern.compile(
        "Delivering (\\d+)x (.+?) Keys? into your /key menu"
    );
    // "Withdrew 1x Common Key."
    private static final Pattern KEY_WITHDRAW = Pattern.compile(
        "Withdrew (\\d+)x (.+?) Keys?"
    );
    private static final String KEY_FISH_CATCH_SOURCE = "fishsellplugin:fish_catch_source";
    private static final String KEY_FISH_OWNER_UUID   = "fishsellplugin:fish_owner_uuid";

    // Keys earned this session (drops only, not menu balance)
    private int basicKeys    = 0;
    private int commonKeys   = 0;
    private int uncommonKeys = 0;
    private int rareKeys     = 0;
    private int epicKeys     = 0;
    private int legendaryKeys = 0;

    // Key menu balances (read from /key GUI, updated by withdraw/deposit)
    private int menuBasic     = -1; // -1 = unknown
    private int menuCommon    = -1;
    private int menuUncommon  = -1;
    private int menuRare      = -1;
    private int menuEpic      = -1;
    private int menuLegendary = -1;
    private boolean menuEverRead = false;

    private static final java.io.File KEY_CACHE_FILE = new java.io.File(
        net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().toFile(),
        "pen_tracker_keys.dat"
    );

    private void saveKeyMenu() {
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(new java.io.FileOutputStream(KEY_CACHE_FILE))) {
            out.writeInt(menuBasic);
            out.writeInt(menuCommon);
            out.writeInt(menuUncommon);
            out.writeInt(menuRare);
            out.writeInt(menuEpic);
            out.writeInt(menuLegendary);
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to save key menu cache: {}", e.getMessage());
        }
    }

    private void loadKeyMenu() {
        if (!KEY_CACHE_FILE.exists()) return;
        try (java.io.DataInputStream in = new java.io.DataInputStream(new java.io.FileInputStream(KEY_CACHE_FILE))) {
            menuBasic     = in.readInt();
            menuCommon    = in.readInt();
            menuUncommon  = in.readInt();
            menuRare      = in.readInt();
            menuEpic      = in.readInt();
            menuLegendary = in.readInt();
            menuEverRead  = true;
            LOGGER.info("[PenTracker] Loaded key menu cache: B{}C{}U{}R{}E{}L{}", menuBasic, menuCommon, menuUncommon, menuRare, menuEpic, menuLegendary);
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to load key menu cache: {}", e.getMessage());
        }
    }

    private boolean listenersRegistered = false;

    public void init() {
        loadKeyMenu();
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            String text = message.getString();
            ConfigManager cm = PenTrackerClient.getConfigManager();
            if (text.contains("Delivering") && text.contains("key menu")) {
                handleKeyChange(text, true);
                return cm == null || !cm.getDisplay().suppressKeyDelivery;
            } else if (text.startsWith("Withdrew") && text.contains("Key")) {
                handleKeyChange(text, false);
                return cm == null || !cm.getDisplay().suppressKeyWithdraw;
            } else if (text.contains("Crates") && text.contains("recieved") && text.contains("Key")) {
                return cm == null || !cm.getDisplay().suppressKeyReceived;
            } else if (text.contains("You found a") && text.contains("Key")) {
                handleMiningKeyFound(text);
                return cm == null || !cm.getDisplay().suppressKeyReceived;
            }
            return true;
        });
        listenersRegistered = true;
    }

    // "Mining > You found a Rare Crate Key!"
    private static final Pattern MINING_KEY_PATTERN = Pattern.compile(
        "You found a (.+?) (?:Crate )?Keys?"
    );

    private void handleMiningKeyFound(String text) {
        Matcher m = MINING_KEY_PATTERN.matcher(text);
        if (!m.find()) return;
        String type = m.group(1).toLowerCase().trim();
        switch (type) {
            case "basic"      -> basicKeys++;
            case "common"     -> commonKeys++;
            case "uncommon"   -> uncommonKeys++;
            case "rare"       -> rareKeys++;
            case "epic"       -> epicKeys++;
            case "legendary"  -> legendaryKeys++;
            default -> LOGGER.info("[PenTracker] Unknown mining key type: '{}'", type);
        }
        LOGGER.info("[PenTracker] Mining key found: {}", type);
    }

    private void handleKeyChange(String text, boolean deposit) {
        Pattern p = deposit ? KEY_DELIVER : KEY_WITHDRAW;
        Matcher m = p.matcher(text);
        if (!m.find()) return;

        int count = Integer.parseInt(m.group(1));
        String type = m.group(2).toLowerCase().trim();

        if (deposit) {
            // Track session drops
            switch (type) {
                case "basic"      -> basicKeys     += count;
                case "common"     -> commonKeys    += count;
                case "uncommon"   -> uncommonKeys  += count;
                case "rare"       -> rareKeys      += count;
                case "epic"       -> epicKeys      += count;
                case "legendary"  -> legendaryKeys += count;
                case "vote"       -> {} // vote crate keys — tracked separately
                default -> LOGGER.info("[PenTracker] Unknown key type: '{}'", type);
            }
            // Also update menu balance if we have a baseline
            if (menuEverRead) {
                switch (type) {
                    case "basic"      -> menuBasic     = Math.max(0, menuBasic     + count);
                    case "common"     -> menuCommon    = Math.max(0, menuCommon    + count);
                    case "uncommon"   -> menuUncommon  = Math.max(0, menuUncommon  + count);
                    case "rare"       -> menuRare      = Math.max(0, menuRare      + count);
                    case "epic"       -> menuEpic      = Math.max(0, menuEpic      + count);
                    case "legendary"  -> menuLegendary = Math.max(0, menuLegendary + count);
                }
                saveKeyMenu();
            }
        } else {
            // Withdrawal — always update menu balance (key menu must be open for this to fire)
            lastWithdrawMs = System.currentTimeMillis();
            switch (type) {
                case "basic"      -> menuBasic     = Math.max(0, menuBasic     - count);
                case "common"     -> menuCommon    = Math.max(0, menuCommon    - count);
                case "uncommon"   -> menuUncommon  = Math.max(0, menuUncommon  - count);
                case "rare"       -> menuRare      = Math.max(0, menuRare      - count);
                case "epic"       -> menuEpic      = Math.max(0, menuEpic      - count);
                case "legendary"  -> menuLegendary = Math.max(0, menuLegendary - count);
                case "vote"       -> {} // vote crate keys — ignored
                default -> LOGGER.info("[PenTracker] Unknown key type: '{}'", type);
            }
            menuEverRead = true;
            saveKeyMenu();
        }
        LOGGER.info("[PenTracker] Key {}: {} x{}", deposit ? "deposit" : "withdraw", type, count);
    }

    /**
     * Called by VaultCacheInterceptor when "Your Keys" GUI is opened.
     * Reads key counts from item stack sizes by display name.
     */
    private long lastKeyMenuReadMs = 0;
    private long lastWithdrawMs = 0;
    private static final long KEY_MENU_DEBOUNCE_MS = 500;
    private static final long POST_WITHDRAW_IGNORE_MS = 1500;

    public void setKeyMenuContents(java.util.List<net.minecraft.world.item.ItemStack> items) {
        long now = System.currentTimeMillis();
        if (now - lastKeyMenuReadMs < KEY_MENU_DEBOUNCE_MS) return;
        if (now - lastWithdrawMs < POST_WITHDRAW_IGNORE_MS) return;
        lastKeyMenuReadMs = now;
        menuBasic = 0; menuCommon = 0; menuUncommon = 0;
        menuRare = 0; menuEpic = 0; menuLegendary = 0;
        for (net.minecraft.world.item.ItemStack stack : items) {
            if (stack.isEmpty()) continue;
            String name = stack.getHoverName().getString().toLowerCase().trim();
            int count = stack.getCount();
            // Use exact matching — order matters, check longer names first
            if      (name.equals("legendary key") || name.equals("legendary keys")) menuLegendary += count;
            else if (name.equals("uncommon key")  || name.equals("uncommon keys"))  menuUncommon  += count;
            else if (name.equals("common key")    || name.equals("common keys"))    menuCommon    += count;
            else if (name.equals("basic key")     || name.equals("basic keys"))     menuBasic     += count;
            else if (name.equals("rare key")      || name.equals("rare keys"))      menuRare      += count;
            else if (name.equals("epic key")      || name.equals("epic keys"))      menuEpic      += count;
        }
        menuEverRead = true;
        saveKeyMenu();
        LOGGER.info("[PenTracker] Key menu read: B{}C{}U{}R{}E{}L{}", menuBasic, menuCommon, menuUncommon, menuRare, menuEpic, menuLegendary);
    }

    public boolean hasMenuData()       { return menuEverRead; }
    public int getMenuBasic()          { return menuBasic; }
    public int getMenuCommon()         { return menuCommon; }
    public int getMenuUncommon()       { return menuUncommon; }
    public int getMenuRare()           { return menuRare; }
    public int getMenuEpic()           { return menuEpic; }
    public int getMenuLegendary()      { return menuLegendary; }

    public static class FishScanResult {
        public int fishCount;
        public int unsellableCount;
        public double totalSellValue;
        public boolean hasWrongOwner;
        public boolean hasWrongPrestige;
    }

    private static String getExpectedCatchSource(int prestigeLevel) {
        if (prestigeLevel >= 40) return "p40_taxed";
        if (prestigeLevel >= 30) return "p30_taxed";
        if (prestigeLevel >= 10) return "p10_taxed";
        return "p0_taxed";
    }

    public FishScanResult scanInventory(int prestigeLevel, String playerUuid) {
        Minecraft client = Minecraft.getInstance();
        FishScanResult result = new FishScanResult();
        if (client.player == null) return result;

        String expectedSource = getExpectedCatchSource(prestigeLevel);

        for (int i = 0; i < client.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = client.player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            if (!PdcHelper.hasKey(stack, KEY_FISH_CATCH_SOURCE)) continue;

            result.fishCount += stack.getCount();

            String catchSource = PdcHelper.getString(stack, KEY_FISH_CATCH_SOURCE);
            boolean sellable = catchSource != null && catchSource.equalsIgnoreCase(expectedSource);

            if (!sellable) {
                result.unsellableCount += stack.getCount();
                result.hasWrongPrestige = true;
            } else {
                String customItem = PdcHelper.getString(stack, "infinitefishing:customitem");
                String sizeStr    = PdcHelper.getString(stack, "infinitefishing:size");
                String weightStr  = PdcHelper.getString(stack, "infinitefishing:weight");
                try {
                    double size   = sizeStr   != null ? Double.parseDouble(sizeStr)   : 1.0;
                    double weight = weightStr != null ? Double.parseDouble(weightStr) : 1.0;
                    result.totalSellValue += FishValueCalculator.calculateFishValue(
                        customItem != null ? customItem : "default", size, weight, prestigeLevel
                    ) * stack.getCount();
                } catch (NumberFormatException ignored) {}
            }

            if (playerUuid != null) {
                String owner = PdcHelper.getString(stack, KEY_FISH_OWNER_UUID);
                if (owner != null && !owner.equalsIgnoreCase(playerUuid)) {
                    result.hasWrongOwner = true;
                }
            }
        }
        return result;
    }

    public void clear() {
        basicKeys = 0; commonKeys = 0; uncommonKeys = 0;
        rareKeys = 0; epicKeys = 0; legendaryKeys = 0;
        LOGGER.info("[PenTracker] FishingTracker cleared.");
    }

    public int getBasicKeys()     { return basicKeys; }
    public int getCommonKeys()    { return commonKeys; }
    public int getUncommonKeys()  { return uncommonKeys; }
    public int getRareKeys()      { return rareKeys; }
    public int getEpicKeys()      { return epicKeys; }
    public int getLegendaryKeys() { return legendaryKeys; }
    public boolean hasData()      { return basicKeys + commonKeys + uncommonKeys + rareKeys + epicKeys + legendaryKeys > 0; }
}
