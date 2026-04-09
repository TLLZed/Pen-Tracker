package com.pentracker.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * A transparent fullscreen overlay that lets the player drag the HUD overlay
 * to reposition it. Activated via the config screen.
 */
public class DragOverlayScreen extends Screen {

    private final TrackerOverlay overlay;
    private final Screen parent;
    private boolean wasMouseDown = false;
    // Skip the first few frames so the button-click that opened this screen
    // doesn't immediately trigger a close
    private int initFrames = 0;
    private static final int INIT_DELAY = 5;

    public DragOverlayScreen(TrackerOverlay overlay, Screen parent) {
        super(Component.literal("Move Overlay"));
        this.overlay = overlay;
        this.parent = parent;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        long window = GLFW.glfwGetCurrentContext();
        boolean isDown = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        if (initFrames < INIT_DELAY) {
            initFrames++;
            wasMouseDown = isDown;
        } else {
            // Update drag position while held
            if (isDown && overlay.isDragging()) {
                overlay.updateDrag(mouseX, mouseY);
            }

            // Mouse just pressed
            if (isDown && !wasMouseDown) {
                int ox = overlay.getWindowX();
                int oy = overlay.getWindowY();
                int ow = overlay.getWindowWidth();
                if (mouseX >= ox && mouseX <= ox + ow && mouseY >= oy && mouseY <= oy + 200) {
                    overlay.startDrag(mouseX, mouseY);
                } else {
                    // Clicked outside panel — save and exit
                    overlay.stopDrag();
                    this.onClose();
                    return;
                }
            }

            // Mouse just released
            if (!isDown && wasMouseDown) {
                overlay.stopDrag();
            }

            wasMouseDown = isDown;
        }

        // Dim background
        g.fill(0, 0, width, height, 0x55000000);

        // Render the overlay so the player can see what they're dragging
        overlay.render(g, delta);

        // Yellow highlight border around overlay panel
        int ox = overlay.getWindowX();
        int oy = overlay.getWindowY();
        int ow = overlay.getWindowWidth();
        g.fill(ox - 2, oy - 2, ox + ow + 2, oy - 1,        0xFFFFFF44);
        g.fill(ox - 2, oy - 1, ox - 1,      oy + 200,      0xFFFFFF44);
        g.fill(ox + ow + 1, oy - 1, ox + ow + 2, oy + 200, 0xFFFFFF44);
        g.fill(ox - 2, oy + 200, ox + ow + 2, oy + 201,    0xFFFFFF44);

        // Instructions
        String hint = "Drag the overlay to reposition  \u2022  Click outside or Esc to save & exit";
        g.drawString(this.font, hint, width / 2 - this.font.width(hint) / 2, height - 20, 0xFFFFFF88, true);

        super.render(g, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        overlay.stopDrag();
        // Refresh the config screen's X/Y boxes so they reflect the new position
        if (parent instanceof PenTrackerConfigScreen cfg) {
            cfg.refreshWindowBoxes();
        }
        this.minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
