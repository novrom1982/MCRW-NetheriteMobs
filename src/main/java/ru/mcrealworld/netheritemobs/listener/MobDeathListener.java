package ru.mcrealworld.netheritemobs.listener;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import ru.mcrealworld.netheritemobs.config.ConfigManager;
import ru.mcrealworld.netheritemobs.config.LangManager;
import ru.mcrealworld.netheritemobs.model.MobProfile;
import ru.mcrealworld.netheritemobs.model.SpecialDropRule;
import ru.mcrealworld.netheritemobs.service.GearGeneratorService;
import ru.mcrealworld.netheritemobs.service.MobEliteService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class MobDeathListener implements Listener {

    private static final EquipmentSlot[] TRACKED_SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET,
            EquipmentSlot.HAND,
            EquipmentSlot.OFF_HAND
    };

    private final ConfigManager config;
    private final LangManager lang;
    private final GearGeneratorService gearGenerator;

    public MobDeathListener(ConfigManager config, LangManager lang, GearGeneratorService gearGenerator) {
        this.config = config;
        this.lang = lang;
        this.gearGenerator = gearGenerator;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        PersistentDataContainer pdc = entity.getPersistentDataContainer();

        String profileId = pdc.get(MobEliteService.PROFILE_KEY, PersistentDataType.STRING);
        if (profileId == null) return;

        MobProfile profile = config.getMobProfile(profileId);
        if (profile == null) return;

        if (profile.disableDrops()) {
            event.getDrops().clear();
            event.setDroppedExp(0);
            return;
        }


        boolean specialLoot = pdc.getOrDefault(MobEliteService.SPECIAL_LOOT_KEY, PersistentDataType.BYTE, (byte) 0) == 1;

        if (config.getExpMultiplier() > 1.0 && event.getDroppedExp() > 0) {
            event.setDroppedExp((int) Math.round(event.getDroppedExp() * config.getExpMultiplier()));
        }

        Player killer = entity.getKiller();
        int lootingLevel = 0;
        if (killer != null) {
            ItemStack weapon = killer.getInventory().getItemInMainHand();
            lootingLevel = weapon.getEnchantmentLevel(Enchantment.LOOTING);
        }

        double lootingBonus = lootingLevel * config.getLootingBonusPerLevel();
        ThreadLocalRandom random = ThreadLocalRandom.current();

        // 1. Выпадение одного случайного трофея из надетой экипировки с побитой прочностью
        double baseChance = specialLoot ? config.getSpecialLootDropChance() : profile.singleItemDropChance();
        if (baseChance > 0.0 && random.nextDouble(100.0) < (baseChance + lootingBonus)) {
            List<ItemStack> wornItems = collectWornItems(entity, profile);
            if (!wornItems.isEmpty()) {
                ItemStack chosen = wornItems.get(random.nextInt(wornItems.size()));
                event.getDrops().add(gearGenerator.prepareTrophyDrop(chosen));
            }
        }

        // 2. Уникальные именные артефакты (например, Трезубец Посейдона)
        for (SpecialDropRule special : profile.specialDrops()) {
            if (random.nextDouble(100.0) < (special.chance() + (lootingBonus * 0.25))) {
                ItemStack artifact = gearGenerator.createSpecialDrop(special);
                event.getDrops().add(artifact);

                if (special.announce() && killer != null) {
                    Component itemComp = artifact.displayName();
                    Bukkit.broadcast(lang.get(
                            "commands.artifact-announce",
                            Placeholder.unparsed("player", killer.getName()),
                            Placeholder.component("item", itemComp)
                    ));
                }
            }
        }
    }

    private List<ItemStack> collectWornItems(LivingEntity entity, MobProfile profile) {
        EntityEquipment eq = entity.getEquipment();
        if (eq == null) return List.of();

        List<ItemStack> list = new ArrayList<>();
        for (EquipmentSlot slot : TRACKED_SLOTS) {
            if (!profile.equipment().containsKey(slot)) continue;
            ItemStack item = eq.getItem(slot);
            if (!item.getType().isAir()) {
                list.add(item);
            }
        }
        return list;
    }
}
