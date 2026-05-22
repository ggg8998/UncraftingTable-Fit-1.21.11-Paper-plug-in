package com.example.uncrafting.config;

import com.example.uncrafting.UncraftingTablePlugin;
import org.bukkit.configuration.file.FileConfiguration;

public class ConfigManager {
    private final boolean requireExactAmount;

    public ConfigManager(UncraftingTablePlugin plugin) {
        plugin.saveDefaultConfig();
        FileConfiguration config = plugin.getConfig();
        this.requireExactAmount = config.getBoolean("require-exact-amount", true);
    }

    public boolean isRequireExactAmount() {
        return requireExactAmount;
    }
}
