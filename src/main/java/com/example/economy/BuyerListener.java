package com.example.economy;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public class BuyerListener implements Listener {

    private final SimpleEconomyBuyer plugin;

    public BuyerListener(SimpleEconomyBuyer plugin) { this.plugin = plugin; }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory topInv = event.getView().getTopInventory();
        if (!(topInv.getHolder() instanceof BuyerGuiHolder holder)) return;

        // Отменяем любые манипуляции с предметами, пока открыто меню скупщика
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;

        // Дальше обрабатываем ТОЛЬКО клики внутри нашего GUI (не в инвентаре игрока)
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(topInv)) {
            return;
        }

        int rawSlot = event.getRawSlot();

        // Главное меню → выбор категории
        if (holder.getCurrentCategory() == null) {
            String catId = holder.getSlotToCategory().get(rawSlot);
            if (catId != null) BuyerGui.openCategory(player, plugin, catId);
            return;
        }

        // Кнопка "Назад" — последний слот
        if (rawSlot == topInv.getSize() - 1) {
            BuyerGui.openMainMenu(player, plugin);
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;
        Material material = clicked.getType();

        if (!plugin.getPrices().containsKey(material.name())) return;
        sellMaterial(player, material);
    }

    private void sellMaterial(Player player, Material material) {
        int totalSold = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == material) totalSold += item.getAmount();
        }
        if (totalSold == 0) {
            player.sendMessage("§cУ вас нет §e" + material.name() + "§c в инвентаре.");
            return;
        }

        double price = plugin.getBuyerManager().getEffectivePrice(material, player);
        double totalEarned = price * totalSold;

        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == material) item.setAmount(0);
        }

        plugin.getEconomyManager().addBalance(player.getUniqueId(), totalEarned);
        plugin.getBuyerManager().recordSale(player, material, totalSold, totalEarned);

        player.sendMessage("§aПродано §e" + totalSold + " шт. §aна сумму §e" +
                String.format("%.2f", totalEarned) + " §aмонет.");
        player.closeInventory();
    }
}
