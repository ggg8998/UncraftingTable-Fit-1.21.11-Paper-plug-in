package com.example.uncrafting.recipe;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

import java.util.List;

public class RecipeCycler {
    private final List<RecipeVariant> variants;
    private int index = 0;

    public RecipeCycler(ItemStack item) {
        this.variants = RecipeParser.expandRecipes(item);
    }

    public boolean hasVariants() {
        return !variants.isEmpty();
    }

    public RecipeVariant getCurrent() {
        if (variants.isEmpty()) return null;
        return variants.get(index);
    }

    public void next() {
        if (variants.isEmpty()) return;
        index = (index + 1) % variants.size();
    }

    public void previous() {
        if (variants.isEmpty()) return;
        index = (index - 1 + variants.size()) % variants.size();
    }

    public int getCurrentIndex() {
        return variants.isEmpty() ? 0 : index + 1;
    }

    public int getTotal() {
        return variants.size();
    }

    public List<RecipeVariant> getAllVariants() {
        return variants;
    }
}
