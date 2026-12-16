package com.example.economy;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class SimpleEconomyBuyer extends JavaPlugin {

    private Database db;
    private EconomyManager economyManager;
    private BuyerManager buyerManager;

    private final Map<String, Double> prices = new HashMap<>();
    private final Map<String, Category> categories = new LinkedHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadPricesAndCategories();

        try {
            db = new Database(new File(getDataFolder(), "economy.db"), getLogger());
        } catch (SQLException e) {
            getLogger().severe("Не удалось открыть SQLite: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        economyManager = new EconomyManager(this, db);
        buyerManager = new BuyerManager(this, db);

        if (getServer().getPluginManager().getPlugin("Vault") != null) {
            getServer().getServicesManager().register(
                    Economy.class, economyManager, this, ServicePriority.Normal);
            getLogger().info("Vault-интеграция активна.");
        } else {
            getLogger().warning("Vault не найден — плагин работает без него.");
        }

        getServer().getPluginManager().registerEvents(new BuyerListener(this), this);
        getLogger().info("SimpleEconomyBuyer включён.");
    }

    @Override
    public void onDisable() {
        if (db != null) db.close();
    }

    private void loadPricesAndCategories() {
        prices.clear();
        categories.clear();

        var catSection = getConfig().getConfigurationSection("categories");
        if (catSection != null && !catSection.getKeys(false).isEmpty()) {
            for (String catId : catSection.getKeys(false)) {
                String name = catSection.getString(catId + ".name", catId);
                Material icon = Material.matchMaterial(catSection.getString(catId + ".icon", "CHEST"));
                if (icon == null) icon = Material.CHEST;

                var matsSection = catSection.getConfigurationSection(catId + ".materials");
                if (matsSection == null) continue;

                Map<String, Double> catMats = new LinkedHashMap<>();
                for (String matName : matsSection.getKeys(false)) {
                    double price = matsSection.getDouble(matName);
                    String upper = matName.toUpperCase();
                    catMats.put(upper, price);
                    prices.put(upper, price);
                }
                categories.put(catId, new Category(name, icon, catMats));
            }
        } else {
            // Фолбэк на плоский формат prices:
            var pricesSection = getConfig().getConfigurationSection("prices");
            if (pricesSection != null) {
                Map<String, Double> catMats = new LinkedHashMap<>();
                for (String key : pricesSection.getKeys(false)) {
                    double price = pricesSection.getDouble(key);
                    String upper = key.toUpperCase();
                    catMats.put(upper, price);
                    prices.put(upper, price);
                }
                categories.put("all", new Category("§eВсе предметы", Material.CHEST, catMats));
            }
        }
    }

    public Map<String, Double> getPrices() { return prices; }
    public Map<String, Category> getCategories() { return categories; }
    public EconomyManager getEconomyManager() { return economyManager; }
    public BuyerManager getBuyerManager() { return buyerManager; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Только для игроков.");
            return true;
        }

        switch (command.getName().toLowerCase()) {
            case "bal" -> {
                double bal = economyManager.getBalance(player.getUniqueId());
                player.sendMessage("§aВаш баланс: §e" + String.format("%.2f", bal) + " монет");
                return true;
            }
            case "b" -> {
                if (args.length > 0) {
                    if (args[0].equalsIgnoreCase("sell")) { sellAll(player); return true; }
                    if (args[0].equalsIgnoreCase("top"))  { showTop(player);  return true; }
                }
                BuyerGui.openMainMenu(player, this);
                return true;
            }
            case "blevel" -> {
                int level = buyerManager.getPlayerLevel(player.getUniqueId());
                int xp = buyerManager.getPlayerXp(player.getUniqueId());
                int needed = buyerManager.getXpNeededForLevel(level);
                double mult = buyerManager.getPlayerMultiplier(player.getUniqueId());
                player.sendMessage("§6Уровень скупщика: §e" + level);
                player.sendMessage("§7Опыт: §f" + xp + " §7/ §f" + needed);
                player.sendMessage("§7Множитель цены: §f" + String.format("%.2f", mult) + "x");
                return true;
            }
        }
        return false;
    }

    private void showTop(Player player) {
        List<Map.Entry<UUID, Double>> top = db.getTopEarners(10);
        player.sendMessage("§6§l━━━━━ Топ продавцов ━━━━━");
        if (top.isEmpty()) {
            player.sendMessage("§7Пока никто ничего не продавал.");
            player.sendMessage("§6§l━━━━━━━━━━━━━━━━━━━━");
            return;
        }
        int i = 1;
        for (Map.Entry<UUID, Double> entry : top) {
            String name = Bukkit.getOfflinePlayer(entry.getKey()).getName();
            if (name == null) name = "Неизвестный";
            player.sendMessage("§e" + i + ". §f" + name + " §7— §a" +
                    String.format("%.2f", entry.getValue()) + " монет");
            i++;
        }
        player.sendMessage("§6§l━━━━━━━━━━━━━━━━━━━━");
    }

    private void sellAll(Player player) {
        Map<Material, Integer> soldByType = new HashMap<>();
        Map<Material, Double> earnedByType = new HashMap<>();
        int totalSold = 0;
        double totalEarned = 0;

        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null) continue;
            Material mat = item.getType();
            if (!prices.containsKey(mat.name())) continue;
            double price = buyerManager.getEffectivePrice(mat, player);
            double earned = price * item.getAmount();
            totalSold += item.getAmount();
            totalEarned += earned;
            soldByType.merge(mat, item.getAmount(), Integer::sum);
            earnedByType.merge(mat, earned, Double::sum);
        }

        if (totalSold == 0) {
            player.sendMessage("§cНет предметов для продажи.");
            return;
        }

        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && prices.containsKey(item.getType().name())) item.setAmount(0);
        }

        economyManager.addBalance(player.getUniqueId(), totalEarned);
        for (Map.Entry<Material, Integer> entry : soldByType.entrySet()) {
            buyerManager.recordSale(player, entry.getKey(), entry.getValue(),
                    earnedByType.get(entry.getKey()));
        }
        player.sendMessage("§aПродано §e" + totalSold + " §aпредметов на сумму §e" +
                String.format("%.2f", totalEarned) + " §aмонет.");
    }
}
