package com.pentracker.client;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

public class ConfigManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("PenTracker");

    private TomlParser.Config config = new TomlParser.Config();
    private long lastReloadTime = 0;
    private ScheduledExecutorService scheduler;

    public void init() {
        ensureDefaultConfig();
        reload();
        startAutoReload();
    }

    public void shutdown() {
        if (scheduler != null && !scheduler.isShutdown()) scheduler.shutdown();
    }

    public void reload() {
        try {
            config = TomlParser.parse(getConfigPath());
            lastReloadTime = System.currentTimeMillis();
            LOGGER.info("[PenTracker] Config loaded: {} prestiges, {} items, prestige_level={}",
                config.prestiges.size(), config.items.size(), config.display.prestigeLevel);
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to load config: {}", e.getMessage());
        }
    }

    /**
     * Saves the prestige level back to the toml file by replacing the prestige_level line.
     * Does a targeted line replacement so all other config (items, prestiges) is preserved.
     */
    public void savePrestigeLevel(int level) {
        config.display.prestigeLevel = level;
        try {
            Path path = getConfigPath();
            String content = Files.readString(path);
            String updated = content.replaceFirst(
                "(?m)(^\\s*prestige_level\\s*=\\s*)\\d+",
                "$1" + level
            );
            Files.writeString(path, updated);
            LOGGER.info("[PenTracker] Saved prestige_level = {}", level);
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to save prestige level: {}", e.getMessage());
        }
    }

    public void saveMode(String mode) {
        config.display.mode = mode;
        try {
            Path path = getConfigPath();
            String content = Files.readString(path);
            if (content.matches("(?s).*mode\\s*=.*")) {
                content = content.replaceFirst("(?m)(^\\s*mode\\s*=\\s*)\"?\\w+\"?", "$1\"" + mode + "\"");
            } else {
                content = content.replaceFirst(
                    "(?m)(^\\s*prestige_level\\s*=\\s*\\d+)",
                    "$1\nmode = \"" + mode + "\""
                );
            }
            Files.writeString(path, content);
            LOGGER.info("[PenTracker] Saved mode = {}", mode);
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to save mode: {}", e.getMessage());
        }
    }

    public void saveVaultCount(int count) {
        config.display.vaultCount = count;
        try {
            Path path = getConfigPath();
            String content = Files.readString(path);
            if (content.contains("vault_count")) {
                content = content.replaceFirst("(?m)(^\\s*vault_count\\s*=\\s*)\\d+", "$1" + count);
            } else {
                content = content.replaceFirst("(?m)(^\\s*mode\\s*=.*)", "$1\nvault_count = " + count);
            }
            Files.writeString(path, content);
            LOGGER.info("[PenTracker] Saved vault_count = {}", count);
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to save vault_count: {}", e.getMessage());
        }
    }

    public void saveWindowPosition(int x, int y) {
        config.display.windowX = x;
        config.display.windowY = y;
        try {
            Path path = getConfigPath();
            String content = Files.readString(path);
            content = content.replaceFirst("(?m)(^\\s*window_x\\s*=\\s*)[\\d]+", "$1" + x);
            content = content.replaceFirst("(?m)(^\\s*window_y\\s*=\\s*)[\\d]+", "$1" + y);
            Files.writeString(path, content);
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to save window position: {}", e.getMessage());
        }
    }

    public void saveScale(float scale) {
        config.display.overlayScale = scale;
        try {
            Path path = getConfigPath();
            String content = Files.readString(path);
            if (content.contains("overlay_scale")) {
                content = content.replaceFirst("(?m)(^\\s*overlay_scale\\s*=\\s*)[\\d.]+", "$1" + scale);
            } else {
                content = content.replaceFirst("(?m)(^\\s*last_vault\\s*=.*)", "$1\noverlay_scale = " + scale);
            }
            Files.writeString(path, content);
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to save overlay_scale: {}", e.getMessage());
        }
    }

    public void saveLastVault(int vault) {
        config.display.lastVault = vault;
        try {
            Path path = getConfigPath();
            String content = Files.readString(path);
            if (content.contains("last_vault")) {
                content = content.replaceFirst("(?m)(^\\s*last_vault\\s*=\\s*)\\d+", "$1" + vault);
            } else {
                content = content.replaceFirst("(?m)(^\\s*vault_count\\s*=.*)", "$1\nlast_vault = " + vault);
            }
            Files.writeString(path, content);
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to save last_vault: {}", e.getMessage());
        }
    }

    /** Saves all display/settings fields to toml in one shot — used by the config screen */
    public void saveSettings(TomlParser.DisplayConfig d) {
        config.display = d;
        try {
            Path path = getConfigPath();
            String content = Files.readString(path);
            content = setOrAdd(content, "window_x",              String.valueOf(d.windowX));
            content = setOrAdd(content, "window_y",              String.valueOf(d.windowY));
            content = setOrAdd(content, "overlay_enabled",        String.valueOf(d.overlayEnabled));
            content = setOrAdd(content, "suppress_shard_balance", String.valueOf(d.suppressShardBalance));
            content = setOrAdd(content, "suppress_bal_response",  String.valueOf(d.suppressBalResponse));
            content = setOrAdd(content, "suppress_key_delivery",  String.valueOf(d.suppressKeyDelivery));
            content = setOrAdd(content, "suppress_fish_sell",     String.valueOf(d.suppressFishSell));
            content = setOrAdd(content, "suppress_key_received",  String.valueOf(d.suppressKeyReceived));
            content = setOrAdd(content, "suppress_key_withdraw",        String.valueOf(d.suppressKeyWithdraw));
            content = setOrAdd(content, "suppress_mining_notifications", String.valueOf(d.suppressMiningNotifications));
            content = setOrAdd(content, "suppress_vault_notifications",  String.valueOf(d.suppressVaultNotifications));
            content = setOrAdd(content, "suppress_vote_popups",          String.valueOf(d.suppressVotePopups));
            content = setOrAdd(content, "suppress_sorry_messages",       String.valueOf(d.suppressSorryMessages));
            content = setOrAdd(content, "keys_lock_enabled",             String.valueOf(d.keysLockEnabled));
            content = setOrAdd(content, "keys_lock_prestige",            String.valueOf(d.keysLockPrestige));
            content = setOrAdd(content, "last_vault",                    String.valueOf(d.lastVault));
            content = setOrAdd(content, "overlay_scale",                 String.valueOf(d.overlayScale));
            content = setOrAdd(content, "vault_nav_cooldown_ms",  String.valueOf(d.vaultNavCooldownMs));
            content = setOrAdd(content, "fish_tax_percent",       String.valueOf(d.fishTaxPercent));
            content = setOrAdd(content, "vault_count",            String.valueOf(d.vaultCount));
            content = setOrAdd(content, "prestige_level",         String.valueOf(d.prestigeLevel));
            Files.writeString(path, content);
            LOGGER.info("[PenTracker] Settings saved");
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to save settings: {}", e.getMessage());
        }
    }

    private String setOrAdd(String content, String key, String value) {
        if (content.contains(key)) {
            return content.replaceFirst("(?m)(^\\s*" + key + "\\s*=\\s*)\\S+", "$1" + value);
        } else {
            // Add after vault_count line or at end of [display] block
            return content.replaceFirst("(?m)(^\\s*vault_count\\s*=\\s*\\S+)", "$1\n" + key + " = " + value);
        }
    }

    private void startAutoReload() {
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "PenTracker-Reload");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(this::reload, 5, 5, TimeUnit.MINUTES);
    }

    private Path getConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("pen_tracker.toml");
    }

    private void ensureDefaultConfig() {
        Path p = getConfigPath();
        if (!Files.exists(p)) {
            try {
                Files.writeString(p, generateDefaultConfig());
                LOGGER.info("[PenTracker] Created default config at {}", p);
            } catch (Exception e) {
                LOGGER.error("[PenTracker] Could not create default config: {}", e.getMessage());
            }
        }
    }

    private String generateDefaultConfig() {
        return "# ============================================================\n"
             + "#  PEN TRACKER - Config File\n"
             + "#  Location: .minecraft/config/pen_tracker.toml\n"
             + "#\n"
             + "#  - Reload happens automatically every 5 minutes\n"
             + "#  - Press the reload keybind (default: R) to force reload\n"
             + "#  - Items NOT listed here are completely ignored by the mod\n"
             + "#  - \"base_shards\" is optional — omit if item gives no shards\n"
             + "# ============================================================\n\n"
             + "[display]\n"
             + "window_x = 380\n"
             + "window_y = 10\n"
             + "prestige_level = 0\n"
             + "mode = \"prestige\"\n"
             + "vault_count = 11\n"
               + "[[prestige]]\nlevel = 0\nmoney_bonus_percent = 0\nshard_multiplier = 1.0\nmoney_requirement = 0\nshard_requirement = 0\n\n"
             + "[[prestige]]\nlevel = 1\nmoney_bonus_percent = 7\nshard_multiplier = 1.0\nmoney_requirement = 18500000\nshard_requirement = 250\n\n"
             + "[[prestige]]\nlevel = 2\nmoney_bonus_percent = 9\nshard_multiplier = 1.0\nmoney_requirement = 18700000\nshard_requirement = 500\n\n"
             + "[[prestige]]\nlevel = 3\nmoney_bonus_percent = 11\nshard_multiplier = 1.0\nmoney_requirement = 19100000\nshard_requirement = 650\n\n"
             + "[[prestige]]\nlevel = 4\nmoney_bonus_percent = 13\nshard_multiplier = 1.0\nmoney_requirement = 19300000\nshard_requirement = 800\n\n"
             + "[[prestige]]\nlevel = 5\nmoney_bonus_percent = 15\nshard_multiplier = 1.0\nmoney_requirement = 19500000\nshard_requirement = 1000\n\n"
             + "[[prestige]]\nlevel = 6\nmoney_bonus_percent = 17\nshard_multiplier = 1.0\nmoney_requirement = 19800000\nshard_requirement = 1250\n\n"
             + "[[prestige]]\nlevel = 7\nmoney_bonus_percent = 19\nshard_multiplier = 1.0\nmoney_requirement = 20000000\nshard_requirement = 1500\n\n"
             + "[[prestige]]\nlevel = 8\nmoney_bonus_percent = 21\nshard_multiplier = 1.0\nmoney_requirement = 20500000\nshard_requirement = 1700\n\n"
             + "[[prestige]]\nlevel = 9\nmoney_bonus_percent = 23\nshard_multiplier = 1.0\nmoney_requirement = 21000000\nshard_requirement = 1900\n\n"
             + "[[prestige]]\nlevel = 10\nmoney_bonus_percent = 25\nshard_multiplier = 1.0\nmoney_requirement = 21500000\nshard_requirement = 2500\n\n"
             + "[[prestige]]\nlevel = 11\nmoney_bonus_percent = 27\nshard_multiplier = 1.0\nmoney_requirement = 22500000\nshard_requirement = 2800\n\n"
             + "[[prestige]]\nlevel = 12\nmoney_bonus_percent = 29\nshard_multiplier = 1.0\nmoney_requirement = 23500000\nshard_requirement = 3000\n\n"
             + "[[prestige]]\nlevel = 13\nmoney_bonus_percent = 31\nshard_multiplier = 1.0\nmoney_requirement = 24500000\nshard_requirement = 3200\n\n"
             + "[[prestige]]\nlevel = 14\nmoney_bonus_percent = 33\nshard_multiplier = 1.0\nmoney_requirement = 25500000\nshard_requirement = 3400\n\n"
             + "[[prestige]]\nlevel = 15\nmoney_bonus_percent = 35\nshard_multiplier = 1.0\nmoney_requirement = 26500000\nshard_requirement = 3600\n\n"
             + "[[prestige]]\nlevel = 16\nmoney_bonus_percent = 37\nshard_multiplier = 1.0\nmoney_requirement = 27500000\nshard_requirement = 3800\n\n"
             + "[[prestige]]\nlevel = 17\nmoney_bonus_percent = 39\nshard_multiplier = 1.0\nmoney_requirement = 29000000\nshard_requirement = 4000\n\n"
             + "[[prestige]]\nlevel = 18\nmoney_bonus_percent = 41\nshard_multiplier = 1.0\nmoney_requirement = 30000000\nshard_requirement = 4200\n\n"
             + "[[prestige]]\nlevel = 19\nmoney_bonus_percent = 43\nshard_multiplier = 1.0\nmoney_requirement = 31000000\nshard_requirement = 4400\n\n"
             + "[[prestige]]\nlevel = 20\nmoney_bonus_percent = 45\nshard_multiplier = 1.0\nmoney_requirement = 32000000\nshard_requirement = 4600\n\n"
             + "[[prestige]]\nlevel = 21\nmoney_bonus_percent = 47\nshard_multiplier = 1.0\nmoney_requirement = 33000000\nshard_requirement = 4800\n\n"
             + "[[prestige]]\nlevel = 22\nmoney_bonus_percent = 49\nshard_multiplier = 1.0\nmoney_requirement = 34000000\nshard_requirement = 5000\n\n"
             + "[[prestige]]\nlevel = 23\nmoney_bonus_percent = 51\nshard_multiplier = 1.0\nmoney_requirement = 35000000\nshard_requirement = 5200\n\n"
             + "[[prestige]]\nlevel = 24\nmoney_bonus_percent = 53\nshard_multiplier = 1.0\nmoney_requirement = 37000000\nshard_requirement = 5200\n\n"
             + "[[prestige]]\nlevel = 25\nmoney_bonus_percent = 55\nshard_multiplier = 1.0\nmoney_requirement = 38000000\nshard_requirement = 5200\n\n"
             + "[[prestige]]\nlevel = 26\nmoney_bonus_percent = 60\nshard_multiplier = 1.0\nmoney_requirement = 45000000\nshard_requirement = 6000\n\n"
             + "[[prestige]]\nlevel = 27\nmoney_bonus_percent = 62\nshard_multiplier = 1.15\nmoney_requirement = 140000000\nshard_requirement = 14000\n\n"
             + "[[prestige]]\nlevel = 28\nmoney_bonus_percent = 64\nshard_multiplier = 1.15\nmoney_requirement = 155000000\nshard_requirement = 16000\n\n"
             + "[[prestige]]\nlevel = 29\nmoney_bonus_percent = 66\nshard_multiplier = 1.15\nmoney_requirement = 165000000\nshard_requirement = 19000\n\n"
             + "[[prestige]]\nlevel = 30\nmoney_bonus_percent = 68\nshard_multiplier = 1.15\nmoney_requirement = 185000000\nshard_requirement = 22000\n\n"
             + "[[prestige]]\nlevel = 31\nmoney_bonus_percent = 70\nshard_multiplier = 1.15\nmoney_requirement = 360000000\nshard_requirement = 25000\n\n"
             + "[[prestige]]\nlevel = 32\nmoney_bonus_percent = 72\nshard_multiplier = 1.15\nmoney_requirement = 370000000\nshard_requirement = 29000\n\n"
             + "[[prestige]]\nlevel = 33\nmoney_bonus_percent = 74\nshard_multiplier = 1.15\nmoney_requirement = 415000000\nshard_requirement = 33000\n\n"
             + "[[prestige]]\nlevel = 34\nmoney_bonus_percent = 76\nshard_multiplier = 1.15\nmoney_requirement = 460000000\nshard_requirement = 38000\n\n"
             + "[[prestige]]\nlevel = 35\nmoney_bonus_percent = 78\nshard_multiplier = 1.3\nmoney_requirement = 460000000\nshard_requirement = 44000\n\n"
             + "[[prestige]]\nlevel = 36\nmoney_bonus_percent = 80\nshard_multiplier = 1.3\nmoney_requirement = 470000000\nshard_requirement = 50000\n\n"
             + "[[prestige]]\nlevel = 37\nmoney_bonus_percent = 82\nshard_multiplier = 1.3\nmoney_requirement = 555000000\nshard_requirement = 58000\n\n"
             + "[[prestige]]\nlevel = 38\nmoney_bonus_percent = 84\nshard_multiplier = 1.3\nmoney_requirement = 640000000\nshard_requirement = 66000\n\n"
             + "[[prestige]]\nlevel = 39\nmoney_bonus_percent = 86\nshard_multiplier = 1.3\nmoney_requirement = 640000000\nshard_requirement = 76000\n\n"
             + "[[prestige]]\nlevel = 40\nmoney_bonus_percent = 88\nshard_multiplier = 1.5\nmoney_requirement = 900000000\nshard_requirement = 171000\n\n"
             + "[[prestige]]\nlevel = 41\nmoney_bonus_percent = 90\nshard_multiplier = 1.5\nmoney_requirement = 3700000000\nshard_requirement = 199000\n\n"
             + "[[prestige]]\nlevel = 42\nmoney_bonus_percent = 92\nshard_multiplier = 1.75\nmoney_requirement = 4250000000\nshard_requirement = 228000\n\n"
             + "[[prestige]]\nlevel = 43\nmoney_bonus_percent = 94\nshard_multiplier = 1.75\nmoney_requirement = 4850000000\nshard_requirement = 262000\n\n"
             + "[[prestige]]\nlevel = 44\nmoney_bonus_percent = 96\nshard_multiplier = 1.75\nmoney_requirement = 5600000000\nshard_requirement = 301000\n\n"
             + "[[prestige]]\nlevel = 45\nmoney_bonus_percent = 98\nshard_multiplier = 2.0\nmoney_requirement = 8050000000\nshard_requirement = 433000\n\n"
             + "[[prestige]]\nlevel = 46\nmoney_bonus_percent = 100\nshard_multiplier = 2.0\nmoney_requirement = 9250000000\nshard_requirement = 498000\n\n"
             + "[[prestige]]\nlevel = 47\nmoney_bonus_percent = 102\nshard_multiplier = 2.0\nmoney_requirement = 10650000000\nshard_requirement = 572000\n\n"
             + "[[prestige]]\nlevel = 48\nmoney_bonus_percent = 104\nshard_multiplier = 2.0\nmoney_requirement = 12250000000\nshard_requirement = 657000\n\n"
             + "[[prestige]]\nlevel = 49\nmoney_bonus_percent = 106\nshard_multiplier = 2.0\nmoney_requirement = 14050000000\nshard_requirement = 755000\n\n"
             + "[[prestige]]\nlevel = 50\nmoney_bonus_percent = 110\nshard_multiplier = 2.0\nmoney_requirement = 16200000000\nshard_requirement = 869000\n\n"
             + "[[items]]\nid = \"minecraft:iron_ingot\"\nlabel = \"Iron Ingot\"\nbase_money = 6.00\n\n"
             + "[[items]]\nid = \"minecraft:gold_ingot\"\nlabel = \"Gold Ingot\"\nbase_money = 5.00\n\n"
             + "[[items]]\nid = \"minecraft:coal\"\nlabel = \"Coal\"\nbase_money = 2.00\n\n"
             + "[[items]]\nid = \"minecraft:diamond\"\nlabel = \"Diamond\"\nbase_money = 75.00\n\n"
             + "[[items]]\nid = \"minecraft:redstone\"\nlabel = \"Redstone Dust\"\nbase_money = 3.00\n\n"
             + "[[items]]\nid = \"minecraft:emerald\"\nlabel = \"Emerald\"\nbase_money = 30.00\n\n"
             + "[[items]]\nid = \"minecraft:lapis_lazuli\"\nlabel = \"Lapis Lazuli\"\nbase_money = 4.00\n\n"
             + "[[items]]\nid = \"minecraft:netherite_scrap\"\nlabel = \"Netherite Scrap\"\nbase_money = 250.00\n\n"
             + "[[items]]\nid = \"minecraft:netherite_ingot\"\nlabel = \"Netherite Ingot\"\nbase_money = 1500.00\n\n"
             + "[[items]]\nid = \"minecraft:coal_block\"\nlabel = \"Block of Coal\"\nbase_money = 18.00\n\n"
             + "[[items]]\nid = \"minecraft:iron_block\"\nlabel = \"Block of Iron\"\nbase_money = 54.00\n\n"
             + "[[items]]\nid = \"minecraft:diamond_block\"\nlabel = \"Block of Diamond\"\nbase_money = 675.00\n\n"
             + "[[items]]\nid = \"minecraft:emerald_block\"\nlabel = \"Block of Emerald\"\nbase_money = 270.00\n\n"
             + "[[items]]\nid = \"minecraft:lapis_block\"\nlabel = \"Block of Lapis Lazuli\"\nbase_money = 36.00\n\n"
             + "[[items]]\nid = \"minecraft:gold_block\"\nlabel = \"Block of Gold\"\nbase_money = 135.00\n\n"
             + "[[items]]\nid = \"minecraft:nether_brick\"\nlabel = \"Nether Brick\"\nbase_money = 2.00\n\n"
             + "[[items]]\nid = \"minecraft:netherite_block\"\nlabel = \"Block of Netherite\"\nbase_money = 13500.00\n\n";
    }

    public TomlParser.PrestigeConfig getPrestige(int level) {
        for (TomlParser.PrestigeConfig p : config.prestiges)
            if (p.level == level) return p;
        TomlParser.PrestigeConfig fallback = new TomlParser.PrestigeConfig();
        fallback.moneyBonusPercent = 0;
        fallback.shardMultiplier = 1.0;
        return fallback;
    }

    public List<TomlParser.ItemConfig> getItems() { return config.items; }

    public Optional<TomlParser.ItemConfig> findItem(String minecraftId, String displayName) {
        if (displayName != null && !displayName.isEmpty())
            for (TomlParser.ItemConfig item : config.items)
                if (item.id.equalsIgnoreCase(displayName)) return Optional.of(item);
        for (TomlParser.ItemConfig item : config.items)
            if (item.id.equalsIgnoreCase(minecraftId)) return Optional.of(item);
        return Optional.empty();
    }

    public int getMaxPrestige() {
        return config.prestiges.stream().mapToInt(p -> p.level).max().orElse(50);
    }

    public long getLastReloadTime() { return lastReloadTime; }
    public TomlParser.DisplayConfig getDisplay() { return config.display; }
}
