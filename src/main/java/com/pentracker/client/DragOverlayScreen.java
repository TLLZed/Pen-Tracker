package com.pentracker.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Transparent fullscreen overlay for repositioning and scaling the HUD.
 * - Click and drag the overlay body to move it
 * - Click and drag any corner handle to scale it
 * - Click outside or press Esc to save and exit
 */
public class DragOverlayScreen extends Screen {

    private final TrackerOverlay overlay;
    private final Screen parent;
    private boolean wasMouseDown = false;
    private int initFrames = 0;
    private static final int INIT_DELAY = 5;
    private static final int HANDLE_SIZE = 8;

    public DragOverlayScreen(TrackerOverlay overlay, Screen parent) {
        super(Component.literal("Move Overlay"));
        this.overlay = overlay;
        this.parent = parent;
    }

    private boolean isOnHandle(int mouseX, int mouseY) {
        int ox = overlay.getWindowX();
        int oy = overlay.getWindowY();
        int ow = overlay.getWindowWidth();
        int oh = overlay.getWindowHeight();
        // Four corners
        return (mouseX >= ox - HANDLE_SIZE && mouseX <= ox + HANDLE_SIZE && mouseY >= oy - HANDLE_SIZE && mouseY <= oy + HANDLE_SIZE) ||
               (mouseX >= ox + ow - HANDLE_SIZE && mouseX <= ox + ow + HANDLE_SIZE && mouseY >= oy - HANDLE_SIZE && mouseY <= oy + HANDLE_SIZE) ||
               (mouseX >= ox - HANDLE_SIZE && mouseX <= ox + HANDLE_SIZE && mouseY >= oy + oh - HANDLE_SIZE && mouseY <= oy + oh + HANDLE_SIZE) ||
               (mouseX >= ox + ow - HANDLE_SIZE && mouseX <= ox + ow + HANDLE_SIZE && mouseY >= oy + oh - HANDLE_SIZE && mouseY <= oy + oh + HANDLE_SIZE);
    }

    private boolean isOnOverlay(int mouseX, int mouseY) {
        int ox = overlay.getWindowX();
        int oy = overlay.getWindowY();
        int ow = overlay.getWindowWidth();
        int oh = overlay.getWindowHeight();
        return mouseX >= ox && mouseX <= ox + ow && mouseY >= oy && mouseY <= oy + oh;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        long window = GLFW.glfwGetCurrentContext();
        boolean isDown = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        if (initFrames < INIT_DELAY) {
            initFrames++;
            wasMouseDown = isDown;
        } else {
            // Update drag/scale while held
            if (isDown) {
                if (overlay.isDragging()) overlay.updateDrag(mouseX, mouseY);
                if (overlay.isScaling()) overlay.updateScale(mouseX, mouseY);
            }

            // Mouse just pressed
            if (isDown && !wasMouseDown) {
                if (isOnHandle(mouseX, mouseY)) {
                    overlay.startScale(mouseX, mouseY);
                } else if (isOnOverlay(mouseX, mouseY)) {
                    overlay.startDrag(mouseX, mouseY);
                } else {
                    overlay.stopDrag();
                    overlay.stopScale();
                    this.onClose();
                    return;
                }
            }

            // Mouse just released
            if (!isDown && wasMouseDown) {
                overlay.stopDrag();
                overlay.stopScale();
            }

            wasMouseDown = isDown;
        }

        // Dim background
        g.fill(0, 0, width, height, 0x55000000);

        // Render the overlay
        overlay.render(g, delta);

        // Border and corner handles
        int ox = overlay.getWindowX();
        int oy = overlay.getWindowY();
        int ow = overlay.getWindowWidth();
        int oh = overlay.getWindowHeight();

        // Yellow border
        g.fill(ox - 2, oy - 2, ox + ow + 2, oy - 1,        0xFFFFFF44);
        g.fill(ox - 2, oy - 1, ox - 1,      oy + oh + 2,   0xFFFFFF44);
        g.fill(ox + ow + 1, oy - 1, ox + ow + 2, oy + oh + 2, 0xFFFFFF44);
        g.fill(ox - 2, oy + oh + 1, ox + ow + 2, oy + oh + 2, 0xFFFFFF44);

        // Corner handles (white squares)
        int h = HANDLE_SIZE;
        g.fill(ox - h, oy - h, ox + h, oy + h, 0xFFFFFFFF);           // top-left
        g.fill(ox + ow - h, oy - h, ox + ow + h, oy + h, 0xFFFFFFFF); // top-right
        g.fill(ox - h, oy + oh - h, ox + h, oy + oh + h, 0xFFFFFFFF); // bottom-left
        g.fill(ox + ow - h, oy + oh - h, ox + ow + h, oy + oh + h, 0xFFFFFFFF); // bottom-right

        // Scale label
        String scaleStr = String.format("%.2fx", overlay.getScale());
        g.drawString(this.font, scaleStr, ox + ow / 2 - this.font.width(scaleStr) / 2, oy - 14, 0xFFFFFF44, true);

        // Instructions
        String hint = "Drag to move  \u2022  Drag corners to scale  \u2022  Click outside or Esc to save & exit";
        g.drawString(this.font, hint, width / 2 - this.font.width(hint) / 2, height - 20, 0xFFFFFF88, true);

        super.render(g, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        overlay.stopDrag();
        overlay.stopScale();
        if (parent instanceof PenTrackerConfigScreen cfg) {
            cfg.refreshWindowBoxes();
        }
        this.minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
