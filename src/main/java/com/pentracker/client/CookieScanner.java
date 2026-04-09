package com.pentracker.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

public class CookieScanner {

    // PDC keys
    private static final String KEY_BAKING_WHEAT    = "penbakery:baking_wheat";
    private static final String KEY_BAKING_COCOA    = "penbakery:baking_cocoa";
    private static final String KEY_BAKERY_COOKIE   = "penbakery:bakery_cookie";
    private static final String KEY_HARVESTED_BY    = "penbakery:harvested_by";
    private static final String KEY_BAKED_BY        = "penbakery:baked_by";
    private static final String KEY_INGREDIENT_PRESTIGE = "penbakery:ingredient_prestige";
    private static final String KEY_COOKIE_PRESTIGE = "penbakery:cookie_prestige";
    private static final String KEY_SPOILED         = "penbakery:spoiled"; // placeholder

    // Cookie value from server config
    private static final double COOKIE_VALUE = 2000.0;
    private static final double MONEY_PERCENT_GLOBAL = 0.70;
    private static final double MONEY_PERCENT_GT     = 0.55;
    private static final String KEY_GT_ORIGIN        = "penbakery:gt_origin_level";
    private static final String KEY_SUPER_COOKIE     = "penbakery:super_cookie";

    // money_multipliers per prestige from server config
    private static final double[] MONEY_MULTIPLIERS = {
        0, // 0 unused
        0.150457, 0.153269, 0.156081, 0.158893, 0.161705,
        0.164517, 0.167329, 0.170141, 0.172954, 0.476406,
        0.480257, 0.484109, 0.487961, 0.491812, 0.495664,
        0.499516, 0.503368, 0.507219, 0.511071, 0.514923,
        0.518774, 0.522626, 0.526478, 0.530330, 0.534181,
        0.538033, 0.541885, 0.545736, 0.549588, 0.647887,
        0.735918, 0.740000, 0.750099, 0.760000, 0.765000,
        0.771850, 0.780838, 0.813242, 0.842519, 2.040440,
        2.044139, 2.047852, 2.051521, 2.055221, 2.058920,
        2.062641, 2.066340, 2.070061, 2.070500, 2.071311
    };

    public static class CookieScanResult {
        public int bakingWheat;
        public int bakingCocoa;
        public int cookies;
        public int superCookies; // directly scanned from inventory
        public int possibleBatches; // min(wheat/2, cocoa/1)
        public int possibleCookiesFromIngredients; // batches * 8
        public double cookieSellValue; // value of cookies currently held
        public boolean isGreenThumb;   // true if any item has gt_origin_level = 1
        public boolean hasWrongOwner;
        public boolean hasSpoiled;
        public boolean hasWrongPrestige;
        public String playerUuid;
    }

    public CookieScanResult scan(int prestigeLevel, String playerUuid) {
        Minecraft client = Minecraft.getInstance();
        CookieScanResult result = new CookieScanResult();
        result.playerUuid = playerUuid;

        if (client.player == null) return result;

        double multiplier = (prestigeLevel >= 1 && prestigeLevel <= 50)
            ? MONEY_MULTIPLIERS[prestigeLevel] : MONEY_MULTIPLIERS[1];

        for (int i = 0; i < client.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = client.player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;

            if (PdcHelper.hasKey(stack, KEY_BAKING_WHEAT)) {
                result.bakingWheat += stack.getCount();
                if (PdcHelper.getInt(stack, KEY_GT_ORIGIN) == 1) result.isGreenThumb = true;
                checkOwnership(stack, KEY_HARVESTED_BY, prestigeLevel, KEY_INGREDIENT_PRESTIGE, result);

            } else if (PdcHelper.hasKey(stack, KEY_BAKING_COCOA)) {
                result.bakingCocoa += stack.getCount();
                if (PdcHelper.getInt(stack, KEY_GT_ORIGIN) == 1) result.isGreenThumb = true;
                checkOwnership(stack, KEY_HARVESTED_BY, prestigeLevel, KEY_INGREDIENT_PRESTIGE, result);

            } else if (PdcHelper.hasKey(stack, KEY_SUPER_COOKIE)) {
                // Super cookie — separate item, no bakery_cookie key
                result.superCookies += stack.getCount();
                if (PdcHelper.getInt(stack, KEY_GT_ORIGIN) == 1) result.isGreenThumb = true;
                checkOwnership(stack, KEY_BAKED_BY, prestigeLevel, KEY_COOKIE_PRESTIGE, result);

            } else if (PdcHelper.hasKey(stack, KEY_BAKERY_COOKIE)) {
                result.cookies += stack.getCount();
                if (PdcHelper.getInt(stack, KEY_GT_ORIGIN) == 1) result.isGreenThumb = true;
                checkOwnership(stack, KEY_BAKED_BY, prestigeLevel, KEY_COOKIE_PRESTIGE, result);

                // Check spoiled (placeholder key — update when known)
                if (PdcHelper.hasKey(stack, KEY_SPOILED)) {
                    result.hasSpoiled = true;
                }
            }
        }

        result.possibleBatches = Math.min(result.bakingWheat / 2, result.bakingCocoa);
        result.possibleCookiesFromIngredients = result.possibleBatches * 8;

        double moneyPercent = result.isGreenThumb ? 0.50 : MONEY_PERCENT_GLOBAL;
        double totalCookieCount = result.cookies + (result.superCookies * 576L);
        result.cookieSellValue = COOKIE_VALUE * multiplier * moneyPercent * totalCookieCount;

        return result;
    }

    private void checkOwnership(ItemStack stack, String ownerKey, int prestigeLevel,
                                String prestigeKey, CookieScanResult result) {
        if (result.playerUuid != null) {
            String owner = PdcHelper.getString(stack, ownerKey);
            if (owner != null && !owner.equalsIgnoreCase(result.playerUuid)) {
                result.hasWrongOwner = true;
            }
        }
        int itemPrestige = PdcHelper.getInt(stack, prestigeKey);
        if (itemPrestige >= 0 && itemPrestige != prestigeLevel) {
            result.hasWrongPrestige = true;
        }
    }
}
