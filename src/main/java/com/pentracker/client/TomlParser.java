package com.pentracker.client;

import java.nio.file.*;
import java.util.*;

public class TomlParser {

    public static class ItemConfig {
        public String id;
        public String label;
        public double baseMoney;
        public double baseShards;
    }

    public static class PrestigeConfig {
        public int level;
        public double moneyBonusPercent;
        public double shardMultiplier;
        public double moneyRequirement = 0;
        public double shardRequirement = 0;
    }

    public static class DisplayConfig {
        public int windowX = 380;
        public int windowY = 10;
        public int prestigeLevel = 0;
        public String mode = "prestige";
        public int vaultCount = 11;
        // Display
        public boolean overlayEnabled = true;
        // Message suppression
        public boolean suppressShardBalance = true;
        public boolean suppressBalResponse = true;
        public boolean suppressKeyDelivery = false;
        public boolean suppressFishSell = false;
        public boolean suppressKeyReceived = false;
        public boolean suppressKeyWithdraw = false;
        public boolean suppressMiningNotifications = false;
        public boolean suppressVaultNotifications = false;
        public boolean suppressVotePopups = false;
        public boolean suppressSorryMessages = false;
        public boolean keysLockEnabled = false;
        public int keysLockPrestige = 1;
        public int lastVault = 1;
        public float overlayScale = 1.0f;
        // Vault
        public int vaultNavCooldownMs = 1000;
        // Fishing
        public double fishTaxPercent = 13.0;
    }

    public static class Config {
        public List<PrestigeConfig> prestiges = new ArrayList<>();
        public List<ItemConfig> items = new ArrayList<>();
        public DisplayConfig display = new DisplayConfig();
    }

    public static Config parse(Path path) throws Exception {
        Config config = new Config();
        List<String> lines = Files.readAllLines(path);

        String currentSection = null;
        String currentTable = null;
        PrestigeConfig currentPrestige = null;
        ItemConfig currentItem = null;

        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;

            if (line.startsWith("[[")) {
                if (currentPrestige != null) { config.prestiges.add(currentPrestige); currentPrestige = null; }
                if (currentItem != null) { config.items.add(currentItem); currentItem = null; }
                currentSection = null;
                String tableName = line.replaceAll("\\[\\[|\\]\\]", "").trim();
                currentTable = tableName;
                if (tableName.equals("prestige")) currentPrestige = new PrestigeConfig();
                else if (tableName.equals("items")) currentItem = new ItemConfig();
                continue;
            }

            if (line.startsWith("[") && !line.startsWith("[[")) {
                if (currentPrestige != null) { config.prestiges.add(currentPrestige); currentPrestige = null; }
                if (currentItem != null) { config.items.add(currentItem); currentItem = null; }
                currentTable = null;
                currentSection = line.replaceAll("\\[|\\]", "").trim();
                continue;
            }

            if (!line.contains("=")) continue;
            int eq = line.indexOf('=');
            String key = line.substring(0, eq).trim();
            String value = line.substring(eq + 1).trim();
            int ci = value.indexOf('#');
            if (ci > 0) value = value.substring(0, ci).trim();
            String strValue = value.replaceAll("^\"|\"$", "");

            if ("display".equals(currentSection)) {
                switch (key) {
                    case "window_x"       -> config.display.windowX       = parseInt(value);
                    case "window_y"       -> config.display.windowY       = parseInt(value);
                    case "prestige_level" -> config.display.prestigeLevel = parseInt(value);
                    case "mode"                    -> config.display.mode                 = strValue;
                    case "vault_count"             -> config.display.vaultCount            = parseInt(value);
                    case "overlay_enabled"         -> config.display.overlayEnabled        = parseBool(value);
                    case "suppress_shard_balance"  -> config.display.suppressShardBalance  = parseBool(value);
                    case "suppress_bal_response"   -> config.display.suppressBalResponse   = parseBool(value);
                    case "suppress_key_delivery"   -> config.display.suppressKeyDelivery   = parseBool(value);
                    case "suppress_fish_sell"      -> config.display.suppressFishSell      = parseBool(value);
                    case "suppress_key_received"   -> config.display.suppressKeyReceived   = parseBool(value);
                    case "suppress_key_withdraw"         -> config.display.suppressKeyWithdraw         = parseBool(value);
                    case "suppress_mining_notifications" -> config.display.suppressMiningNotifications = parseBool(value);
                    case "suppress_vault_notifications"  -> config.display.suppressVaultNotifications  = parseBool(value);
                    case "suppress_vote_popups"          -> config.display.suppressVotePopups          = parseBool(value);
                    case "suppress_sorry_messages"       -> config.display.suppressSorryMessages       = parseBool(value);
                    case "keys_lock_enabled"             -> config.display.keysLockEnabled             = parseBool(value);
                    case "keys_lock_prestige"            -> config.display.keysLockPrestige            = (int) parseDouble(value);
                    case "last_vault"                    -> config.display.lastVault                    = parseInt(value);
                    case "overlay_scale"                 -> config.display.overlayScale                 = (float) parseDouble(value);
                    case "vault_nav_cooldown_ms"   -> config.display.vaultNavCooldownMs    = parseInt(value);
                    case "fish_tax_percent"        -> config.display.fishTaxPercent        = parseDouble(value);
                }
            } else if (currentPrestige != null) {
                switch (key) {
                    case "level"               -> currentPrestige.level              = parseInt(value);
                    case "money_bonus_percent" -> currentPrestige.moneyBonusPercent  = parseDouble(value);
                    case "shard_multiplier"    -> currentPrestige.shardMultiplier    = parseDouble(value);
                    case "money_requirement"   -> currentPrestige.moneyRequirement   = parseDouble(value);
                    case "shard_requirement"   -> currentPrestige.shardRequirement   = parseDouble(value);
                }
            } else if (currentItem != null) {
                switch (key) {
                    case "id"          -> currentItem.id         = strValue;
                    case "label"       -> currentItem.label      = strValue;
                    case "base_money"  -> currentItem.baseMoney  = parseDouble(value);
                    case "base_shards" -> currentItem.baseShards = parseDouble(value);
                }
            }
        }

        if (currentPrestige != null) config.prestiges.add(currentPrestige);
        if (currentItem != null) config.items.add(currentItem);

        return config;
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }

    private static double parseDouble(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return 0.0; }
    }

    private static boolean parseBool(String s) {
        return "true".equalsIgnoreCase(s.trim());
    }
}
