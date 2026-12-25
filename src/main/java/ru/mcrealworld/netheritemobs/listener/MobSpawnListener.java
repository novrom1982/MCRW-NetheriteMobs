package ru.mcrealworld.netheritemobs.listener;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import ru.mcrealworld.netheritemobs.NetheriteMobsPlugin;
import ru.mcrealworld.netheritemobs.config.ConfigManager;
import ru.mcrealworld.netheritemobs.model.MobProfile;
import ru.mcrealworld.netheritemobs.service.MobEliteService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public final class MobSpawnListener implements Listener {

    private final NetheriteMobsPlugin plugin;
    private final ConfigManager config;
    private final MobEliteService eliteService;

    public MobSpawnListener(NetheriteMobsPlugin plugin, ConfigManager config, MobEliteService eliteService) {
        this.plugin = plugin;
        this.config = config;
        this.eliteService = eliteService;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.getPersistentDataContainer().has(MobEliteService.PROFILE_KEY)) {
            return;
        }

        String worldName = entity.getWorld().getName().toLowerCase(Locale.ROOT);
        CreatureSpawnEvent.SpawnReason reason = event.getSpawnReason();

        List<MobProfile> matching = new ArrayList<>();
        for (MobProfile profile : config.getMobProfiles().values()) {
            if (!profile.enabled()) continue;
            if (profile.entityType() != entity.getType()) continue;
            if (!profile.worlds().contains(worldName)) continue;
            if (!profile.spawnReasons().contains(reason)) continue;
            matching.add(profile);
        }

        if (matching.isEmpty()) return;

        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (MobProfile profile : matching) {
            if (random.nextDouble(100.0) >= profile.spawnChance()) {
                continue;
            }

            if (profile.requireEnchantedMainhand() != null) {
                entity.getScheduler().run(plugin, task -> {
                    if (!entity.isValid() || entity.isDead()) return;
                    EntityEquipment eq = entity.getEquipment();
                    if (eq == null) return;
                    ItemStack hand = eq.getItemInMainHand();
                    if (hand.getType() == profile.requireEnchantedMainhand() && !hand.getEnchantments().isEmpty()) {
                        eliteService.transformMob(entity, profile, false);
                    }
                }, null);
            } else {
                eliteService.transformMob(entity, profile, false);
            }
            break;
        }
    }
}
