package ru.mcrealworld.netheritemobs.model;

import java.util.List;

public record EquipmentSlotRule(
        double chance,
        double enchantChance,
        List<WeightedItemOption> items
) {
    public boolean isEmpty() {
        return items == null || items.isEmpty() || chance <= 0.0;
    }
}
