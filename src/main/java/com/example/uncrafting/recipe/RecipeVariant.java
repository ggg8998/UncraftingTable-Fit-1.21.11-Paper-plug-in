package com.example.uncrafting.recipe;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import java.util.List;

/**
 * 配方变体：封装一个 Recipe 及其对应的原材料列表（处理 MaterialChoice 多选项）。
 */
public class RecipeVariant {
    private final Recipe recipe;
    private final List<ItemStack> ingredients;
    private final String variantName;

    public RecipeVariant(Recipe recipe, List<ItemStack> ingredients, String variantName) {
        this.recipe = recipe;
        this.ingredients = ingredients;
        this.variantName = variantName;
    }

    public Recipe getRecipe() {
        return recipe;
    }

    public List<ItemStack> getIngredients() {
        return ingredients;
    }

    public String getVariantName() {
        return variantName;
    }
}
