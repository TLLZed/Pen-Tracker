package com.pentracker.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class VaultBrowserScreen extends Screen {

    private static final int SLOT_SIZE  = 18;
    private static final int COLS       = 9;
    private static final int VAULT_ROWS = 6;
    private static final int BORDER_L   = 8;
    private static final int BORDER_R   = 8;
    private static final int BORDER_T   = 18; // title area
    private static final int BORDER_B   = 8;
    private static final int GUI_WIDTH  = BORDER_L + COLS * SLOT_SIZE + BORDER_R; // 178
    private static final int GUI_HEIGHT = BORDER_T + VAULT_ROWS * SLOT_SIZE + BORDER_B; // 134

    private final VaultCache vaultCache;
    private final int vaultCount;
    private final ConfigManager configManager;
    private int currentVault = 1;
    private int guiLeft, guiTop;
    private boolean wasMouseDown = false;

    public VaultBrowserScreen(VaultCache vaultCache, int vaultCount, ConfigManager configManager) {
        this(vaultCache, vaultCount, configManager, 1);
    }

    public VaultBrowserScreen(VaultCache vaultCache, int vaultCount, ConfigManager configManager, int startVault) {
        super(Component.literal("Vault Browser"));
        this.vaultCache = vaultCache;
        this.vaultCount = vaultCount;
        this.configManager = configManager;
        this.currentVault = startVault;
    }

    @Override
    protected void init() {
        guiLeft = (width  - GUI_WIDTH)  / 2;
        guiTop  = (height - GUI_HEIGHT) / 2;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        long window = GLFW.glfwGetCurrentContext();
        boolean isDown = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (isDown && !wasMouseDown) handleClick(mouseX, mouseY);
        wasMouseDown = isDown;

        // Pick theme based on current mode
        String mode = configManager != null ? configManager.getDisplay().mode : "prestige";
        int accentBg, accentBorder, textCol;
        switch (mode) {
            case "shards"  -> { accentBg = 0xFF0A1520; accentBorder = 0xFF2255AA; textCol = 0xFF88CCFF; }
            case "money"   -> { accentBg = 0xFF0A1A0D; accentBorder = 0xFF228844; textCol = 0xFF88FFAA; }
            case "fishing" -> { accentBg = 0xFF0A1A22; accentBorder = 0xFF226688; textCol = 0xFF88DDCC; }
            case "cookies" -> { accentBg = 0xFF1A110A; accentBorder = 0xFF886633; textCol = 0xFFDDAA66; }
            case "mining"  -> { accentBg = 0xFF141414; accentBorder = 0xFF666666; textCol = 0xFFAAAAAA; }
            default        -> { accentBg = 0xFF151525; accentBorder = 0xFF607080; textCol = 0xFFAABBCC; }
        }

        renderTransparentBackground(g);

        // Outer border with theme colour
        g.fill(guiLeft - 2, guiTop - 2, guiLeft + GUI_WIDTH + 2, guiTop + GUI_HEIGHT + 2, accentBorder);
        // Background
        g.fill(guiLeft, guiTop, guiLeft + GUI_WIDTH, guiTop + GUI_HEIGHT, 0xFFC6C6C6);
        // Title area tinted with theme
        g.fill(guiLeft + 2, guiTop + 2, guiLeft + GUI_WIDTH - 2, guiTop + BORDER_T, accentBg);
        // Top-left highlight
        g.fill(guiLeft, guiTop, guiLeft + GUI_WIDTH, guiTop + 2, 0xFFFFFFFF);
        g.fill(guiLeft, guiTop, guiLeft + 2, guiTop + GUI_HEIGHT, 0xFFFFFFFF);
        // Bottom-right shadow
        g.fill(guiLeft + GUI_WIDTH - 2, guiTop + 2, guiLeft + GUI_WIDTH, guiTop + GUI_HEIGHT, 0xFF555555);
        g.fill(guiLeft + 2, guiTop + GUI_HEIGHT - 2, guiLeft + GUI_WIDTH - 2, guiTop + GUI_HEIGHT, 0xFF555555);

        // Title with theme colour
        g.drawString(font, "Vault #" + currentVault, guiLeft + BORDER_L, guiTop + 5, textCol, false);

        // Vault counter right-aligned in title
        String counter = currentVault + "/" + vaultCount;
        g.drawString(font, counter, guiLeft + GUI_WIDTH - BORDER_R - font.width(counter), guiTop + 5, textCol, false);

        // Pencil/edit button
        int px = guiLeft + GUI_WIDTH / 2 - 7;
        int py = guiTop + 3;
        boolean hp = mouseX >= px && mouseX <= px + 14 && mouseY >= py && mouseY <= py + 12;
        drawVanillaButton(g, px, py, 14, 12, hp);
        g.drawString(font, "\u270E", px + 3, py + 2, textCol, false);

        // Slot grid - vanilla inset style
        int slotsTop = guiTop + BORDER_T;
        List<ItemStack> items = vaultCache.getVaultContents(currentVault);
        boolean cached = items != null;

        ItemStack hoveredStack = ItemStack.EMPTY;

        for (int row = 0; row < VAULT_ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                int sx = guiLeft + BORDER_L + col * SLOT_SIZE;
                int sy = slotsTop + row * SLOT_SIZE;
                drawVanillaSlot(g, sx, sy);
                if (cached) {
                    int idx = row * COLS + col;
                    if (idx < items.size() && !items.get(idx).isEmpty()) {
                        ItemStack stack = items.get(idx);
                        g.renderItem(stack, sx + 1, sy + 1);
                        g.renderItemDecorations(font, stack, sx + 1, sy + 1);
                        // Check hover
                        if (mouseX >= sx + 1 && mouseX <= sx + 17 && mouseY >= sy + 1 && mouseY <= sy + 17) {
                            hoveredStack = stack;
                            // Highlight hovered slot
                            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x80FFFFFF);
                        }
                    }
                }
            }
        }

        if (!cached) {
            g.fill(guiLeft + BORDER_L, slotsTop,
                guiLeft + BORDER_L + COLS * SLOT_SIZE, slotsTop + VAULT_ROWS * SLOT_SIZE, 0x66000000);
            String msg = "Open vault to cache";
            g.drawString(font, msg,
                guiLeft + (GUI_WIDTH - font.width(msg)) / 2,
                slotsTop + (VAULT_ROWS * SLOT_SIZE) / 2 - 4, 0xFFFFFF, true);
        }

        // Nav arrows — always shown, dimmed if not usable
        int arrowY = guiTop + GUI_HEIGHT / 2 - 10;
        boolean canLeft  = currentVault > 1;
        boolean canRight = currentVault < vaultCount;
        boolean hl = mouseX >= guiLeft - 22 && mouseX <= guiLeft - 2 && mouseY >= arrowY && mouseY <= arrowY + 20;
        boolean hr = mouseX >= guiLeft + GUI_WIDTH + 2 && mouseX <= guiLeft + GUI_WIDTH + 22 && mouseY >= arrowY && mouseY <= arrowY + 20;
        drawNavArrow(g, guiLeft - 22, arrowY, "<", canLeft, hl);
        drawNavArrow(g, guiLeft + GUI_WIDTH + 2, arrowY, ">", canRight, hr);

        // Render tooltip for hovered item (must be last)
        if (!hoveredStack.isEmpty()) {
            java.util.List<net.minecraft.network.chat.Component> lines =
                hoveredStack.getTooltipLines(
                    net.minecraft.world.item.Item.TooltipContext.EMPTY,
                    null,
                    net.minecraft.world.item.TooltipFlag.Default.NORMAL
                );
            java.util.List<net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent> components =
                lines.stream()
                    .map(c -> net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent.create(c.getVisualOrderText()))
                    .collect(java.util.stream.Collectors.toList());
            g.renderTooltip(font, components, mouseX, mouseY,
                net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner.INSTANCE,
                null);
        }

        super.render(g, mouseX, mouseY, delta);
    }

    // Vanilla-accurate slot: 18x18 total, 16x16 item area
    private void drawVanillaSlot(GuiGraphics g, int x, int y) {
        // Dark inset on top and left edges
        g.fill(x,     y,      x + 18, y + 1,  0xFF373737); // top
        g.fill(x,     y + 1,  x + 1,  y + 18, 0xFF373737); // left
        // Light on bottom and right edges  
        g.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF); // bottom
        g.fill(x + 17, y + 1, x + 18, y + 17, 0xFFFFFFFF); // right
        // Inner background (16x16)
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
    }

    private void drawVanillaButton(GuiGraphics g, int x, int y, int w, int h, boolean hover) {
        g.fill(x, y, x + w, y + h, hover ? 0xFFAAAAAA : 0xFF888888);
        g.fill(x, y, x + w, y + 1, 0xFFFFFFFF);
        g.fill(x, y, x + 1, y + h, 0xFFFFFFFF);
        g.fill(x + w - 1, y, x + w, y + h, 0xFF373737);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF373737);
    }

    private void drawNavArrow(GuiGraphics g, int x, int y, String label, boolean active, boolean hover) {
        // Always draw, dim if inactive
        int bg    = !active ? 0xFF444444 : hover ? 0xFFAAAAAA : 0xFF888888;
        int top   = !active ? 0xFF555555 : 0xFFFFFFFF;
        int bot   = !active ? 0xFF333333 : 0xFF373737;
        int fg    = !active ? 0xFF666666 : 0xFF000000;

        g.fill(x, y, x + 20, y + 20, bg);
        g.fill(x, y, x + 20, y + 1, top);
        g.fill(x, y, x + 1, y + 20, top);
        g.fill(x + 19, y, x + 20, y + 20, bot);
        g.fill(x, y + 19, x + 20, y + 20, bot);
        g.drawString(font, label, x + 6, y + 6, fg, false);
    }

    private void playArrowSound() {
        Minecraft client = Minecraft.getInstance();
        if (client.level != null) {
            client.level.playLocalSound(
                client.player.getX(), client.player.getY(), client.player.getZ(),
                SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.MASTER, 0.5f, 1.0f, false
            );
        }
    }

    private void handleClick(double mx, double my) {
        int arrowY = guiTop + GUI_HEIGHT / 2 - 10;

        if (mx >= guiLeft - 22 && mx <= guiLeft - 2 && my >= arrowY && my <= arrowY + 20 && currentVault > 1) {
            currentVault--;
            configManager.saveLastVault(currentVault);
            playArrowSound();
            return;
        }
        if (mx >= guiLeft + GUI_WIDTH + 2 && mx <= guiLeft + GUI_WIDTH + 22 && my >= arrowY && my <= arrowY + 20 && currentVault < vaultCount) {
            currentVault++;
            configManager.saveLastVault(currentVault);
            playArrowSound();
            return;
        }
        int px = guiLeft + GUI_WIDTH / 2 - 7;
        int py = guiTop + 3;
        if (mx >= px && mx <= px + 14 && my >= py && my <= py + 12) {
            Minecraft client = Minecraft.getInstance();
            this.onClose();
            if (client.getConnection() != null) client.getConnection().sendCommand("v " + currentVault);
            return;
        }
        if (mx < guiLeft - 22 || mx > guiLeft + GUI_WIDTH + 22 || my < guiTop || my > guiTop + GUI_HEIGHT) {
            this.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
