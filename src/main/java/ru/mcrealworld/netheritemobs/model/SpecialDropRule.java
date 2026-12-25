package ru.mcrealworld.netheritemobs.model;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;

import java.util.List;
import java.util.Map;

public record SpecialDropRule(
        String id,
        double chance,
        boolean announce,
        Material material,
        double minDurabilityPercent,
        double maxDurabilityPercent,
        String miniMessageName,
        List<String> miniMessageLore,
        Map<Enchantment, Integer> enchants
) {
}
