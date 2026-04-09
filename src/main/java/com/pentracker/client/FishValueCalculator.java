package com.pentracker.client;

import java.util.HashMap;
import java.util.Map;

/**
 * Calculates fish sell value using:
 * final_price = base_price * (weight + size) * prestige_multiplier
 *
 * Prestige money multipliers (only even prestiges given, odd prestiges interpolated):
 * p10=0.374, p11=0.410, p13=0.478, p15=0.530, p17=0.580, p19=0.593,
 * p21=0.606, p23=0.620, p25=0.625, p27=0.630, p29=0.650,
 * p31=1.248, p33=1.619, p35=1.990, p37=2.240, p39=2.490,
 * p41=2.755, p43=3.179, p45=3.602, p47=3.670, p49=3.738, p50=3.772
 */
public class FishValueCalculator {

    // Base prices per fish type (customitem key -> base price)
    private static final Map<String, Double> BASE_PRICES = new HashMap<>();

    static {
        // Common/Uncommon base fish: 15
        BASE_PRICES.put("default", 15.0);
        BASE_PRICES.put("tuna-fish", 15.0);
        BASE_PRICES.put("pike-fish", 15.0);
        BASE_PRICES.put("gold-fish", 15.0);
        BASE_PRICES.put("perch-fish", 15.0);
        BASE_PRICES.put("mullet-fish", 15.0);
        BASE_PRICES.put("sardine-fish", 15.0);
        BASE_PRICES.put("carp-fish", 15.0);
        BASE_PRICES.put("catfish-fish", 15.0);
        BASE_PRICES.put("octopus-fish", 15.0);
        BASE_PRICES.put("sunfish-fish", 15.0);
        BASE_PRICES.put("red-snapper-fish", 15.0);
        BASE_PRICES.put("salmon-void-fish", 15.0);
        BASE_PRICES.put("woodskip-fish", 15.0);
        BASE_PRICES.put("sturgeon-fish", 15.0);
        BASE_PRICES.put("blue-jellyfish-fish", 15.0);
        BASE_PRICES.put("pink-jellyfish", 15.0);

        // Silver (Rare): 45
        BASE_PRICES.put("silver-tuna-fish", 45.0);
        BASE_PRICES.put("silver-pike-fish", 45.0);
        BASE_PRICES.put("silver-gold-fish", 45.0);
        BASE_PRICES.put("silver-perch-fish", 45.0);
        BASE_PRICES.put("silver-mullet-fish", 45.0);
        BASE_PRICES.put("silver-sardine-fish", 45.0);
        BASE_PRICES.put("silver-carp-fish", 45.0);
        BASE_PRICES.put("silver-catfish-fish", 45.0);
        BASE_PRICES.put("silver-octopus-fish", 45.0);
        BASE_PRICES.put("silver-sunfish-fish", 45.0);
        BASE_PRICES.put("silver-red-snapper-fish", 45.0);
        BASE_PRICES.put("silver-salmon-void-fish", 45.0);
        BASE_PRICES.put("silver-woodskip-fish", 45.0);
        BASE_PRICES.put("silver-sturgeon-fish", 45.0);
        BASE_PRICES.put("silver-blue-jellyfish-fish", 45.0);
        BASE_PRICES.put("silver-pink-jellyfish", 45.0);

        // Golden (Epic): 9000
        BASE_PRICES.put("golden-pike-fish", 9000.0);
        BASE_PRICES.put("golden-gold-fish", 9000.0);
        BASE_PRICES.put("golden-perch-fish", 9000.0);
        BASE_PRICES.put("golden-mullet-fish", 9000.0);
        BASE_PRICES.put("golden-sardine-fish", 9000.0);
        BASE_PRICES.put("golden-carp-fish", 9000.0);
        BASE_PRICES.put("golden-catfish-fish", 9000.0);
        BASE_PRICES.put("golden-octopus-fish", 9000.0);
        BASE_PRICES.put("golden-sunfish-fish", 9000.0);
        BASE_PRICES.put("golden-red-snapper-fish", 9000.0);
        BASE_PRICES.put("golden-salmon-void-fish", 9000.0);
        BASE_PRICES.put("golden-woodskip-fish", 9000.0);
        BASE_PRICES.put("golden-sturgeon-fish", 9000.0);
        BASE_PRICES.put("golden-blue-jellyfish-fish", 9000.0);
        BASE_PRICES.put("golden-pink-jellyfish", 9000.0);
        BASE_PRICES.put("golden-tuna-fish", 9000.0);

        // Legendary (Amethyst + special): 25000
        BASE_PRICES.put("amethyst-blue-jellyfish", 25000.0);
        BASE_PRICES.put("amethyst-carp-fish", 25000.0);
        BASE_PRICES.put("amethyst-catfish-fish", 25000.0);
        BASE_PRICES.put("amethyst-gold-fish", 25000.0);
        BASE_PRICES.put("amethyst-golden-fish", 25000.0);
        BASE_PRICES.put("amethyst-mullet-fish", 25000.0);
        BASE_PRICES.put("amethyst-octopus-fish", 25000.0);
        BASE_PRICES.put("amethyst-perch-fish", 25000.0);
        BASE_PRICES.put("amethyst-pike-fish", 25000.0);
        BASE_PRICES.put("amethyst-pink-jellyfish", 25000.0);
        BASE_PRICES.put("amethyst-red-snapper-fish", 25000.0);
        BASE_PRICES.put("amethyst-salmon-void-fish", 25000.0);
        BASE_PRICES.put("amethyst-sardine-fish", 25000.0);
        BASE_PRICES.put("amethyst-sturgeon-fish", 25000.0);
        BASE_PRICES.put("amethyst-sunfish-fish", 25000.0);
        BASE_PRICES.put("amethyst-tuna-fish", 25000.0);
        BASE_PRICES.put("amethyst-woodskip-fish", 25000.0);
        BASE_PRICES.put("rainbow-fish", 25000.0);
        BASE_PRICES.put("golden-fish", 25000.0);
        BASE_PRICES.put("golden-fish-gold-star", 25000.0);
        BASE_PRICES.put("golden-fish-silver-star", 25000.0);
        BASE_PRICES.put("radioactive-fish", 25000.0);
    }

    // Prestige money multipliers — only specific prestiges defined, interpolate between
    private static final int[]    MULT_LEVELS = {10,11,13,15,17,19,21,23,25,27,29,31,33,35,37,39,41,43,45,47,49,50};
    private static final double[] MULT_VALUES = {0.374,0.410,0.478,0.530,0.580,0.593,0.606,0.620,0.625,0.630,0.650,1.248,1.619,1.990,2.240,2.490,2.755,3.179,3.602,3.670,3.738,3.772};

    public static double getPrestigeMultiplier(int prestigeLevel) {
        if (prestigeLevel < 10) return 0.374; // below p10, use p10 rate
        if (prestigeLevel >= 50) return 3.772;
        // Find surrounding defined levels and interpolate
        for (int i = 0; i < MULT_LEVELS.length - 1; i++) {
            if (prestigeLevel >= MULT_LEVELS[i] && prestigeLevel < MULT_LEVELS[i + 1]) {
                double t = (double)(prestigeLevel - MULT_LEVELS[i]) / (MULT_LEVELS[i + 1] - MULT_LEVELS[i]);
                return MULT_VALUES[i] + t * (MULT_VALUES[i + 1] - MULT_VALUES[i]);
            }
        }
        return 3.772;
    }

    private static final double SELL_TAX = 0.87; // 13% server sell tax

    // P40+ sell multiplier bonus added in server update
    private static final double P40_SELL_MULTI = 1.5;

    public static double calculateFishValue(String customItem, double size, double weight, int prestigeLevel) {
        double basePrice = BASE_PRICES.getOrDefault(customItem, 15.0);
        double multiplier = getPrestigeMultiplier(prestigeLevel);
        double sellMulti = prestigeLevel >= 40 ? P40_SELL_MULTI : 1.0;
        return basePrice * (weight + size) * multiplier * SELL_TAX * sellMulti;
    }
}
