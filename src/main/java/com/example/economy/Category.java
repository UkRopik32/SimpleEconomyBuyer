package com.example.economy;

import org.bukkit.Material;

import java.util.Map;

public record Category(String name, Material icon, Map<String, Double> materials) {}
