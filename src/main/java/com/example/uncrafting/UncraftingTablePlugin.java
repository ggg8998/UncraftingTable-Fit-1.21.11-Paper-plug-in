package com.example.uncrafting;

import com.example.uncrafting.command.UncraftCommand;
import com.example.uncrafting.config.ConfigManager;
import com.example.uncrafting.listener.GUIListener;
import org.bukkit.plugin.java.JavaPlugin;

public class UncraftingTablePlugin extends JavaPlugin {
    private static UncraftingTablePlugin instance;
    private ConfigManager configManager;

    @Override
    public void onEnable() {
        instance = this;
        this.configManager = new ConfigManager(this);
        getCommand("uncraft").setExecutor(new UncraftCommand());
        getServer().getPluginManager().registerEvents(new GUIListener(), this);
        getLogger().info("UncraftingTable 已启用！支持 1.21.11 全部配方（含重锤等新物品）");
    }

    @Override
    public void onDisable() {
        getLogger().info("UncraftingTable 已禁用！");
    }

    public static UncraftingTablePlugin getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }
}
