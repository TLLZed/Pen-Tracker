package com.pentracker.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import java.util.*;

public class InventoryScanner {

    public static class InventoryRow {
        public String label;
        public int quantity;
        public double baseMoneyEach;
        public double baseShardEach;
        public boolean hasShards;
        public double totalMoney;
        public double totalShards;
    }

    private final ConfigManager configManager;

    public InventoryScanner(ConfigManager configManager) {
        this.configManager = configManager;
    }

    public List<InventoryRow> scan(int prestigeLevel) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return Collections.emptyList();

        TomlParser.PrestigeConfig prestige = configManager.getPrestige(prestigeLevel);
        Map<String, InventoryRow> rowMap = new LinkedHashMap<>();

        for (int i = 0; i < client.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = client.player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;

            String minecraftId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            String displayName = stack.getHoverName().getString();

            Optional<TomlParser.ItemConfig> itemConfigOpt = configManager.findItem(minecraftId, displayName);
            if (itemConfigOpt.isEmpty()) continue;

            TomlParser.ItemConfig itemConfig = itemConfigOpt.get();
            InventoryRow row = rowMap.computeIfAbsent(itemConfig.id, k -> {
                InventoryRow r = new InventoryRow();
                r.label = itemConfig.label;
                r.baseMoneyEach = itemConfig.baseMoney;
                r.baseShardEach = itemConfig.baseShards;
                r.hasShards = itemConfig.baseShards > 0;
                return r;
            });
            row.quantity += stack.getCount();
        }

        List<InventoryRow> rows = new ArrayList<>(rowMap.values());
        for (InventoryRow row : rows) {
            row.totalMoney = row.baseMoneyEach * (1.0 + prestige.moneyBonusPercent / 100.0) * row.quantity;
            row.totalShards = row.hasShards ? row.baseShardEach * prestige.shardMultiplier * row.quantity : 0;
        }

        rows.sort((a, b) -> Double.compare(b.totalMoney, a.totalMoney));
        return rows;
    }

    public static double[] getTotals(List<InventoryRow> rows) {
        double money = 0, shards = 0;
        for (InventoryRow r : rows) { money += r.totalMoney; shards += r.totalShards; }
        return new double[]{money, shards};
    }
}
