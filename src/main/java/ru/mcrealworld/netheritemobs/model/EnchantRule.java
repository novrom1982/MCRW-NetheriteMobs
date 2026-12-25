package ru.mcrealworld.netheritemobs.model;

import org.bukkit.enchantments.Enchantment;

public record EnchantRule(
        Enchantment enchantment,
        int minLevel,
        int maxLevel,
        int weight
) {
}
