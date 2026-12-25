package ru.mcrealworld.netheritemobs.config;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Rabbit;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import ru.mcrealworld.netheritemobs.NetheriteMobsPlugin;
import ru.mcrealworld.netheritemobs.model.*;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;

import java.io.File;
import java.util.*;

public final class ConfigManager {

    private static final List<String> DEFAULT_MOB_FILES = List.of(
            "zombie.yml",
            "zombie_villager.yml",
            "husk.yml",
            "skeleton.yml",
            "stray.yml",
            "parched.yml",
            "drowned.yml",
            "vindicator.yml",
            "killer_bunny.yml"
    );

    private final NetheriteMobsPlugin plugin;
    private final Registry<Enchantment> enchantmentRegistry;

    private String language;
    private boolean logSpawns;
    private Set<CreatureSpawnEvent.SpawnReason> globalSpawnReasons;

    private double spawnDurabilityMin;
    private double spawnDurabilityMax;
    private double dropDurabilityMin;
    private double dropDurabilityMax;
    private double lootingBonusPerLevel;
    private double expMultiplier;

    private boolean specialLootEnabled;
    private double specialLootChance;
    private double specialLootDropChance;
    private int specialLootMinLevel;
    private int specialLootMaxLevel;
    private NamedTextColor specialLootGlowColor;
    private Set<Enchantment> excludedEnchants;

    private final Registry<TrimPattern> trimPatternRegistry = RegistryAccess.registryAccess().getRegistry(RegistryKey.TRIM_PATTERN);
    private final Registry<TrimMaterial> trimMaterialRegistry = RegistryAccess.registryAccess().getRegistry(RegistryKey.TRIM_MATERIAL);

    private boolean specialAuraEnabled;
    private int specialAuraCount;
    private long specialAuraInterval;
    private double specialAuraRadiusXz;
    private double specialAuraRadiusY;
    private List<Particle> specialAuraParticles = List.of();

    private boolean armorTrimsEnabled;
    private double armorTrimChance;
    private double armorTrimSpecialChance;
    private boolean sameTrimPerMob;
    private List<TrimPattern> trimPatterns = List.of();
    private List<TrimMaterial> trimMaterials = List.of();


    private final Map<String, EnchantPool> enchantPools = new HashMap<>();
    private final Map<String, MobProfile> mobProfiles = new LinkedHashMap<>();

    public ConfigManager(NetheriteMobsPlugin plugin) {
        this.plugin = plugin;
        this.enchantmentRegistry = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);
    }

    public void reload() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        YamlConfiguration cfg = (YamlConfiguration) plugin.getConfig();

        this.language = cfg.getString("language", "ru_RU");
        this.logSpawns = cfg.getBoolean("settings.log-spawns", true);

        this.globalSpawnReasons = parseSpawnReasons(cfg.getStringList("settings.allowed-spawn-reasons"));
        this.spawnDurabilityMin = cfg.getDouble("settings.spawn-durability-percent.min", 65.0);
        this.spawnDurabilityMax = cfg.getDouble("settings.spawn-durability-percent.max", 90.0);
        this.dropDurabilityMin = cfg.getDouble("settings.drop-durability-percent.min", 5.0);
        this.dropDurabilityMax = cfg.getDouble("settings.drop-durability-percent.max", 20.0);
        this.lootingBonusPerLevel = cfg.getDouble("settings.looting-bonus-per-level", 1.5);
        this.expMultiplier = cfg.getDouble("settings.exp-multiplier", 3.0);

        this.specialLootEnabled = cfg.getBoolean("special-loot.enabled", true);
        this.specialLootChance = cfg.getDouble("special-loot.chance", 5.0);
        this.specialLootDropChance = cfg.getDouble("special-loot.drop-chance", 35.0);
        this.specialLootMinLevel = cfg.getInt("special-loot.min-level", 5);
        this.specialLootMaxLevel = cfg.getInt("special-loot.max-level", 8);
        this.specialLootGlowColor = parseGlowColor(cfg.getString("special-loot.glow-color", "LIGHT_PURPLE"));

        this.excludedEnchants = new HashSet<>();
        for (String key : cfg.getStringList("special-loot.excluded-enchants")) {
            Enchantment ench = resolveEnchantment(key);
            if (ench != null) {
                excludedEnchants.add(ench);
            }
        }

        this.specialAuraEnabled = cfg.getBoolean("special-loot.particle-aura.enabled", true);
        this.specialAuraCount = cfg.getInt("special-loot.particle-aura.count", 6);
        this.specialAuraInterval = cfg.getLong("special-loot.particle-aura.interval-ticks", 10L);
        this.specialAuraRadiusXz = cfg.getDouble("special-loot.particle-aura.radius-xz", 0.7);
        this.specialAuraRadiusY = cfg.getDouble("special-loot.particle-aura.radius-y", 0.9);
        List<Particle> auraList = new ArrayList<>();
        for (String pName : cfg.getStringList("special-loot.particle-aura.particles")) {
            try {
                auraList.add(Particle.valueOf(pName.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("Unknown special-loot particle: " + pName);
            }
        }
        this.specialAuraParticles = List.copyOf(auraList);

        this.armorTrimsEnabled = cfg.getBoolean("armor-trims.enabled", true);
        this.armorTrimChance = cfg.getDouble("armor-trims.chance", 75.0);
        this.armorTrimSpecialChance = cfg.getDouble("armor-trims.special-loot-chance", 100.0);
        this.sameTrimPerMob = cfg.getBoolean("armor-trims.same-trim-per-mob", true);

        List<TrimPattern> patterns = new ArrayList<>();
        for (String keyRaw : cfg.getStringList("armor-trims.patterns")) {
            NamespacedKey key = NamespacedKey.fromString(keyRaw.toLowerCase(Locale.ROOT));
            if (key != null) {
                TrimPattern p = trimPatternRegistry.get(key);
                if (p != null) patterns.add(p);
            }
        }
        this.trimPatterns = List.copyOf(patterns);

        List<TrimMaterial> materials = new ArrayList<>();
        for (String keyRaw : cfg.getStringList("armor-trims.materials")) {
            NamespacedKey key = NamespacedKey.fromString(keyRaw.toLowerCase(Locale.ROOT));
            if (key != null) {
                TrimMaterial m = trimMaterialRegistry.get(key);
                if (m != null) materials.add(m);
            }
        }
        this.trimMaterials = List.copyOf(materials);

        loadEnchantmentPools(cfg.getConfigurationSection("enchantment-pools"));
        loadMobProfiles();
    }

    private void loadEnchantmentPools(ConfigurationSection root) {
        enchantPools.clear();
        if (root == null) return;

        for (String poolId : root.getKeys(false)) {
            ConfigurationSection sec = root.getConfigurationSection(poolId);
            if (sec == null) continue;

            int minEnchants = sec.getInt("min-enchants", 1);
            int maxEnchants = sec.getInt("max-enchants", 3);
            List<EnchantRule> rules = new ArrayList<>();

            ConfigurationSection enchSec = sec.getConfigurationSection("enchants");
            if (enchSec != null) {
                for (String enchName : enchSec.getKeys(false)) {
                    Enchantment enchantment = resolveEnchantment(enchName);
                    if (enchantment == null) {
                        plugin.getLogger().warning("Unknown enchantment '" + enchName + "' in pool '" + poolId + "'");
                        continue;
                    }
                    int min = enchSec.getInt(enchName + ".min", 1);
                    int max = enchSec.getInt(enchName + ".max", 1);
                    int weight = enchSec.getInt(enchName + ".weight", 10);
                    rules.add(new EnchantRule(enchantment, min, max, weight));
                }
            }
            enchantPools.put(poolId, new EnchantPool(poolId, minEnchants, maxEnchants, List.copyOf(rules)));
        }
    }

    private void loadMobProfiles() {
        mobProfiles.clear();
        File mobsDir = new File(plugin.getDataFolder(), "mobs");
        if (!mobsDir.exists()) {
            mobsDir.mkdirs();
            for (String fileName : DEFAULT_MOB_FILES) {
                plugin.saveResource("mobs/" + fileName, false);
            }
        }

        File[] files = mobsDir.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null) return;

        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File file : files) {
            String id = file.getName().substring(0, file.getName().length() - 4);
            MobProfile profile = parseMobFile(id, YamlConfiguration.loadConfiguration(file));
            if (profile != null) {
                mobProfiles.put(id.toLowerCase(Locale.ROOT), profile);
            }
        }
    }
    private MobProfile parseMobFile(String id, YamlConfiguration cfg) {
        boolean enabled = cfg.getBoolean("enabled", true);
        String typeRaw = cfg.getString("entity-type", "");
        EntityType entityType;
        try {
            entityType = EntityType.valueOf(typeRaw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid entity-type '" + typeRaw + "' in mobs/" + id + ".yml");
            return null;
        }

        double spawnChance = cfg.getDouble("spawn-chance", 5.0);
        Set<String> worlds = new HashSet<>();
        for (String w : cfg.getStringList("worlds")) {
            worlds.add(w.toLowerCase(Locale.ROOT));
        }

        Set<CreatureSpawnEvent.SpawnReason> reasons = cfg.contains("spawn-reasons")
                ? parseSpawnReasons(cfg.getStringList("spawn-reasons"))
                : globalSpawnReasons;

        Material reqMainhand = null;
        String reqRaw = cfg.getString("conditions.require-enchanted-mainhand");
        if (reqRaw != null && !reqRaw.isBlank()) {
            reqMainhand = Material.matchMaterial(reqRaw);
        }

        Rabbit.Type rabbitType = null;
        String rabbitRaw = cfg.getString("rabbit-type");
        if (rabbitRaw != null && !rabbitRaw.isBlank()) {
            try {
                rabbitType = Rabbit.Type.valueOf(rabbitRaw.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Invalid rabbit-type '" + rabbitRaw + "' in mobs/" + id + ".yml");
            }
        }

        String customName = cfg.getString("custom-name", "");
        boolean showNameAlways = cfg.getBoolean("show-name-always", false);
        NamedTextColor glowColor = parseGlowColor(cfg.getString("glow-color", "NONE"));

        ParticleAuraConfig aura = null;
        if (cfg.isConfigurationSection("particle-aura")) {
            String pRaw = cfg.getString("particle-aura.particle", "ELECTRIC_SPARK");
            try {
                Particle particle = Particle.valueOf(pRaw.toUpperCase(Locale.ROOT));
                int count = cfg.getInt("particle-aura.count", 8);
                long interval = cfg.getLong("particle-aura.interval-ticks", 10L);
                double rXz = cfg.getDouble("particle-aura.radius-xz", 0.8);
                double rY = cfg.getDouble("particle-aura.radius-y", 1.0);
                aura = new ParticleAuraConfig(particle, count, interval, rXz, rY);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Invalid particle '" + pRaw + "' in mobs/" + id + ".yml");
            }
        }

        Double health = cfg.contains("attributes.health") ? cfg.getDouble("attributes.health") : null;
        Double damage = cfg.contains("attributes.damage") ? cfg.getDouble("attributes.damage") : null;
        Double armor = cfg.contains("attributes.armor") ? cfg.getDouble("attributes.armor") : null;
        Double speed = cfg.contains("attributes.movement-speed") ? cfg.getDouble("attributes.movement-speed") : null;
        Double kbRes = cfg.contains("attributes.knockback-resistance") ? cfg.getDouble("attributes.knockback-resistance") : null;
        Double follow = cfg.contains("attributes.follow-range") ? cfg.getDouble("attributes.follow-range") : null;

        Map<EquipmentSlot, EquipmentSlotRule> equipment = new EnumMap<>(EquipmentSlot.class);
        ConfigurationSection eqSec = cfg.getConfigurationSection("equipment");
        if (eqSec != null) {
            parseSlot(eqSec, "helmet", EquipmentSlot.HEAD, equipment);
            parseSlot(eqSec, "chestplate", EquipmentSlot.CHEST, equipment);
            parseSlot(eqSec, "leggings", EquipmentSlot.LEGS, equipment);
            parseSlot(eqSec, "boots", EquipmentSlot.FEET, equipment);
            parseSlot(eqSec, "mainhand", EquipmentSlot.HAND, equipment);
            parseSlot(eqSec, "offhand", EquipmentSlot.OFF_HAND, equipment);
        }

        double singleItemDropChance = cfg.getDouble("drop.single-item-chance", 8.5);
        List<SpecialDropRule> specialDrops = parseSpecialDrops(id, cfg.getConfigurationSection("special-drops"));

        return new MobProfile(
                id, enabled, entityType, spawnChance, Set.copyOf(worlds), Set.copyOf(reasons),
                reqMainhand, rabbitType, customName, showNameAlways, glowColor, aura,
                health, damage, armor, speed, kbRes, follow,
                Map.copyOf(equipment), singleItemDropChance, List.copyOf(specialDrops)
        );
    }

    private void parseSlot(ConfigurationSection parent, String key, EquipmentSlot slot, Map<EquipmentSlot, EquipmentSlotRule> target) {
        ConfigurationSection sec = parent.getConfigurationSection(key);
        if (sec == null) return;

        double chance = sec.getDouble("chance", 0.0);
        double enchantChance = sec.getDouble("enchant-chance", 0.0);
        List<WeightedItemOption> options = new ArrayList<>();

        for (Map<?, ?> map : sec.getMapList("items")) {
            Object matObj = map.get("material");
            if (matObj == null) continue;
            Material mat = Material.matchMaterial(matObj.toString());
            if (mat == null) continue;
            String pool = map.containsKey("pool") ? map.get("pool").toString() : "";
            int weight = map.containsKey("weight") ? Integer.parseInt(map.get("weight").toString()) : 100;
            options.add(new WeightedItemOption(mat, pool, weight));
        }

        target.put(slot, new EquipmentSlotRule(chance, enchantChance, List.copyOf(options)));
    }

    private List<SpecialDropRule> parseSpecialDrops(String mobId, ConfigurationSection root) {
        if (root == null) return List.of();
        List<SpecialDropRule> list = new ArrayList<>();

        for (String dropId : root.getKeys(false)) {
            ConfigurationSection sec = root.getConfigurationSection(dropId);
            if (sec == null) continue;

            Material mat = Material.matchMaterial(sec.getString("material", ""));
            if (mat == null) {
                plugin.getLogger().warning("Invalid material in special-drops." + dropId + " of mobs/" + mobId + ".yml");
                continue;
            }

            double chance = sec.getDouble("chance", 1.0);
            boolean announce = sec.getBoolean("announce", false);
            double minDur = sec.getDouble("durability-percent.min", 20.0);
            double maxDur = sec.getDouble("durability-percent.max", 35.0);
            String name = sec.getString("name", "");
            List<String> lore = sec.getStringList("lore");

            Map<Enchantment, Integer> enchants = new LinkedHashMap<>();
            ConfigurationSection enchSec = sec.getConfigurationSection("enchants");
            if (enchSec != null) {
                for (String enchName : enchSec.getKeys(false)) {
                    Enchantment ench = resolveEnchantment(enchName);
                    if (ench != null) {
                        enchants.put(ench, enchSec.getInt(enchName, 1));
                    }
                }
            }

            list.add(new SpecialDropRule(dropId, chance, announce, mat, minDur, maxDur, name, List.copyOf(lore), Map.copyOf(enchants)));
        }
        return list;
    }

    private Set<CreatureSpawnEvent.SpawnReason> parseSpawnReasons(List<String> rawList) {
        Set<CreatureSpawnEvent.SpawnReason> set = EnumSet.noneOf(CreatureSpawnEvent.SpawnReason.class);
        for (String raw : rawList) {
            try {
                set.add(CreatureSpawnEvent.SpawnReason.valueOf(raw.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("Unknown SpawnReason in config: " + raw);
            }
        }
        return set;
    }

    private NamedTextColor parseGlowColor(String raw) {
        if (raw == null || raw.isBlank() || raw.equalsIgnoreCase("NONE")) {
            return null;
        }
        return NamedTextColor.NAMES.value(raw.toLowerCase(Locale.ROOT));
    }

    private Enchantment resolveEnchantment(String raw) {
        NamespacedKey key = NamespacedKey.fromString(raw.toLowerCase(Locale.ROOT));
        if (key == null) return null;
        return enchantmentRegistry.get(key);
    }

    public String getLanguage() { return language; }
    public boolean isLogSpawns() { return logSpawns; }
    public double getSpawnDurabilityMin() { return spawnDurabilityMin; }
    public double getSpawnDurabilityMax() { return spawnDurabilityMax; }
    public double getDropDurabilityMin() { return dropDurabilityMin; }
    public double getDropDurabilityMax() { return dropDurabilityMax; }
    public double getLootingBonusPerLevel() { return lootingBonusPerLevel; }
    public double getExpMultiplier() { return expMultiplier; }
    public boolean isSpecialLootEnabled() { return specialLootEnabled; }
    public double getSpecialLootChance() { return specialLootChance; }
    public double getSpecialLootDropChance() { return specialLootDropChance; }
    public int getSpecialLootMinLevel() { return specialLootMinLevel; }
    public int getSpecialLootMaxLevel() { return specialLootMaxLevel; }
    public NamedTextColor getSpecialLootGlowColor() { return specialLootGlowColor; }
    public Set<Enchantment> getExcludedEnchants() { return excludedEnchants; }
    public EnchantPool getEnchantPool(String id) { return enchantPools.get(id); }
    public Map<String, MobProfile> getMobProfiles() { return Collections.unmodifiableMap(mobProfiles); }
    public MobProfile getMobProfile(String id) { return mobProfiles.get(id.toLowerCase(Locale.ROOT)); }
    public boolean isSpecialAuraEnabled() { return specialAuraEnabled; }
    public int getSpecialAuraCount() { return specialAuraCount; }
    public long getSpecialAuraInterval() { return specialAuraInterval; }
    public double getSpecialAuraRadiusXz() { return specialAuraRadiusXz; }
    public double getSpecialAuraRadiusY() { return specialAuraRadiusY; }
    public List<Particle> getSpecialAuraParticles() { return specialAuraParticles; }
    public boolean isArmorTrimsEnabled() { return armorTrimsEnabled; }
    public double getArmorTrimChance() { return armorTrimChance; }
    public double getArmorTrimSpecialChance() { return armorTrimSpecialChance; }
    public boolean isSameTrimPerMob() { return sameTrimPerMob; }
    public List<TrimPattern> getTrimPatterns() { return trimPatterns; }
    public List<TrimMaterial> getTrimMaterials() { return trimMaterials; }
}
