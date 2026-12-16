package com.example.economy;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class BuyerGui {

    public static void openMainMenu(Player player, SimpleEconomyBuyer plugin) {
        Map<String, Category> categories = plugin.getCategories();
        int size = Math.max(9, Math.min(54, ((categories.size() + 8) / 9) * 9));

        BuyerGuiHolder holder = new BuyerGuiHolder();
        Inventory inv = Bukkit.createInventory(holder, size, "§8Скупщик — категории");
        holder.setInventory(inv);
        holder.setCurrentCategory(null);

        int slot = 0;
        for (Map.Entry<String, Category> entry : categories.entrySet()) {
            if (slot >= size) break;
            Category cat = entry.getValue();

            ItemStack item = new ItemStack(cat.icon());
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(cat.name());
                List<String> lore = new ArrayList<>();
                lore.add("§7Предметов: §f" + cat.materials().size());
                lore.add("");
                lore.add("§eНажмите для открытия");
                meta.setLore(lore);
                item.setItemMeta(meta);
            }
            inv.setItem(slot, item);
            holder.getSlotToCategory().put(slot, entry.getKey());
            slot++;
        }
        player.openInventory(inv);
    }

    public static void openCategory(Player player, SimpleEconomyBuyer plugin, String categoryId) {
        Category cat = plugin.getCategories().get(categoryId);
        if (cat == null) return;

        int rows = (cat.materials().size() + 1 + 8) / 9;
        int size = Math.max(9, Math.min(54, rows * 9));

        BuyerGuiHolder holder = new BuyerGuiHolder();
        Inventory inv = Bukkit.createInventory(holder, size, "§8" + cat.name());
        holder.setInventory(inv);
        holder.setCurrentCategory(categoryId);

        int matSlots = size - 1;
        int idx = 0;
        for (String matName : cat.materials().keySet()) {
            if (idx >= matSlots) break;
            Material material = Material.matchMaterial(matName);
            if (material == null) continue;

            double base = cat.materials().get(matName);
            double globalMult = plugin.getBuyerManager().getGlobalMultiplier(material);
            double playerMult = plugin.getBuyerManager().getPlayerMultiplier(player.getUniqueId());
            double effective = base * globalMult * playerMult;

            ItemStack item = new ItemStack(material);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName("§e" + material.name());
                List<String> lore = new ArrayList<>();
                lore.add("§7База: §f" + base + " §8| §7рынок: §f" + String.format("%.2f", globalMult)
                        + "x §8| §7уровень: §f" + String.format("%.2f", playerMult) + "x");
                lore.add("§aИтог: §e" + String.format("%.2f", effective) + " §aмонет/шт.");
                lore.add("");
                lore.add("§7ЛКМ — продать всё из инвентаря");
                meta.setLore(lore);
                item.setItemMeta(meta);
            }
            inv.setItem(idx++, item);
        }

        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        if (backMeta != null) {
            backMeta.setDisplayName("§c← Назад к категориям");
            back.setItemMeta(backMeta);
        }
        inv.setItem(size - 1, back);

        player.openInventory(inv);
    }
}
