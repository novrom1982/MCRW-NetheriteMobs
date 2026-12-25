package ru.mcrealworld.netheritemobs.service;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Rabbit;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import ru.mcrealworld.netheritemobs.NetheriteMobsPlugin;
import ru.mcrealworld.netheritemobs.config.ConfigManager;
import ru.mcrealworld.netheritemobs.config.LangManager;
import ru.mcrealworld.netheritemobs.model.EquipmentSlotRule;
import ru.mcrealworld.netheritemobs.model.MobProfile;
import ru.mcrealworld.netheritemobs.model.ParticleAuraConfig;
import org.bukkit.Particle;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class MobEliteService {

    public static final NamespacedKey PROFILE_KEY = new NamespacedKey("mcrw", "netherite_mob");
    public static final NamespacedKey SPECIAL_LOOT_KEY = new NamespacedKey("mcrw", "special_loot");

    private final NetheriteMobsPlugin plugin;
    private final ConfigManager config;
    private final LangManager lang;
    private final GearGeneratorService gearGenerator;

    public MobEliteService(NetheriteMobsPlugin plugin, ConfigManager config, LangManager lang, GearGeneratorService gearGenerator) {
        this.plugin = plugin;
        this.config = config;
        this.lang = lang;
        this.gearGenerator = gearGenerator;
    }

    public void transformMob(LivingEntity entity, MobProfile profile, boolean forceSpecialLoot) {
        boolean specialLoot = forceSpecialLoot;
        if (!specialLoot && config.isSpecialLootEnabled() && !profile.equipment().isEmpty()) {
            double roll = ThreadLocalRandom.current().nextDouble(100.0);
            if (roll < config.getSpecialLootChance()) {
                specialLoot = true;
            }
        }

        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        pdc.set(PROFILE_KEY, PersistentDataType.STRING, profile.id());
        pdc.set(SPECIAL_LOOT_KEY, PersistentDataType.BYTE, (byte) (specialLoot ? 1 : 0));

        if (profile.rabbitType() != null && entity instanceof Rabbit rabbit) {
            rabbit.setRabbitType(profile.rabbitType());
        }

        applyAttributes(entity, profile);

        if (profile.customName() != null && !profile.customName().isEmpty()) {
            entity.customName(lang.parse(profile.customName()));
            entity.setCustomNameVisible(profile.showNameAlways());
        }

        int equippedCount = equipMob(entity, profile, specialLoot);

        NamedTextColor glow = specialLoot && config.getSpecialLootGlowColor() != null
                ? config.getSpecialLootGlowColor()
                : profile.glowColor();
        if (glow != null) {
            applyGlowColor(entity, glow);
        }

        if (profile.particleAura() != null) {
            startParticleAura(entity, profile.particleAura());
        } else if (specialLoot && config.isSpecialAuraEnabled() && !config.getSpecialAuraParticles().isEmpty()) {
            var list = config.getSpecialAuraParticles();
            var picked = list.get(ThreadLocalRandom.current().nextInt(list.size()));
            startParticleAura(entity, new ParticleAuraConfig(
                    picked,
                    config.getSpecialAuraCount(),
                    config.getSpecialAuraInterval(),
                    config.getSpecialAuraRadiusXz(),
                    config.getSpecialAuraRadiusY()
            ));
        }

        if (config.isLogSpawns()) {
            var loc = entity.getLocation();
            plugin.getLogger().info(String.format(
                    "Spawned elite '%s' (%s, specialLoot=%s, items=%d) at %s [%d, %d, %d]",
                    profile.id(), entity.getType().name(), specialLoot, equippedCount,
                    loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ()
            ));
        }
    }
    private void applyAttributes(LivingEntity entity, MobProfile profile) {
        if (profile.health() != null) {
            setAttribute(entity, Attribute.MAX_HEALTH, profile.health());
            entity.setHealth(profile.health());
        }
        if (profile.damage() != null) {
            setAttribute(entity, Attribute.ATTACK_DAMAGE, profile.damage());
        }
        if (profile.armor() != null) {
            setAttribute(entity, Attribute.ARMOR, profile.armor());
        }
        if (profile.movementSpeed() != null) {
            setAttribute(entity, Attribute.MOVEMENT_SPEED, profile.movementSpeed());
        }
        if (profile.knockbackResistance() != null) {
            setAttribute(entity, Attribute.KNOCKBACK_RESISTANCE, profile.knockbackResistance());
        }
        if (profile.followRange() != null) {
            setAttribute(entity, Attribute.FOLLOW_RANGE, profile.followRange());
        }
    }

    private void setAttribute(LivingEntity entity, Attribute attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    private int equipMob(LivingEntity entity, MobProfile profile, boolean specialLoot) {
        EntityEquipment eq = entity.getEquipment();
        if (eq == null || profile.equipment().isEmpty()) {
            return 0;
        }

        ArmorTrim sharedTrim = config.isSameTrimPerMob() ? gearGenerator.createRandomArmorTrim() : null;
        int count = 0;
        for (Map.Entry<EquipmentSlot, EquipmentSlotRule> entry : profile.equipment().entrySet()) {
            EquipmentSlot slot = entry.getKey();
            ItemStack generated = gearGenerator.generateSlotItem(entry.getValue(), specialLoot, sharedTrim);
            if (generated != null) {
                eq.setItem(slot, generated);
                eq.setDropChance(slot, 0.0f);
                count++;
            }
        }
        entity.setCanPickupItems(false);
        return count;
    }

    private void applyGlowColor(LivingEntity entity, NamedTextColor color) {
        entity.setGlowing(true);
        Scoreboard mainScoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        String teamName = "mcrw_nm_" + color.toString();
        Team team = mainScoreboard.getTeam(teamName);
        if (team == null) {
            team = mainScoreboard.registerNewTeam(teamName);
            team.color(color);
        }
        team.addEntity(entity);
    }

    private void startParticleAura(LivingEntity entity, ParticleAuraConfig aura) {
        long interval = Math.max(1L, aura.intervalTicks());
        Particle particle = aura.particle();
        Object data = (particle.getDataType() == Float.class) ? 1.0f : null;

        if (particle.getDataType() != Void.class && data == null) {
            plugin.getLogger().warning("Particle " + particle.name() + " requires unsupported data type "
                    + particle.getDataType().getSimpleName() + ", skipping aura.");
            return;
        }

        entity.getScheduler().runAtFixedRate(plugin, task -> {
            if (!entity.isValid() || entity.isDead()) {
                task.cancel();
                return;
            }
            entity.getWorld().spawnParticle(
                    particle,
                    entity.getLocation().add(0.0, 1.0, 0.0),
                    aura.count(),
                    aura.radiusXz(),
                    aura.radiusY(),
                    aura.radiusXz(),
                    0.02,
                    data
            );
        }, null, interval, interval);
    }
}
