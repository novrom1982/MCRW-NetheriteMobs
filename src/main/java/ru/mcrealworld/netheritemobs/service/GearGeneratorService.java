package ru.mcrealworld.netheritemobs.service;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import ru.mcrealworld.netheritemobs.config.ConfigManager;
import ru.mcrealworld.netheritemobs.config.LangManager;
import ru.mcrealworld.netheritemobs.model.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class GearGeneratorService {

    private final ConfigManager config;
    private final LangManager lang;

    public GearGeneratorService(ConfigManager config, LangManager lang) {
        this.config = config;
        this.lang = lang;
    }

    public ItemStack generateSlotItem(EquipmentSlotRule rule, boolean specialLoot) {
        return generateSlotItem(rule, specialLoot, null);
    }

    public ItemStack generateSlotItem(EquipmentSlotRule rule, boolean specialLoot, ArmorTrim sharedTrim) {
        if (rule == null || rule.isEmpty()) {
            return null;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextDouble(100.0) >= rule.chance()) {
            return null;
        }

        WeightedItemOption chosen = pickWeightedItem(rule.items(), random);
        if (chosen == null) {
            return null;
        }

        ItemStack item = new ItemStack(chosen.material());
        applyRemainingDurabilityPercent(item, config.getSpawnDurabilityMin(), config.getSpawnDurabilityMax(), random);

        boolean shouldEnchant = specialLoot || (random.nextDouble(100.0) < rule.enchantChance());
        if (shouldEnchant && !chosen.poolId().isEmpty()) {
            EnchantPool pool = config.getEnchantPool(chosen.poolId());
            if (pool != null) {
                applyRandomEnchants(item, pool, specialLoot, random);
            }
        }

        applyArmorTrim(item, sharedTrim, specialLoot);
        return item;
    }

    public ArmorTrim createRandomArmorTrim() {
        if (!config.isArmorTrimsEnabled() || config.getTrimPatterns().isEmpty() || config.getTrimMaterials().isEmpty()) {
            return null;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        var pattern = config.getTrimPatterns().get(random.nextInt(config.getTrimPatterns().size()));
        var material = config.getTrimMaterials().get(random.nextInt(config.getTrimMaterials().size()));
        return new ArmorTrim(material, pattern);
    }

    public void applyArmorTrim(ItemStack item, ArmorTrim sharedTrim, boolean specialLoot) {
        if (!config.isArmorTrimsEnabled()) return;
        ItemMeta meta = item.getItemMeta();
        if (!(meta instanceof ArmorMeta armorMeta)) return;

        ThreadLocalRandom random = ThreadLocalRandom.current();
        double chance = specialLoot ? config.getArmorTrimSpecialChance() : config.getArmorTrimChance();
        if (random.nextDouble(100.0) >= chance) return;

        ArmorTrim trim = (sharedTrim != null) ? sharedTrim : createRandomArmorTrim();
        if (trim != null) {
            armorMeta.setTrim(trim);
            item.setItemMeta(armorMeta);
        }
    }
    public ItemStack prepareTrophyDrop(ItemStack wornItem) {
        ItemStack trophy = wornItem.clone();
        applyRemainingDurabilityPercent(trophy, config.getDropDurabilityMin(), config.getDropDurabilityMax(), ThreadLocalRandom.current());
        return trophy;
    }

    public ItemStack createSpecialDrop(SpecialDropRule rule) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        ItemStack item = new ItemStack(rule.material());
        applyRemainingDurabilityPercent(item, rule.minDurabilityPercent(), rule.maxDurabilityPercent(), random);

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (rule.miniMessageName() != null && !rule.miniMessageName().isEmpty()) {
                Component display = lang.parse(rule.miniMessageName())
                        .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
                meta.displayName(display);
            }
            if (rule.miniMessageLore() != null && !rule.miniMessageLore().isEmpty()) {
                List<Component> loreComponents = new ArrayList<>(rule.miniMessageLore().size());
                for (String line : rule.miniMessageLore()) {
                    loreComponents.add(lang.parse(line)
                            .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
                }
                meta.lore(loreComponents);
            }
            for (Map.Entry<Enchantment, Integer> entry : rule.enchants().entrySet()) {
                meta.addEnchant(entry.getKey(), entry.getValue(), true);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private void applyRandomEnchants(ItemStack item, EnchantPool pool, boolean specialLoot, ThreadLocalRandom random) {
        List<EnchantRule> candidates = new ArrayList<>();
        for (EnchantRule rule : pool.rules()) {
            if (!config.getExcludedEnchants().contains(rule.enchantment())) {
                candidates.add(rule);
            }
        }
        if (candidates.isEmpty()) return;

        int targetCount = random.nextInt(pool.minEnchants(), pool.maxEnchants() + 1);
        List<Enchantment> applied = new ArrayList<>();

        for (int i = 0; i < targetCount && !candidates.isEmpty(); i++) {
            EnchantRule picked = pickWeightedEnchant(candidates, random);
            if (picked == null) break;
            candidates.remove(picked);

            Enchantment ench = picked.enchantment();
            boolean conflicts = false;
            for (Enchantment existing : applied) {
                if (existing.equals(ench) || existing.conflictsWith(ench)) {
                    conflicts = true;
                    break;
                }
            }
            if (conflicts) {
                i--;
                continue;
            }

            int level;
            if (specialLoot && picked.maxLevel() > 1) {
                level = random.nextInt(config.getSpecialLootMinLevel(), config.getSpecialLootMaxLevel() + 1);
            } else {
                level = (picked.minLevel() >= picked.maxLevel())
                        ? picked.minLevel()
                        : random.nextInt(picked.minLevel(), picked.maxLevel() + 1);
            }

            item.addUnsafeEnchantment(ench, level);
            applied.add(ench);
        }
    }

    public void applyRemainingDurabilityPercent(ItemStack item, double minPercent, double maxPercent, ThreadLocalRandom random) {
        ItemMeta meta = item.getItemMeta();
        if (!(meta instanceof Damageable damageable)) return;

        int maxDurability = item.getType().getMaxDurability();
        if (maxDurability <= 0) return;

        double remainingPercent = (minPercent >= maxPercent)
                ? minPercent
                : random.nextDouble(minPercent, maxPercent);
        remainingPercent = Math.max(1.0, Math.min(100.0, remainingPercent));

        int remainingPoints = Math.max(1, (int) Math.round(maxDurability * (remainingPercent / 100.0)));
        int damage = Math.max(0, maxDurability - remainingPoints);

        damageable.setDamage(damage);
        item.setItemMeta(damageable);
    }

    private WeightedItemOption pickWeightedItem(List<WeightedItemOption> items, ThreadLocalRandom random) {
        int totalWeight = 0;
        for (WeightedItemOption opt : items) {
            totalWeight += Math.max(1, opt.weight());
        }
        if (totalWeight <= 0) return null;

        int roll = random.nextInt(totalWeight);
        int current = 0;
        for (WeightedItemOption opt : items) {
            current += Math.max(1, opt.weight());
            if (roll < current) {
                return opt;
            }
        }
        return items.getLast();
    }

    private EnchantRule pickWeightedEnchant(List<EnchantRule> rules, ThreadLocalRandom random) {
        int totalWeight = 0;
        for (EnchantRule r : rules) {
            totalWeight += Math.max(1, r.weight());
        }
        if (totalWeight <= 0) return null;

        int roll = random.nextInt(totalWeight);
        int current = 0;
        for (EnchantRule r : rules) {
            current += Math.max(1, r.weight());
            if (roll < current) {
                return r;
            }
        }
        return rules.getLast();
    }
}
