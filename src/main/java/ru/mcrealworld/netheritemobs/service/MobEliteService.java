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
        boolean specialLoot = forceSpecialLoot || (config.isSpecialLootEnabled()
                && !profile.equipment().isEmpty()
                && ThreadLocalRandom.current().nextDouble(100.0)  entry : profile.equipment().entrySet()) {
            EquipmentSlot slot = entry.getKey();
            ItemStack generated = gearGenerator.generateSlotItem(entry.getValue(), specialLoot);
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
        entity.getScheduler().runAtFixedRate(plugin, task -> {
            if (!entity.isValid() || entity.isDead()) {
                task.cancel();
                return;
            }
            entity.getWorld().spawnParticle(
                    aura.particle(),
                    entity.getLocation().add(0.0, 1.0, 0.0),
                    aura.count(),
                    aura.radiusXz(),
                    aura.radiusY(),
                    aura.radiusXz(),
                    0.02
            );
        }, null, interval, interval);
    }
}
