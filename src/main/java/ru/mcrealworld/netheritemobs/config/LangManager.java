package ru.mcrealworld.netheritemobs.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.mcrealworld.netheritemobs.NetheriteMobsPlugin;

import java.io.File;
import java.util.List;

public final class LangManager {

    private final NetheriteMobsPlugin plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private YamlConfiguration langConfig;
    private String prefixRaw = "";

    public LangManager(NetheriteMobsPlugin plugin) {
        this.plugin = plugin;
    }

    public void load(String languageCode) {
        saveDefaultLocale("ru_RU");
        saveDefaultLocale("en_US");

        File targetFile = new File(plugin.getDataFolder(), "lang/" + languageCode + ".yml");
        if (!targetFile.exists()) {
            plugin.getLogger().warning("Language file " + languageCode + ".yml not found, falling back to ru_RU.yml");
            targetFile = new File(plugin.getDataFolder(), "lang/ru_RU.yml");
        }

        this.langConfig = YamlConfiguration.loadConfiguration(targetFile);
        this.prefixRaw = langConfig.getString("prefix", "");
    }

    private void saveDefaultLocale(String code) {
        String path = "lang/" + code + ".yml";
        File file = new File(plugin.getDataFolder(), path);
        if (!file.exists()) {
            plugin.saveResource(path, false);
        }
    }

    public Component parse(String raw, TagResolver... resolvers) {
        if (raw == null || raw.isEmpty()) {
            return Component.empty();
        }
        return miniMessage.deserialize(raw, resolvers);
    }

    public Component get(String key, TagResolver... resolvers) {
        String raw = langConfig.getString(key, "<red>Missing lang key: " + key + "</red>");
        return miniMessage.deserialize(prefixRaw + raw, resolvers);
    }

    public Component getRaw(String key, TagResolver... resolvers) {
        String raw = langConfig.getString(key, "<red>Missing lang key: " + key + "</red>");
        return miniMessage.deserialize(raw, resolvers);
    }

    public void send(CommandSender sender, String key, TagResolver... resolvers) {
        sender.sendMessage(get(key, resolvers));
    }

    public void sendList(CommandSender sender, String key, TagResolver... resolvers) {
        List<String> lines = langConfig.getStringList(key);
        for (String line : lines) {
            sender.sendMessage(miniMessage.deserialize(line, resolvers));
        }
    }
}
