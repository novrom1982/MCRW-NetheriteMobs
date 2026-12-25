package ru.mcrealworld.netheritemobs.model;

import org.bukkit.Material;

public record WeightedItemOption(
        Material material,
        String poolId,
        int weight
) {
}
