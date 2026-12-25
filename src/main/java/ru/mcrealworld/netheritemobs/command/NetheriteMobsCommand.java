package ru.mcrealworld.netheritemobs.command;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import ru.mcrealworld.netheritemobs.NetheriteMobsPlugin;
import ru.mcrealworld.netheritemobs.config.ConfigManager;
import ru.mcrealworld.netheritemobs.config.LangManager;
import ru.mcrealworld.netheritemobs.model.MobProfile;
import ru.mcrealworld.netheritemobs.service.MobEliteService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class NetheriteMobsCommand implements CommandExecutor, TabCompleter {

    private final NetheriteMobsPlugin plugin;
    private final ConfigManager config;
    private final LangManager lang;
    private final MobEliteService eliteService;

    public NetheriteMobsCommand(NetheriteMobsPlugin plugin, ConfigManager config, LangManager lang, MobEliteService eliteService) {
        this.plugin = plugin;
        this.config = config;
        this.lang = lang;
        this.eliteService = eliteService;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("mcrw.netheritemobs.admin")) {
            lang.send(sender, "commands.no-permission");
            return true;
        }

        if (args.length == 0) {
            lang.sendList(sender, "commands.usage");
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> {
                plugin.reloadPlugin();
                lang.send(sender, "commands.reloaded");
            }
            case "info" -> {
                var profiles = config.getMobProfiles().values();
                lang.send(sender, "commands.info-header", Placeholder.unparsed("count", String.valueOf(profiles.size())));
                for (MobProfile p : profiles) {
                    sender.sendMessage(lang.getRaw(
                            "commands.info-line",
                            Placeholder.unparsed("profile", p.id()),
                            Placeholder.unparsed("entity", p.entityType().name()),
                            Placeholder.unparsed("chance", String.valueOf(p.spawnChance()))
                    ));
                }
            }
            case "spawn" -> handleSpawn(sender, args);
            default -> lang.sendList(sender, "commands.usage");
        }
        return true;
    }

    private void handleSpawn(CommandSender sender, String[] args) {
        if (args.length < 2) {
            lang.sendList(sender, "commands.usage");
            return;
        }

        MobProfile profile = config.getMobProfile(args[1]);
        if (profile == null) {
            lang.send(sender, "commands.profile-not-found", Placeholder.unparsed("profile", args[1]));
            return;
        }

        Player target;
        if (args.length >= 3) {
            target = Bukkit.getPlayerExact(args[2]);
            if (target == null) {
                lang.send(sender, "commands.player-not-found", Placeholder.unparsed("player", args[2]));
                return;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            lang.send(sender, "commands.player-only");
            return;
        }

        boolean forceSpecial = args.length >= 4 && args[3].equalsIgnoreCase("special");
        Location spawnLoc = target.getLocation().add(target.getLocation().getDirection().setY(0).normalize().multiply(2.0));
        Entity spawned = target.getWorld().spawnEntity(spawnLoc, profile.entityType());
        if (spawned instanceof LivingEntity living) {
            eliteService.transformMob(living, profile, forceSpecial);
        }

        lang.send(sender, "commands.spawned",
                Placeholder.unparsed("profile", profile.id()),
                Placeholder.unparsed("target", target.getName())
        );
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("mcrw.netheritemobs.admin")) {
            return List.of();
        }

        if (args.length == 1) {
            return filterPrefix(List.of("spawn", "reload", "info"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("spawn")) {
            return filterPrefix(new ArrayList<>(config.getMobProfiles().keySet()), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("spawn")) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                names.add(p.getName());
            }
            return filterPrefix(names, args[2]);
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("spawn")) {
            return filterPrefix(List.of("normal", "special"), args[3]);
        }
        return List.of();
    }

    private List<String> filterPrefix(List<String> options, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String opt : options) {
            if (opt.toLowerCase(Locale.ROOT).startsWith(lower)) {
                result.add(opt);
            }
        }
        return result;
    }
}
