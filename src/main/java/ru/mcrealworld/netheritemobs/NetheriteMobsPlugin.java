package ru.mcrealworld.netheritemobs;

import org.bukkit.plugin.java.JavaPlugin;
import ru.mcrealworld.netheritemobs.command.NetheriteMobsCommand;
import ru.mcrealworld.netheritemobs.config.ConfigManager;
import ru.mcrealworld.netheritemobs.config.LangManager;
import ru.mcrealworld.netheritemobs.listener.MobDeathListener;
import ru.mcrealworld.netheritemobs.listener.MobSpawnListener;
import ru.mcrealworld.netheritemobs.service.GearGeneratorService;
import ru.mcrealworld.netheritemobs.service.MobEliteService;

import java.util.Objects;

public final class NetheriteMobsPlugin extends JavaPlugin {

    private ConfigManager configManager;
    private LangManager langManager;
    private GearGeneratorService gearGenerator;
    private MobEliteService eliteService;

    @Override
    public void onEnable() {
        this.configManager = new ConfigManager(this);
        this.langManager = new LangManager(this);
        reloadPlugin();

        this.gearGenerator = new GearGeneratorService(configManager, langManager);
        this.eliteService = new MobEliteService(this, configManager, langManager, gearGenerator);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new MobSpawnListener(this, configManager, eliteService), this);
        pm.registerEvents(new MobDeathListener(configManager, langManager, gearGenerator), this);

        var commandExecutor = new NetheriteMobsCommand(this, configManager, langManager, eliteService);
        var cmd = Objects.requireNonNull(getCommand("netheritemobs"), "Command 'netheritemobs' missing in plugin.yml");
        cmd.setExecutor(commandExecutor);
        cmd.setTabCompleter(commandExecutor);

        getLogger().info("MCRW-NetheriteMobs enabled! Loaded " + configManager.getMobProfiles().size() + " mob profiles.");
    }

    public void reloadPlugin() {
        configManager.reload();
        langManager.load(configManager.getLanguage());
    }
}
