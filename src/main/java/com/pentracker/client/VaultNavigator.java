package com.pentracker.client;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.glfw.GLFW;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VaultNavigator {

    private static final Logger LOGGER = LoggerFactory.getLogger("PenTracker");
    private static final Pattern VAULT_TITLE = Pattern.compile("Vault #(\\d+)");
    private static final int GUI_WIDTH  = 176;
    private static final int GUI_HEIGHT = 222;
    private static final long NAV_DEBOUNCE_MS = 1000; // 1 second between vault switches

    private VaultCache vaultCache;
    private ConfigManager configManager;
    private boolean wasMouseDown = false;
    private int pendingTicksUntilOpen = -1;
    private int lastVaultNumber = 1;
    private int pendingVaultNumber = -1; // vault we just attempted, not yet confirmed open
    private long lastNavMs = 0;

    public void init(VaultCache vaultCache, ConfigManager configManager) {
        this.vaultCache = vaultCache;
        this.configManager = configManager;

        // Listen for vault denied message — revert lastVaultNumber so retry attempts the same vault
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (message.getString().contains("You don't own this vault") && pendingVaultNumber != -1) {
                LOGGER.info("[PenTracker] Vault {} denied, reverting to {}", pendingVaultNumber, lastVaultNumber);
                pendingVaultNumber = -1;
                // lastVaultNumber already holds the last confirmed open vault, no change needed
            }
            return true;
        });

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof AbstractContainerScreen<?>)) return;
            String title = screen.getTitle().getString();
            Matcher m = VAULT_TITLE.matcher(title);
            if (!m.find()) return;
            // Vault opened successfully — confirm the number
            lastVaultNumber = Integer.parseInt(m.group(1));
            pendingVaultNumber = -1;
            wasMouseDown = false;
            if (configManager != null) configManager.saveLastVault(lastVaultNumber);

            ScreenEvents.afterRender(screen).register((s, graphics, mouseX, mouseY, delta) -> {
                renderButtons(s, graphics, mouseX, mouseY);
                checkClicks(s, mouseX, mouseY);
            });
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (pendingTicksUntilOpen > 0) {
                pendingTicksUntilOpen--;
            } else if (pendingTicksUntilOpen == 0) {
                pendingTicksUntilOpen = -1;
                if (client.screen == null) {
                    int vaultCount = configManager != null ? configManager.getDisplay().vaultCount : 11;
                    client.setScreen(new VaultBrowserScreen(vaultCache, vaultCount, configManager, lastVaultNumber));
                } else {
                    pendingTicksUntilOpen = 1;
                }
            }
        });
    }

    private void renderButtons(net.minecraft.client.gui.screens.Screen screen, GuiGraphics g, int mouseX, int mouseY) {
        int guiLeft = (screen.width  - GUI_WIDTH)  / 2;
        int guiTop  = (screen.height - GUI_HEIGHT) / 2;

        // Back button — top left
        int bx = guiLeft - 24;
        int by = guiTop + 4;
        boolean hoverBack = mouseX >= bx && mouseX <= bx + 20 && mouseY >= by && mouseY <= by + 20;
        drawButton(g, bx, by, 20, 20, hoverBack, 1.0f);
        g.drawString(Minecraft.getInstance().font, "<", bx + 6, by + 6, 0xFF000000, false);

        // Nav arrows — vertically centred, outside GUI
        int arrowY = guiTop + GUI_HEIGHT / 2 - 10;
        long now = System.currentTimeMillis();
        long elapsed = now - lastNavMs;
        long cooldown = configManager != null ? configManager.getDisplay().vaultNavCooldownMs : NAV_DEBOUNCE_MS;
        float cooldownProgress = Math.min(1.0f, (float) elapsed / cooldown);
        boolean onCooldown = elapsed < cooldown;

        // Left arrow
        boolean hoverLeft = mouseX >= guiLeft - 24 && mouseX <= guiLeft - 4 && mouseY >= arrowY && mouseY <= arrowY + 20;
        drawButton(g, guiLeft - 24, arrowY, 20, 20, hoverLeft && !onCooldown, cooldownProgress);
        g.drawString(Minecraft.getInstance().font, "<", guiLeft - 18, arrowY + 6,
            onCooldown ? 0xFF666666 : 0xFF000000, false);

        // Right arrow
        boolean hoverRight = mouseX >= guiLeft + GUI_WIDTH + 4 && mouseX <= guiLeft + GUI_WIDTH + 24 && mouseY >= arrowY && mouseY <= arrowY + 20;
        drawButton(g, guiLeft + GUI_WIDTH + 4, arrowY, 20, 20, hoverRight && !onCooldown, cooldownProgress);
        g.drawString(Minecraft.getInstance().font, ">", guiLeft + GUI_WIDTH + 10, arrowY + 6,
            onCooldown ? 0xFF666666 : 0xFF000000, false);

        // Cooldown progress bar under each arrow
        if (onCooldown) {
            int barW = (int)(20 * cooldownProgress);
            g.fill(guiLeft - 24, arrowY + 21, guiLeft - 24 + barW, arrowY + 23, 0xFF44FF88);
            g.fill(guiLeft + GUI_WIDTH + 4, arrowY + 21, guiLeft + GUI_WIDTH + 4 + barW, arrowY + 23, 0xFF44FF88);
        }
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h, boolean hover, float brightness) {
        int base  = blendColor(0xFF888888, 0xFF444444, 1.0f - brightness);
        int top   = blendColor(0xFFFFFFFF, 0xFF666666, 1.0f - brightness);
        int bot   = blendColor(0xFF555555, 0xFF222222, 1.0f - brightness);
        if (hover) base = blendColor(base, 0xFFAAAAAA, 0.3f);

        g.fill(x, y, x + w, y + h, base);
        g.fill(x, y, x + w, y + 1, top);
        g.fill(x, y, x + 1, y + h, top);
        g.fill(x + w - 1, y, x + w, y + h, bot);
        g.fill(x, y + h - 1, x + w, y + h, bot);
    }

    private int blendColor(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = (int)(ar + (br - ar) * t);
        int g2 = (int)(ag + (bg - ag) * t);
        int bl = (int)(ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g2 << 8) | bl;
    }

    private void checkClicks(net.minecraft.client.gui.screens.Screen screen, int mouseX, int mouseY) {
        long window = GLFW.glfwGetCurrentContext();
        boolean isDown = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (!isDown || wasMouseDown) { wasMouseDown = isDown; return; }
        wasMouseDown = true;

        int guiLeft = (screen.width  - GUI_WIDTH)  / 2;
        int guiTop  = (screen.height - GUI_HEIGHT) / 2;

        // Back button
        int bx = guiLeft - 24;
        int by = guiTop + 4;
        if (mouseX >= bx && mouseX <= bx + 20 && mouseY >= by && mouseY <= by + 20) {
            Minecraft.getInstance().setScreen(null);
            pendingTicksUntilOpen = 2;
            return;
        }

        // Nav arrows — only fire if not on cooldown
        long now = System.currentTimeMillis();
        long cooldown = configManager != null ? configManager.getDisplay().vaultNavCooldownMs : NAV_DEBOUNCE_MS;
        if (now - lastNavMs < cooldown) return;

        int arrowY = guiTop + GUI_HEIGHT / 2 - 10;

        if (mouseX >= guiLeft - 24 && mouseX <= guiLeft - 4 && mouseY >= arrowY && mouseY <= arrowY + 20) {
            if (lastVaultNumber > 1) {
                lastNavMs = now;
                pendingVaultNumber = lastVaultNumber - 1;
                Minecraft.getInstance().getConnection().sendCommand("v " + pendingVaultNumber);
                playNavSound();
                LOGGER.info("[PenTracker] Navigating to vault {}", pendingVaultNumber);
            }
        }

        if (mouseX >= guiLeft + GUI_WIDTH + 4 && mouseX <= guiLeft + GUI_WIDTH + 24 && mouseY >= arrowY && mouseY <= arrowY + 20) {
            lastNavMs = now;
            pendingVaultNumber = lastVaultNumber + 1;
            Minecraft.getInstance().getConnection().sendCommand("v " + pendingVaultNumber);
            playNavSound();
            LOGGER.info("[PenTracker] Navigating to vault {}", pendingVaultNumber);
        }
    }


    private void playNavSound() {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.level != null) {
            client.level.playLocalSound(
                client.player.getX(), client.player.getY(), client.player.getZ(),
                SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.MASTER, 0.5f, 1.0f, false
            );
        }
    }
}
