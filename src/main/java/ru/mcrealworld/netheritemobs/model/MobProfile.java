package ru.mcrealworld.netheritemobs.model;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Rabbit;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.List;
import java.util.Map;
import java.util.Set;

public record MobProfile(
        String id,
        boolean enabled,
        EntityType entityType,
        double spawnChance,
        boolean disableDrops,
        Set<String> worlds,
        Set<CreatureSpawnEvent.SpawnReason> spawnReasons,
        Material requireEnchantedMainhand,
        Rabbit.Type rabbitType,
        String customName,
        boolean showNameAlways,
        ParticleAuraConfig particleAura,
        Double health,
        Double damage,
        Double armor,
        Double movementSpeed,
        Double knockbackResistance,
        Double followRange,
        Map<EquipmentSlot, EquipmentSlotRule> equipment,
        double singleItemDropChance,
        List<SpecialDropRule> specialDrops
) {
}
