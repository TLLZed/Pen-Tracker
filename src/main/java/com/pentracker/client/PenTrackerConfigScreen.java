package com.pentracker.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class PenTrackerConfigScreen extends Screen {

    private final Screen parent;
    private final ConfigManager configManager;
    private TomlParser.DisplayConfig draft;

    private static final int CONTENT_W = 420;
    private static final int ENTRY_H   = 22;
    private static final int HEADER_H  = 36;
    private static final int FOOTER_H  = 40;

    private int scrollY = 0;
    private int totalContentHeight = 0;
    private boolean wasMouseDown = false;
    private int cx; // left edge of content

    // EditBox widgets for number fields
    private EditBox boxWindowX, boxWindowY, boxPrestige, boxVaultCount, boxCooldown, boxFishTax, boxScale, boxKeysLockPrestige;

    public PenTrackerConfigScreen(Screen parent, ConfigManager configManager) {
        super(Component.literal("PEN Tracker Settings"));
        this.parent = parent;
        this.configManager = configManager;
        TomlParser.DisplayConfig src = configManager.getDisplay();
        this.draft = new TomlParser.DisplayConfig();
        draft.overlayEnabled       = src.overlayEnabled;
        draft.suppressShardBalance = src.suppressShardBalance;
        draft.suppressBalResponse  = src.suppressBalResponse;
        draft.suppressKeyDelivery  = src.suppressKeyDelivery;
        draft.suppressFishSell     = src.suppressFishSell;
        draft.suppressKeyReceived  = src.suppressKeyReceived;
        draft.suppressKeyWithdraw  = src.suppressKeyWithdraw;
        draft.suppressMiningNotifications = src.suppressMiningNotifications;
        draft.suppressVaultNotifications  = src.suppressVaultNotifications;
        draft.suppressVotePopups          = src.suppressVotePopups;
        draft.suppressSorryMessages       = src.suppressSorryMessages;
        draft.keysLockEnabled             = src.keysLockEnabled;
        draft.keysLockPrestige            = src.keysLockPrestige;
        draft.vaultNavCooldownMs   = src.vaultNavCooldownMs;
        draft.fishTaxPercent       = src.fishTaxPercent;
        draft.vaultCount           = src.vaultCount;
        draft.prestigeLevel        = src.prestigeLevel;
        draft.windowX              = src.windowX;
        draft.windowY              = src.windowY;
        draft.overlayScale         = src.overlayScale;
        draft.mode                 = src.mode;
    }

    @Override
    protected void init() {
        cx = width / 2 - CONTENT_W / 2;
        int fieldX = cx + 230;
        int fieldW = 80;

        // Create EditBoxes — positioned based on their approximate row positions
        // We position them absolutely and clip them during render
        boxWindowX   = makeBox(fieldX, fieldW, String.valueOf(draft.windowX));
        boxWindowY   = makeBox(fieldX, fieldW, String.valueOf(draft.windowY));
        boxPrestige  = makeBox(fieldX, fieldW, String.valueOf(draft.prestigeLevel));
        boxVaultCount= makeBox(fieldX + CONTENT_W - 230 - fieldW - 10, fieldW, String.valueOf(draft.vaultCount));
        boxCooldown  = makeBox(fieldX, fieldW, String.valueOf(draft.vaultNavCooldownMs));
        boxFishTax   = makeBox(fieldX, fieldW, String.valueOf((int)draft.fishTaxPercent));
        boxScale     = makeBox(fieldX, fieldW, String.valueOf(draft.overlayScale));
        boxKeysLockPrestige = makeBox(fieldX, fieldW, String.valueOf(draft.keysLockPrestige));

        addRenderableWidget(boxWindowX);
        addRenderableWidget(boxWindowY);
        addRenderableWidget(boxPrestige);
        addRenderableWidget(boxVaultCount);
        addRenderableWidget(boxCooldown);
        addRenderableWidget(boxFishTax);
        addRenderableWidget(boxScale);
        addRenderableWidget(boxKeysLockPrestige);

        addRenderableWidget(Button.builder(Component.literal("§aSave"), btn -> {
            applyDraft();
            configManager.saveSettings(draft);
            onClose();
        }).pos(width / 2 - 105, height - FOOTER_H + 10).size(100, 20).build());

        addRenderableWidget(Button.builder(Component.literal("§cCancel"), btn -> {
            onClose();
        }).pos(width / 2 + 5, height - FOOTER_H + 10).size(100, 20).build());

        addRenderableWidget(Button.builder(Component.literal("§eMOVE OVERLAY"), btn -> {
            TrackerOverlay overlay = PenTrackerClient.getOverlay();
            if (overlay != null) {
                minecraft.setScreen(new DragOverlayScreen(overlay, this));
            }
        }).pos(width / 2 - 55, height - FOOTER_H - 16).size(110, 14).build());
    }

    /** Called when returning from DragOverlayScreen to sync box values with actual position */
    public void refreshWindowBoxes() {
        draft.windowX = configManager.getDisplay().windowX;
        draft.windowY = configManager.getDisplay().windowY;
        if (boxWindowX != null) boxWindowX.setValue(String.valueOf(draft.windowX));
        if (boxWindowY != null) boxWindowY.setValue(String.valueOf(draft.windowY));
        draft.overlayScale = configManager.getDisplay().overlayScale;
        if (boxScale != null) boxScale.setValue(String.valueOf(draft.overlayScale));
    }

    private EditBox makeBox(int x, int w, String value) {
        EditBox box = new EditBox(font, x, -100, w, 16, Component.empty());
        box.setValue(value);
        box.setMaxLength(12);
        return box;
    }

    private void applyDraft() {
        try { draft.windowX = Integer.parseInt(boxWindowX.getValue().trim()); } catch (Exception ignored) {}
        try { draft.windowY = Integer.parseInt(boxWindowY.getValue().trim()); } catch (Exception ignored) {}
        try { draft.prestigeLevel = Integer.parseInt(boxPrestige.getValue().trim()); } catch (Exception ignored) {}
        try { draft.vaultCount = Integer.parseInt(boxVaultCount.getValue().trim()); } catch (Exception ignored) {}
        try { draft.vaultNavCooldownMs = Integer.parseInt(boxCooldown.getValue().trim()); } catch (Exception ignored) {}
        try { draft.fishTaxPercent = Double.parseDouble(boxFishTax.getValue().trim()); } catch (Exception ignored) {}
        try { draft.overlayScale = Float.parseFloat(boxScale.getValue().trim()); draft.overlayScale = Math.max(0.25f, Math.min(2.5f, draft.overlayScale)); } catch (Exception ignored) {}
        try { draft.keysLockPrestige = Math.max(1, Math.min(50, Integer.parseInt(boxKeysLockPrestige.getValue().trim()))); } catch (Exception ignored) {}
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        // GLFW mouse polling
        long window = GLFW.glfwGetCurrentContext();
        boolean isDown = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (isDown && !wasMouseDown) handleClick(mouseX, mouseY);
        wasMouseDown = isDown;

        int viewTop    = HEADER_H;
        int viewBottom = height - FOOTER_H;

        // Background
        g.fill(0, 0, width, height, 0xFF1A1A1A);
        g.fill(0, 0, width, HEADER_H, 0xFF222222);
        g.drawCenteredString(font, "§ePEN Tracker §7— Settings", width / 2, 12, 0xFFFFFFFF);
        g.fill(0, viewBottom, width, height, 0xFF222222);

        // Walk entries and position edit boxes
        int y = viewTop - scrollY + 6;
        totalContentHeight = 0;

        y = section(g, y, "§6Display", viewTop, viewBottom);
        y = toggle(g, y, mouseX, mouseY, "Overlay Enabled", "Show the PEN Tracker HUD", draft.overlayEnabled, "overlayEnabled", viewTop, viewBottom);
        y = editRow(g, y, "Overlay X Position", boxWindowX, viewTop, viewBottom);
        y = editRow(g, y, "Overlay Y Position", boxWindowY, viewTop, viewBottom);
        y = editRow(g, y, "Overlay Scale (0.25-2.5)", boxScale, viewTop, viewBottom);
        y = editRow(g, y, "Prestige Level (0-50)", boxPrestige, viewTop, viewBottom);

        y = section(g, y, "§cMessage Suppression", viewTop, viewBottom);
        y = toggle(g, y, mouseX, mouseY, "Suppress Shard Balance",  "Hide /shards balance responses",       draft.suppressShardBalance, "suppressShardBalance", viewTop, viewBottom);
        y = toggle(g, y, mouseX, mouseY, "Suppress /bal Response",  "Hide /bal responses",                  draft.suppressBalResponse,  "suppressBalResponse",  viewTop, viewBottom);
        y = toggle(g, y, mouseX, mouseY, "Suppress Key Delivery",   "Hide 'Delivering Nx Key' messages",    draft.suppressKeyDelivery,  "suppressKeyDelivery",  viewTop, viewBottom);
        y = toggle(g, y, mouseX, mouseY, "Suppress Key Withdraw",   "Hide 'Withdrew Nx Key' messages",      draft.suppressKeyWithdraw,  "suppressKeyWithdraw",  viewTop, viewBottom);
        y = toggle(g, y, mouseX, mouseY, "Suppress Key Received",   "Hide 'Crates / Mining key' messages",  draft.suppressKeyReceived,  "suppressKeyReceived",  viewTop, viewBottom);
        y = toggle(g, y, mouseX, mouseY, "Suppress Fish Sell",      "Hide fish merchant sell messages",     draft.suppressFishSell,     "suppressFishSell",     viewTop, viewBottom);
        y = toggle(g, y, mouseX, mouseY, "Suppress Mining Notices", "Hide 'Mining > ...' notifications",   draft.suppressMiningNotifications, "suppressMiningNotifications", viewTop, viewBottom);
        y = toggle(g, y, mouseX, mouseY, "Suppress Vault Notices", "Hide 'Vault #X opened/closed' messages", draft.suppressVaultNotifications,  "suppressVaultNotifications",  viewTop, viewBottom);
        y = toggle(g, y, mouseX, mouseY, "Suppress Vote Popups",  "Hide vote notification messages",          draft.suppressVotePopups,          "suppressVotePopups",          viewTop, viewBottom);
        y = toggle(g, y, mouseX, mouseY, "Suppress Sorry Msgs",  "Hide 'Sorry, you can\'t do X here' messages", draft.suppressSorryMessages,       "suppressSorryMessages",       viewTop, viewBottom);

        y = section(g, y, "§aVault", viewTop, viewBottom);
        y = editRow(g, y, "Vault Count", boxVaultCount, viewTop, viewBottom);
        y = editRow(g, y, "Nav Cooldown (ms)", boxCooldown, viewTop, viewBottom);

        y = section(g, y, "§eKeys Lock", viewTop, viewBottom);
        y = toggle(g, y, mouseX, mouseY, "Enable Keys Lock", "Block /keys below a certain prestige", draft.keysLockEnabled, "keysLockEnabled", viewTop, viewBottom);
        y = editRow(g, y, "Unlock at Prestige (1-50)", boxKeysLockPrestige, viewTop, viewBottom);

        y = section(g, y, "§3Fishing", viewTop, viewBottom);
        y = editRow(g, y, "Fish Tax %", boxFishTax, viewTop, viewBottom);

        y = section(g, y, "§bKeybinds", viewTop, viewBottom);
        y = keybindRow(g, y, "Toggle Overlay",  PenTrackerClient.getToggleKey(),       viewTop, viewBottom);
        y = keybindRow(g, y, "Reload Config",   PenTrackerClient.getReloadKey(),        viewTop, viewBottom);
        y = keybindRow(g, y, "Vault Browser",   PenTrackerClient.getVaultBrowserKey(),  viewTop, viewBottom);
        y = keybindRow(g, y, "Mine Top",        PenTrackerClient.getMinetopKey(),        viewTop, viewBottom);
        y = keybindRow(g, y, "AH Sell",          PenTrackerClient.getAhSellKey(),         viewTop, viewBottom);
        y = keybindRow(g, y, "Deposit (/d)",     PenTrackerClient.getDKey(),              viewTop, viewBottom);
        y = keybindRow(g, y, "Condense",         PenTrackerClient.getCondenseKey(),       viewTop, viewBottom);
        y = keybindRow(g, y, "Arm GUI",          PenTrackerClient.getArmKey(),            viewTop, viewBottom);
        y = keybindRow(g, y, "Prestige",         PenTrackerClient.getPrestigeKey(),       viewTop, viewBottom);
        y = keybindRow(g, y, "Bake",             PenTrackerClient.getBakeKey(),           viewTop, viewBottom);

        totalContentHeight = y + scrollY - viewTop + 6;

        // Scrollbar
        int viewH = viewBottom - viewTop;
        if (totalContentHeight > viewH) {
            int barH = Math.max(20, viewH * viewH / totalContentHeight);
            int barY = viewTop + scrollY * (viewH - barH) / Math.max(1, totalContentHeight - viewH);
            g.fill(width - 5, viewTop, width - 2, viewBottom, 0xFF333333);
            g.fill(width - 5, barY, width - 2, barY + barH, 0xFF888888);
        }

        super.render(g, mouseX, mouseY, delta);
    }

    private int section(GuiGraphics g, int y, String title, int vTop, int vBot) {
        totalContentHeight += ENTRY_H + 2;
        if (y + ENTRY_H > vTop && y < vBot) {
            g.fill(cx, y + 2, cx + CONTENT_W, y + ENTRY_H, 0xFF2A2A2A);
            g.drawString(font, title, cx + 6, y + 7, 0xFFCCCCCC, false);
        }
        return y + ENTRY_H + 2;
    }

    private int toggle(GuiGraphics g, int y, int mx, int my, String label, String desc,
                       boolean value, String field, int vTop, int vBot) {
        totalContentHeight += ENTRY_H;
        if (y + ENTRY_H > vTop && y < vBot) {
            boolean hover = mx >= cx && mx <= cx + CONTENT_W && my >= y && my <= y + ENTRY_H;
            if (hover) g.fill(cx, y, cx + CONTENT_W, y + ENTRY_H, 0xFF252525);
            g.drawString(font, label, cx + 8, y + 7, 0xFFEEEEEE, false);
            int bx = cx + CONTENT_W - 50;
            g.fill(bx, y + 3, bx + 44, y + ENTRY_H - 3, value ? 0xFF1A4020 : 0xFF401A1A);
            g.fill(bx, y + 3, bx + 44, y + 4, value ? 0xFF44FF88 : 0xFFFF4444);
            g.fill(bx, y + 3, bx + 1, y + ENTRY_H - 3, value ? 0xFF44FF88 : 0xFFFF4444);
            g.fill(bx + 43, y + 3, bx + 44, y + ENTRY_H - 3, value ? 0xFF227744 : 0xFF772222);
            g.fill(bx, y + ENTRY_H - 4, bx + 44, y + ENTRY_H - 3, value ? 0xFF227744 : 0xFF772222);
            g.drawCenteredString(font, value ? "§aON" : "§cOFF", bx + 22, y + 7, 0xFFFFFFFF);
        }
        return y + ENTRY_H;
    }

    private int editRow(GuiGraphics g, int y, String label, EditBox box, int vTop, int vBot) {
        totalContentHeight += ENTRY_H;
        // Position the box
        box.setY(y + 3);
        box.visible = (y + ENTRY_H > vTop && y < vBot);
        if (box.visible) {
            g.drawString(font, label, cx + 8, y + 7, 0xFFEEEEEE, false);
        }
        return y + ENTRY_H;
    }

    private int keybindRow(GuiGraphics g, int y, String label, net.minecraft.client.KeyMapping key, int vTop, int vBot) {
        totalContentHeight += ENTRY_H;
        if (y + ENTRY_H > vTop && y < vBot) {
            g.drawString(font, label, cx + 8, y + 7, 0xFFEEEEEE, false);
            String keyName = key != null ? key.getTranslatedKeyMessage().getString() : "None";
            int kx = cx + CONTENT_W - 100;
            g.fill(kx, y + 3, kx + 94, y + ENTRY_H - 3, 0xFF333333);
            g.drawCenteredString(font, "§7" + keyName, kx + 47, y + 7, 0xFFFFFFFF);
            g.drawString(font, "§8(set in Controls)", cx + 8 + font.width(label) + 6, y + 7, 0xFF555555, false);
        }
        return y + ENTRY_H;
    }

    private void handleClick(int mx, int my) {
        int viewTop    = HEADER_H;
        int viewBottom = height - FOOTER_H;
        if (my < viewTop || my > viewBottom) return;

        int y = viewTop - scrollY + 6;

        y = skipSection(y);
        y = checkToggle(y, mx, my, "overlayEnabled");
        y = skipEdit(y); // windowX
        y = skipEdit(y); // windowY
        y = skipEdit(y); // scale
        y = skipEdit(y); // prestige

        y = skipSection(y);
        y = checkToggle(y, mx, my, "suppressShardBalance");
        y = checkToggle(y, mx, my, "suppressBalResponse");
        y = checkToggle(y, mx, my, "suppressKeyDelivery");
        y = checkToggle(y, mx, my, "suppressKeyWithdraw");
        y = checkToggle(y, mx, my, "suppressKeyReceived");
        y = checkToggle(y, mx, my, "suppressFishSell");
        y = checkToggle(y, mx, my, "suppressMiningNotifications");
        y = checkToggle(y, mx, my, "suppressVaultNotifications");
        y = checkToggle(y, mx, my, "suppressVotePopups");
        y = checkToggle(y, mx, my, "suppressSorryMessages");

        y = skipSection(y);
        y = skipEdit(y); // vaultCount
        y = skipEdit(y); // cooldown

        y = skipSection(y); // keys lock
        y = checkToggle(y, mx, my, "keysLockEnabled");
        y = skipEdit(y); // keysLockPrestige

        y = skipSection(y);
        y = skipEdit(y); // fishTax

        y = skipSection(y); // keybinds section header
        y = skipEdit(y); // toggle overlay
        y = skipEdit(y); // reload config
        y = skipEdit(y); // vault browser
        y = skipEdit(y); // mine top
        y = skipEdit(y); // ah sell
        y = skipEdit(y); // deposit
        y = skipEdit(y); // condense
        y = skipEdit(y); // arm gui
        y = skipEdit(y); // prestige
        y = skipEdit(y); // bake
    }

    private int skipSection(int y) { return y + ENTRY_H + 2; }
    private int skipEdit(int y)    { return y + ENTRY_H; }

    private int checkToggle(int y, int mx, int my, String field) {
        int bx = cx + CONTENT_W - 50;
        if (mx >= bx && mx <= bx + 44 && my >= y + 3 && my <= y + ENTRY_H - 3) {
            switch (field) {
                case "overlayEnabled"       -> draft.overlayEnabled       = !draft.overlayEnabled;
                case "suppressShardBalance" -> draft.suppressShardBalance = !draft.suppressShardBalance;
                case "suppressBalResponse"  -> draft.suppressBalResponse  = !draft.suppressBalResponse;
                case "suppressKeyDelivery"  -> draft.suppressKeyDelivery  = !draft.suppressKeyDelivery;
                case "suppressKeyWithdraw"  -> draft.suppressKeyWithdraw  = !draft.suppressKeyWithdraw;
                case "suppressKeyReceived"  -> draft.suppressKeyReceived  = !draft.suppressKeyReceived;
                case "suppressFishSell"             -> draft.suppressFishSell             = !draft.suppressFishSell;
                case "suppressMiningNotifications"  -> draft.suppressMiningNotifications  = !draft.suppressMiningNotifications;
                case "suppressVaultNotifications"   -> draft.suppressVaultNotifications   = !draft.suppressVaultNotifications;
                case "suppressVotePopups"           -> draft.suppressVotePopups           = !draft.suppressVotePopups;
                case "suppressSorryMessages"        -> draft.suppressSorryMessages        = !draft.suppressSorryMessages;
                case "keysLockEnabled"              -> draft.keysLockEnabled              = !draft.keysLockEnabled;
            }
        }
        return y + ENTRY_H;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        int viewH = height - HEADER_H - FOOTER_H;
        scrollY = Math.max(0, Math.min(scrollY - (int)(dy * 12), Math.max(0, totalContentHeight - viewH)));
        // Reposition edit boxes after scroll
        rebuildWidgets();
        return true;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
