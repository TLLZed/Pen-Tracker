package com.pentracker.client;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Listens for the server's /vote response and automatically opens
 * each voting URL in the player's default web browser.
 */
public class VoteOpener {

    private static final Logger LOGGER = LoggerFactory.getLogger("PenTracker");
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[\\w\\-./:%?=&#@+~]+");

    public void init() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            String text = message.getString();

            // Only trigger on the vote message header
            if (!text.contains("Vote for our server") && !text.contains("vote for our server")) {
                return true;
            }

            // Open all URLs found in the message
            Matcher m = URL_PATTERN.matcher(text);
            int count = 0;
            while (m.find()) {
                String url = m.group();
                count++;
                final String finalUrl = url;
                final int delay = (count - 1) * 300;
                // Small delay between opening tabs so the browser doesn't block them
                new Thread(() -> {
                    try {
                        Thread.sleep(delay);
                        openUrl(finalUrl);
                    } catch (Exception e) {
                        LOGGER.error("[PenTracker] Failed to open vote URL {}: {}", finalUrl, e.getMessage());
                    }
                }).start();
            }

            if (count > 0) {
                LOGGER.info("[PenTracker] Opened {} vote URLs", count);
            }

            return true; // still show the message in chat
        });
    }

    private void openUrl(String url) {
        try {
            String os = System.getProperty("os.name").toLowerCase();
            ProcessBuilder pb;
            if (os.contains("win")) {
                pb = new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url);
            } else if (os.contains("mac")) {
                pb = new ProcessBuilder("open", url);
            } else {
                pb = new ProcessBuilder("xdg-open", url);
            }
            pb.start();
            LOGGER.info("[PenTracker] Opened vote URL: {}", url);
        } catch (Exception e) {
            LOGGER.error("[PenTracker] Failed to open vote URL {}: {}", url, e.getMessage());
        }
    }
}
