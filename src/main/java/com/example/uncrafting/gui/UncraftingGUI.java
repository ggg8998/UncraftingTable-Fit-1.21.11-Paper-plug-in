package com.example.uncrafting.gui;

import com.example.uncrafting.UncraftingTablePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

public class UncraftingGUI {

    public static final Component TITLE = Component.text("拆解台")
            .color(NamedTextColor.DARK_GRAY).decorate(TextDecoration.BOLD);

    // 槽位定义
    public static final int INPUT_SLOT = 20;
    public static final int PREV_RECIPE_SLOT = 12;
    public static final int NEXT_RECIPE_SLOT = 14;
    public static final int INFO_SLOT = 13;
    public static final int UNCRAFT_BUTTON = 40;
    public static final int[] OUTPUT_SLOTS = {
            16, 17, 18,
            25, 26, 27,
            34, 35, 36
    };

    public static void open(Player player) {
        Inventory gui = Bukkit.createInventory(null, 45, TITLE);

        // 填充边框
        ItemStack border = createItem(Material.BLACK_STAINED_GLASS_PANE, Component.text(" "));
        for (int i = 0; i < 45; i++) {
            if (i < 9 || i >= 36 || i % 9 == 0 || i % 9 == 8) {
                gui.setItem(i, border);
            }
        }

        // 输入槽提示
        gui.setItem(INPUT_SLOT, createItem(Material.GRAY_STAINED_GLASS_PANE,
                Component.text("放入物品").color(NamedTextColor.GRAY)));

        // 配方切换按钮
        gui.setItem(PREV_RECIPE_SLOT, createItem(Material.ARROW,
                Component.text("上一个配方").color(NamedTextColor.YELLOW)));
        gui.setItem(NEXT_RECIPE_SLOT, createItem(Material.ARROW,
                Component.text("下一个配方").color(NamedTextColor.YELLOW)));

        // 信息槽
        gui.setItem(INFO_SLOT, createItem(Material.BOOK,
                Component.text("等待输入...").color(NamedTextColor.WHITE)));

        // 拆解按钮
        gui.setItem(UNCRAFT_BUTTON, createItem(Material.RED_STAINED_GLASS_PANE,
                Component.text("点击拆解").color(NamedTextColor.RED).decorate(TextDecoration.BOLD)));

        // 输出槽占位
        Component outputHint = Component.text("拆解结果").color(NamedTextColor.GRAY);
        for (int slot : OUTPUT_SLOTS) {
            gui.setItem(slot, createItem(Material.LIGHT_GRAY_STAINED_GLASS_PANE, outputHint));
        }

        player.openInventory(gui);
    }

    public static ItemStack createItem(Material material, Component name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(name);
        item.setItemMeta(meta);
        return item;
    }

    public static void markAsGuiItem(ItemStack item, String id) {
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer container = meta.getPersistentDataContainer();
        container.set(new NamespacedKey(UncraftingTablePlugin.getInstance(), "gui_item"),
                PersistentDataType.STRING, id);
        item.setItemMeta(meta);
    }

    public static boolean isGuiItem(ItemStack item, String id) {
        if (item == null || !item.hasItemMeta()) return false;
        PersistentDataContainer container = item.getItemMeta().getPersistentDataContainer();
        String value = container.get(new NamespacedKey(UncraftingTablePlugin.getInstance(), "gui_item"),
                PersistentDataType.STRING);
        return id.equals(value);
    }
}
