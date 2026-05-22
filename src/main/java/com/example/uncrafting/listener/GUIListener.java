package com.example.uncrafting.listener;

import com.example.uncrafting.UncraftingTablePlugin;
import com.example.uncrafting.config.ConfigManager;
import com.example.uncrafting.gui.UncraftingGUI;
import com.example.uncrafting.recipe.RecipeCycler;
import com.example.uncrafting.recipe.RecipeParser;
import com.example.uncrafting.recipe.RecipeVariant;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class GUIListener implements Listener {

    private final Map<UUID, RecipeCycler> playerCycler = new java.util.HashMap<>();
    private final Map<UUID, ItemStack> playerInput = new java.util.HashMap<>();

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!event.getView().title().equals(UncraftingGUI.TITLE)) return;

        event.setCancelled(true);
        int slot = event.getRawSlot();
        Inventory gui = event.getInventory();

        // 允许操作玩家背包
        if (slot >= gui.getSize()) {
            event.setCancelled(false);
            Bukkit.getScheduler().runTaskLater(UncraftingTablePlugin.getInstance(),
                    () -> refreshGUI(player, gui), 1L);
            return;
        }

        // 输入槽：允许放入/取出
        if (slot == UncraftingGUI.INPUT_SLOT) {
            event.setCancelled(false);
            Bukkit.getScheduler().runTaskLater(UncraftingTablePlugin.getInstance(),
                    () -> refreshGUI(player, gui), 1L);
            return;
        }

        ItemStack input = gui.getItem(UncraftingGUI.INPUT_SLOT);

        // 配方切换
        if (slot == UncraftingGUI.PREV_RECIPE_SLOT) {
            cycleRecipe(player, gui, input, false);
            return;
        }
        if (slot == UncraftingGUI.NEXT_RECIPE_SLOT) {
            cycleRecipe(player, gui, input, true);
            return;
        }

        // 拆解按钮
        if (slot == UncraftingGUI.UNCRAFT_BUTTON) {
            performUncraft(player, gui, input);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (!event.getView().title().equals(UncraftingGUI.TITLE)) return;
        boolean affectsGui = event.getRawSlots().stream()
                .anyMatch(s -> s < event.getInventory().getSize());
        if (affectsGui) event.setCancelled(true);
    }

    /**
     * 关闭 GUI 时，将输入槽中未拆解的物品返还给玩家。
     */
    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!event.getView().title().equals(UncraftingGUI.TITLE)) return;

        Inventory gui = event.getInventory();
        ItemStack input = gui.getItem(UncraftingGUI.INPUT_SLOT);

        if (input != null && !input.getType().isAir()) {
            Player player = (Player) event.getPlayer();
            player.getInventory().addItem(input.clone()).forEach((idx, drop) ->
                    player.getWorld().dropItemNaturally(player.getLocation(), drop));
        }

        playerCycler.remove(event.getPlayer().getUniqueId());
        playerInput.remove(event.getPlayer().getUniqueId());
    }

    private void refreshGUI(Player player, Inventory gui) {
        ItemStack input = gui.getItem(UncraftingGUI.INPUT_SLOT);
        if (input == null || input.getType().isAir()) {
            playerCycler.remove(player.getUniqueId());
            playerInput.remove(player.getUniqueId());
            clearOutput(gui);
            gui.setItem(UncraftingGUI.INFO_SLOT, UncraftingGUI.createItem(Material.BOOK,
                    Component.text("等待输入...").color(NamedTextColor.WHITE)));
            return;
        }

        ItemStack previous = playerInput.get(player.getUniqueId());
        if (previous == null || !previous.isSimilar(input)) {
            RecipeCycler cycler = new RecipeCycler(input);
            playerCycler.put(player.getUniqueId(), cycler);
            playerInput.put(player.getUniqueId(), input.clone());
        }

        updatePreview(player, gui);
    }

    private void cycleRecipe(Player player, Inventory gui, ItemStack input, boolean next) {
        if (input == null || input.getType().isAir()) {
            player.sendMessage(Component.text("请先放入物品！").color(NamedTextColor.RED));
            return;
        }
        RecipeCycler cycler = playerCycler.get(player.getUniqueId());
        if (cycler == null || cycler.getTotal() <= 1) return;

        if (next) cycler.next();
        else cycler.previous();

        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1f);
        updatePreview(player, gui);
    }

    private void updatePreview(Player player, Inventory gui) {
        ItemStack input = gui.getItem(UncraftingGUI.INPUT_SLOT);
        RecipeCycler cycler = playerCycler.get(player.getUniqueId());
        ConfigManager config = UncraftingTablePlugin.getInstance().getConfigManager();

        clearOutput(gui);

        if (input == null || input.getType().isAir() || cycler == null || !cycler.hasVariants()) {
            gui.setItem(UncraftingGUI.INFO_SLOT, UncraftingGUI.createItem(Material.BOOK,
                    Component.text("无可用配方").color(NamedTextColor.RED)));
            return;
        }

        RecipeVariant current = cycler.getCurrent();
        if (current == null) return;

        Recipe recipe = current.getRecipe();
        int requiredAmount = RecipeParser.getResultAmount(recipe);
        boolean amountOk = !config.isRequireExactAmount() || input.getAmount() >= requiredAmount;

        Component info = Component.text("配方 " + cycler.getCurrentIndex() + "/" + cycler.getTotal())
                .color(NamedTextColor.GOLD)
                .append(Component.text(" [" + RecipeParser.getRecipeTypeName(recipe) + "]")
                        .color(NamedTextColor.GRAY));

        // 如果有变体名称（如 Oak Planks），追加显示
        if (current.getVariantName() != null) {
            info = info.append(Component.text(" (" + current.getVariantName() + ")")
                    .color(NamedTextColor.YELLOW));
        }

        gui.setItem(UncraftingGUI.INFO_SLOT, UncraftingGUI.createItem(Material.BOOK, info));

        List<ItemStack> ingredients = current.getIngredients();

        // 直接全额返还，无视耐久度
        List<ItemStack> preview = new ArrayList<>();
        for (ItemStack ingredient : ingredients) {
            if (ingredient == null || ingredient.getType().isAir()) continue;
            preview.add(ingredient.clone());
        }

        // 如果有附魔，预览中显示附魔书
        if (input.hasItemMeta() && !input.getItemMeta().getEnchants().isEmpty()) {
            preview.add(createEnchantedBookPreview(input));
        }

        int slotIdx = 0;
        for (ItemStack item : preview) {
            if (slotIdx >= UncraftingGUI.OUTPUT_SLOTS.length) break;
            gui.setItem(UncraftingGUI.OUTPUT_SLOTS[slotIdx], item.clone());
            slotIdx++;
        }

        if (!amountOk) {
            gui.setItem(UncraftingGUI.INFO_SLOT, UncraftingGUI.createItem(Material.BARRIER,
                    Component.text("需要 " + requiredAmount + " 个才能拆解").color(NamedTextColor.RED)));
        }
    }

    private void performUncraft(Player player, Inventory gui, ItemStack input) {
        ConfigManager config = UncraftingTablePlugin.getInstance().getConfigManager();
        RecipeCycler cycler = playerCycler.get(player.getUniqueId());

        if (input == null || input.getType().isAir() || cycler == null || !cycler.hasVariants()) {
            player.sendMessage(Component.text("无法拆解该物品！").color(NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }

        RecipeVariant current = cycler.getCurrent();
        if (current == null) return;

        Recipe recipe = current.getRecipe();
        int requiredAmount = RecipeParser.getResultAmount(recipe);

        if (config.isRequireExactAmount() && input.getAmount() < requiredAmount) {
            player.sendMessage(Component.text("需要 " + requiredAmount + " 个该物品才能拆解！")
                    .color(NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }

        List<ItemStack> ingredients = current.getIngredients();
        List<ItemStack> results = new ArrayList<>();

        // 1. 全额返还原材料（无视耐久度）
        for (ItemStack ingredient : ingredients) {
            if (ingredient == null || ingredient.getType().isAir()) continue;
            results.add(ingredient.clone());
        }

        // 2. 自动提取附魔书
        ItemStack enchantedBook = extractEnchantedBook(input);
        if (enchantedBook != null) {
            results.add(enchantedBook);
        }

        // 检查背包空间
        if (!hasSpace(player, results)) {
            player.sendMessage(Component.text("背包空间不足！").color(NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }

        // 扣除输入
        int toRemove = config.isRequireExactAmount() ? requiredAmount : 1;
        if (input.getAmount() > toRemove) {
            input.setAmount(input.getAmount() - toRemove);
            gui.setItem(UncraftingGUI.INPUT_SLOT, input);
        } else {
            gui.setItem(UncraftingGUI.INPUT_SLOT, null);
            playerInput.remove(player.getUniqueId());
            playerCycler.remove(player.getUniqueId());
        }

        // 给予结果
        for (ItemStack result : results) {
            if (result == null || result.getType().isAir()) continue;
            player.getInventory().addItem(result.clone()).forEach((idx, drop) ->
                    player.getWorld().dropItemNaturally(player.getLocation(), drop));
        }

        player.sendMessage(Component.text("拆解成功！").color(NamedTextColor.GREEN));
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 1f, 1.2f);

        Bukkit.getScheduler().runTaskLater(UncraftingTablePlugin.getInstance(),
                () -> refreshGUI(player, gui), 1L);
    }

    private ItemStack extractEnchantedBook(ItemStack input) {
        if (!input.hasItemMeta()) return null;
        ItemMeta meta = input.getItemMeta();
        Map<Enchantment, Integer> enchants = meta.getEnchants();
        if (enchants == null || enchants.isEmpty()) return null;

        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        EnchantmentStorageMeta bookMeta = (EnchantmentStorageMeta) book.getItemMeta();
        for (Map.Entry<Enchantment, Integer> entry : enchants.entrySet()) {
            bookMeta.addStoredEnchant(entry.getKey(), entry.getValue(), true);
        }
        book.setItemMeta(bookMeta);
        return book;
    }

    private ItemStack createEnchantedBookPreview(ItemStack input) {
        return extractEnchantedBook(input);
    }

    private boolean hasSpace(Player player, List<ItemStack> items) {
        Inventory mock = Bukkit.createInventory(null, 36);
        for (ItemStack content : player.getInventory().getStorageContents()) {
            if (content != null) mock.addItem(content.clone());
        }
        for (ItemStack item : items) {
            if (item == null || item.getType().isAir()) continue;
            if (!mock.addItem(item.clone()).isEmpty()) return false;
        }
        return true;
    }

    private void clearOutput(Inventory gui) {
        for (int slot : UncraftingGUI.OUTPUT_SLOTS) {
            gui.setItem(slot, null);
        }
    }
}
