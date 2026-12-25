package ru.mcrealworld.netheritemobs.model;

import java.util.List;

public record EnchantPool(
        String id,
        int minEnchants,
        int maxEnchants,
        List<EnchantRule> rules
) {
}
