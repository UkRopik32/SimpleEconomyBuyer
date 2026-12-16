package com.example.economy;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.Map;

public class BuyerGuiHolder implements InventoryHolder {

    private Inventory inventory;
    private String currentCategory; // null = главное меню
    private final Map<Integer, String> slotToCategory = new HashMap<>();

    public void setInventory(Inventory inventory) { this.inventory = inventory; }
    @Override public Inventory getInventory() { return inventory; }

    public String getCurrentCategory() { return currentCategory; }
    public void setCurrentCategory(String currentCategory) { this.currentCategory = currentCategory; }

    public Map<Integer, String> getSlotToCategory() { return slotToCategory; }
}
