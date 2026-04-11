package com.pentracker.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyMapping.Category;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

public class PenTrackerClient implements ClientModInitializer {

    private static PenTrackerClient INSTANCE;
    private ConfigManager configManager;

    public static ConfigManager getConfigManager() {
        return INSTANCE != null ? INSTANCE.configManager : null;
    }
    private InventoryScanner scanner;
    private TrackerOverlay overlay;
    private PrestigeTracker prestigeTracker;
    private ShardTracker shardTracker;
    private MoneyTracker moneyTracker;
    private BalancePoller balancePoller;
    private FishingTracker fishingTracker;
    private CookieScanner cookieScanner;
    private VaultNavigator vaultNavigator;
    private VaultCache vaultCache;
    private VoteOpener voteOpener;

    private KeyMapping toggleKey;
    private KeyMapping reloadKey;
    private KeyMapping vaultBrowserKey;
    private KeyMapping minetopKey;
    private KeyMapping ahSellKey;
    private KeyMapping dKey;
    private KeyMapping condenseKey;
    private KeyMapping armKey;
    private KeyMapping prestigeKey;
    private KeyMapping bakeKey;

    public static TrackerOverlay getOverlay()    { return INSTANCE != null ? INSTANCE.overlay : null; }
    public static KeyMapping getToggleKey()      { return INSTANCE != null ? INSTANCE.toggleKey : null; }
    public static KeyMapping getReloadKey()      { return INSTANCE != null ? INSTANCE.reloadKey : null; }
    public static KeyMapping getVaultBrowserKey(){ return INSTANCE != null ? INSTANCE.vaultBrowserKey : null; }
    public static KeyMapping getMinetopKey()     { return INSTANCE != null ? INSTANCE.minetopKey : null; }
    public static KeyMapping getAhSellKey()      { return INSTANCE != null ? INSTANCE.ahSellKey : null; }
    public static KeyMapping getDKey()           { return INSTANCE != null ? INSTANCE.dKey : null; }
    public static KeyMapping getCondenseKey()    { return INSTANCE != null ? INSTANCE.condenseKey : null; }
    public static KeyMapping getArmKey()         { return INSTANCE != null ? INSTANCE.armKey : null; }
    public static KeyMapping getPrestigeKey()    { return INSTANCE != null ? INSTANCE.prestigeKey : null; }
    public static KeyMapping getBakeKey()        { return INSTANCE != null ? INSTANCE.bakeKey : null; }

    @Override
    public void onInitializeClient() {
        INSTANCE = this;
        configManager = new ConfigManager();
        scanner = new InventoryScanner(configManager);
        prestigeTracker = new PrestigeTracker(configManager);
        shardTracker = new ShardTracker();
        moneyTracker = new MoneyTracker();
        balancePoller = new BalancePoller(moneyTracker);
        fishingTracker = new FishingTracker();
        cookieScanner = new CookieScanner();
        vaultNavigator = new VaultNavigator();
        vaultCache = new VaultCache();
        voteOpener = new VoteOpener();
        overlay = new TrackerOverlay(configManager, scanner, prestigeTracker,
            shardTracker, moneyTracker, balancePoller, fishingTracker, cookieScanner);

        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pen_tracker.toggle",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            Category.MISC
        ));

        reloadKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pen_tracker.reload",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            Category.MISC
        ));

        vaultBrowserKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pen_tracker.vault_browser",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            Category.MISC
        ));

        minetopKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pen_tracker.minetop",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            Category.MISC
        ));

        ahSellKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pen_tracker.ah_sell",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            Category.MISC
        ));

        dKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pen_tracker.d",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            Category.MISC
        ));

        condenseKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pen_tracker.condense",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            Category.MISC
        ));

        armKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pen_tracker.arm",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            Category.MISC
        ));

        prestigeKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pen_tracker.prestige",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            Category.MISC
        ));

        bakeKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pen_tracker.bake",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            Category.MISC
        ));

        configManager.init();
        vaultCache.init();
        VaultCacheInterceptor.init(vaultCache, fishingTracker);
        vaultNavigator.init(vaultCache, configManager);
        new AfkManager(moneyTracker, shardTracker, fishingTracker, balancePoller).init();
        voteOpener.init();

        // Suppress mining notifications
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            String text = message.getString();
            if (text.startsWith("Mining") && (text.contains("»") || text.contains(">"))) {
                ConfigManager cm = configManager;
                if (cm.getDisplay().suppressMiningNotifications) return false;
            }
            if (text.startsWith("Vaults") && (text.contains("opened!") || text.contains("closed!"))) {
                ConfigManager cm = configManager;
                if (cm.getDisplay().suppressVaultNotifications) return false;
            }
            if (text.startsWith("Vote") || text.contains("[Vote]") || text.contains("has voted") || text.contains("vote for the server")) {
                ConfigManager cm = configManager;
                if (cm.getDisplay().suppressVotePopups) return false;
            }
            // Suppress server "Sorry, you can't do X here" restriction messages
            if ((text.contains("Sorry") && (text.contains("can't break") || text.contains("can't place")
                || text.contains("can't open") || text.contains("cannot be") || text.contains("can't do")))
                || text.startsWith("Hey! Sorry")) {
                ConfigManager cm = configManager;
                if (cm.getDisplay().suppressSorryMessages) return false;
            }
            // Suspend polling during active trades so commands don't abort them
            if (text.contains("You have started a trade with")) {
AfkManager.setTradeSuspended(true);
            } else if (text.contains("Trade") && (text.contains("was aborted") || text.contains("was completed"))) {
AfkManager.setTradeSuspended(false);
            }
            return true;
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("phprestige")
                .executes(ctx -> { configManager.saveMode("prestige"); return 1; }));
            dispatcher.register(ClientCommandManager.literal("phshards")
                .executes(ctx -> { configManager.saveMode("shards"); return 1; }));
            dispatcher.register(ClientCommandManager.literal("phshards")
                .then(ClientCommandManager.literal("clear")
                    .executes(ctx -> {
                        shardTracker.reset();
                        ctx.getSource().sendFeedback(
                            net.minecraft.network.chat.Component.literal("§a[PenTracker] §7Shard tracker cleared.")
                        );
                        return 1;
                    })));
            dispatcher.register(ClientCommandManager.literal("phmining")
                .executes(ctx -> { configManager.saveMode("mining"); return 1; }));
            dispatcher.register(ClientCommandManager.literal("phmoney")
                .executes(ctx -> { configManager.saveMode("money"); return 1; }));
            dispatcher.register(ClientCommandManager.literal("phmoney")
                .then(ClientCommandManager.literal("clear")
                    .executes(ctx -> {
                        moneyTracker.clear();
                        ctx.getSource().sendFeedback(
                            net.minecraft.network.chat.Component.literal("§a[PenTracker] §7Money tracker cleared.")
                        );
                        return 1;
                    })));
            dispatcher.register(ClientCommandManager.literal("phfishing")
                .executes(ctx -> { configManager.saveMode("fishing"); return 1; }));
            dispatcher.register(ClientCommandManager.literal("phfishing")
                .then(ClientCommandManager.literal("clear")
                    .executes(ctx -> {
                        fishingTracker.clear();
                        ctx.getSource().sendFeedback(
                            net.minecraft.network.chat.Component.literal("§a[PenTracker] §7Fishing tracker cleared.")
                        );
                        return 1;
                    })));
            dispatcher.register(ClientCommandManager.literal("phcookies")
                .executes(ctx -> { configManager.saveMode("cookies"); return 1; }));

            dispatcher.register(ClientCommandManager.literal("phsetprestige")
                .then(com.mojang.brigadier.builder.RequiredArgumentBuilder
                    .<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource, Integer>argument("level",
                        com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 50))
                    .executes(ctx -> {
                        int level = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "level");
                        configManager.savePrestigeLevel(level);
                        ctx.getSource().sendFeedback(
                            net.minecraft.network.chat.Component.literal(
                                "§a[PenTracker] §7Prestige level set to §eP" + level
                            )
                        );
                        return 1;
                    })));

            dispatcher.register(ClientCommandManager.literal("phsetvaults")
                .then(com.mojang.brigadier.builder.RequiredArgumentBuilder
                    .<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource, Integer>argument("count",
                        com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 100))
                    .executes(ctx -> {
                        int count = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "count");
                        configManager.saveVaultCount(count);
                        ctx.getSource().sendFeedback(
                            net.minecraft.network.chat.Component.literal(
                                "§a[PenTracker] §7Vault count set to §e" + count
                            )
                        );
                        return 1;
                    })));
        });

        // Auto-detect vault count when player opens a vault higher than current count
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>)) return;
            String title = screen.getTitle().getString();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("Vault #(\\d+)").matcher(title);
            if (!m.find()) return;
            int vaultNum = Integer.parseInt(m.group(1));
            if (vaultNum > configManager.getDisplay().vaultCount) {
                configManager.saveVaultCount(vaultNum);
                if (client.player != null) {
                    client.player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal(
                            "§a[PenTracker] §7Vault count auto-updated to §e" + vaultNum
                        ), true
                    );
                }
            }
        });

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (client.player != null && !prestigeTracker.isInitialized()) {
                prestigeTracker.init(client.player.getGameProfile().name());
                shardTracker.init();
                moneyTracker.init();
                balancePoller.init();
                fishingTracker.init();
            }
        });

        HudRenderCallback.EVENT.register((context, renderTickCounter) -> {
            overlay.render(context, renderTickCounter.getGameTimeDeltaTicks());
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            shardTracker.tick();
            balancePoller.tick();

            while (toggleKey.consumeClick()) overlay.toggleVisible();
            while (reloadKey.consumeClick()) {
                overlay.forceReload();
                if (client.player != null) {
                    client.player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal("§a[PenTracker] §7Config reloaded!"),
                        true
                    );
                }
            }
            while (vaultBrowserKey.consumeClick()) {
                if (client.screen == null) {
                    int vaultCount = configManager.getDisplay().vaultCount;
                    int lastVault = configManager.getDisplay().lastVault;
                    client.setScreen(new VaultBrowserScreen(vaultCache, vaultCount, configManager, lastVault));
                }
            }
            while (minetopKey.consumeClick()) {
                if (client.getConnection() != null) {
                    client.getConnection().sendCommand("minetop");
                }
            }
            while (ahSellKey.consumeClick()) {
                if (client.getConnection() != null) {
                    client.getConnection().sendCommand("ah sell 100000000000 -b");
                }
            }
            while (dKey.consumeClick()) {
                if (client.getConnection() != null) {
                    client.getConnection().sendCommand("d");
                }
            }
            while (condenseKey.consumeClick()) {
                if (client.getConnection() != null) {
                    client.getConnection().sendCommand("condense");
                }
            }
            while (armKey.consumeClick()) {
                if (client.getConnection() != null) {
                    client.getConnection().sendCommand("arm gui");
                }
            }
            while (prestigeKey.consumeClick()) {
                if (client.getConnection() != null) {
                    client.getConnection().sendCommand("prestige");
                }
            }
            while (bakeKey.consumeClick()) {
                if (client.getConnection() != null) {
                    client.getConnection().sendCommand("bake");
                }
            }
        });

        // Intercept /v command — redirect to last opened vault on the server
        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
            String trimmed = command.trim();
            // Bare /v or /vault with no number — open last vault
            if (trimmed.equalsIgnoreCase("v") || trimmed.equalsIgnoreCase("vault")) {
                int lastVault = configManager.getDisplay().lastVault;
                net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                if (mc.getConnection() != null) {
                    mc.getConnection().sendCommand("v " + lastVault);
                }
                return false; // cancel original command
            }
            // Block /keys command if keys lock is enabled and player hasn't reached required prestige
            if (trimmed.equalsIgnoreCase("keys") || trimmed.equalsIgnoreCase("key")) {
                TomlParser.DisplayConfig display = configManager.getDisplay();
                if (display.keysLockEnabled) {
                    int currentPrestige = display.prestigeLevel;
                    int requiredPrestige = display.keysLockPrestige;
                    if (currentPrestige < requiredPrestige) {
                        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                        if (mc.player != null) {
                            mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                                "§c[PEN Tracker] /keys is locked until Prestige " + requiredPrestige + ". You are Prestige " + currentPrestige + "."
                            ), false);
                        }
                        return false; // cancel the command
                    }
                }
            }
            return true;
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> configManager.shutdown());
    }
}
