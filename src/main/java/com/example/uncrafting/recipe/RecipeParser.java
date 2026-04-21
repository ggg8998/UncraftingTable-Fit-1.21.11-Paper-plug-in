package com.example.uncrafting.recipe;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.*;
import org.bukkit.inventory.recipe.CookingBookCategory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RecipeParser {

    /**
     * 安全遍历所有配方，收集结果匹配指定物品的所有配方。
     */
    public static List<Recipe> findAllRecipesFor(ItemStack target) {
        List<Recipe> matches = new ArrayList<>();
        Iterator<Recipe> iterator = Bukkit.recipeIterator();

        while (iterator.hasNext()) {
            try {
                Recipe recipe = iterator.next();
                if (recipe == null) continue;

                ItemStack result = recipe.getResult();
                if (result == null || result.getType().isAir()) continue;

                if (result.getType() == target.getType()) {
                    matches.add(recipe);
                }
            } catch (Exception e) {
                // Paper 1.21 某些配方（如 SmithingTrimRecipe、空数据包配方）会崩溃
                // 直接跳过有问题的配方
            }
        }
        return matches;
    }

    /**
     * 将配方展开为多个变体，处理 MaterialChoice 的多选项（如 #planks 标签）。
     * 例如工作台配方会展开为：橡木板版、云杉木板版、白桦木板版...等。
     */
    public static List<RecipeVariant> expandRecipes(ItemStack target) {
        List<Recipe> recipes = findAllRecipesFor(target);
        List<RecipeVariant> variants = new ArrayList<>();

        for (Recipe recipe : recipes) {
            variants.addAll(expandRecipe(recipe));
        }

        return variants;
    }

    private static List<RecipeVariant> expandRecipe(Recipe recipe) {
        List<RecipeVariant> variants = new ArrayList<>();

        // 找出配方中所有多选项的 MaterialChoice
        List<MaterialChoiceInfo> multiChoices = findMultiMaterialChoices(recipe);

        if (multiChoices.isEmpty()) {
            // 没有多选项，直接返回单一变体
            List<ItemStack> ingredients = getIngredients(recipe);
            variants.add(new RecipeVariant(recipe, ingredients, null));
            return variants;
        }

        // 只处理第一个多选项 MaterialChoice（Minecraft 配方通常只有一个标签多选项）
        MaterialChoiceInfo target = multiChoices.get(0);
        List<Material> materials = target.choice.getChoices();

        for (Material material : materials) {
            List<ItemStack> ingredients = buildIngredientsForVariant(recipe, target, material);
            String name = getMaterialDisplayName(material);
            variants.add(new RecipeVariant(recipe, ingredients, name));
        }

        return variants;
    }

    /**
     * 找出配方中所有包含多个选项的 MaterialChoice。
     */
    private static List<MaterialChoiceInfo> findMultiMaterialChoices(Recipe recipe) {
        List<MaterialChoiceInfo> result = new ArrayList<>();
        Set<RecipeChoice> seen = new HashSet<>();

        if (recipe instanceof ShapedRecipe shaped) {
            Map<Character, RecipeChoice> choiceMap = shaped.getChoiceMap();
            for (Map.Entry<Character, RecipeChoice> entry : choiceMap.entrySet()) {
                RecipeChoice choice = entry.getValue();
                if (choice instanceof RecipeChoice.MaterialChoice mc
                        && mc.getChoices().size() > 1
                        && seen.add(choice)) {
                    List<String> keys = new ArrayList<>();
                    for (Map.Entry<Character, RecipeChoice> e : choiceMap.entrySet()) {
                        if (e.getValue() == choice) {
                            keys.add(String.valueOf(e.getKey()));
                        }
                    }
                    result.add(new MaterialChoiceInfo(mc, keys));
                }
            }
        } else if (recipe instanceof ShapelessRecipe shapeless) {
            List<RecipeChoice> choices = shapeless.getChoiceList();
            for (int i = 0; i < choices.size(); i++) {
                RecipeChoice choice = choices.get(i);
                if (choice instanceof RecipeChoice.MaterialChoice mc
                        && mc.getChoices().size() > 1
                        && seen.add(choice)) {
                    List<String> indices = new ArrayList<>();
                    for (int j = 0; j < choices.size(); j++) {
                        if (choices.get(j) == choice) {
                            indices.add(String.valueOf(j));
                        }
                    }
                    result.add(new MaterialChoiceInfo(mc, indices));
                }
            }
        } else if (recipe instanceof CookingRecipe<?> cooking) {
            RecipeChoice choice = cooking.getInputChoice();
            if (choice instanceof RecipeChoice.MaterialChoice mc
                    && mc.getChoices().size() > 1) {
                result.add(new MaterialChoiceInfo(mc, List.of("0")));
            }
        } else if (recipe instanceof StonecuttingRecipe stonecutting) {
            RecipeChoice choice = stonecutting.getInputChoice();
            if (choice instanceof RecipeChoice.MaterialChoice mc
                    && mc.getChoices().size() > 1) {
                result.add(new MaterialChoiceInfo(mc, List.of("0")));
            }
        }

        return result;
    }

    /**
     * 为指定变体构建原材料列表。
     */
    private static List<ItemStack> buildIngredientsForVariant(Recipe recipe,
            MaterialChoiceInfo target, Material selectedMaterial) {
        List<ItemStack> ingredients = new ArrayList<>();

        if (recipe instanceof ShapedRecipe shaped) {
            Map<Character, RecipeChoice> choiceMap = shaped.getChoiceMap();
            String[] shape = shaped.getShape();

            // 统计每个字符在网格中出现次数
            Map<Character, Integer> charCount = new HashMap<>();
            for (String row : shape) {
                for (char c : row.toCharArray()) {
                    if (choiceMap.containsKey(c)) {
                        charCount.put(c, charCount.getOrDefault(c, 0) + 1);
                    }
                }
            }

            for (Map.Entry<Character, RecipeChoice> entry : choiceMap.entrySet()) {
                char key = entry.getKey();
                int count = charCount.getOrDefault(key, 1);
                boolean isTarget = target.positions.contains(String.valueOf(key));

                ItemStack ingredient;
                if (isTarget) {
                    ingredient = new ItemStack(selectedMaterial, count);
                } else {
                    ingredient = resolveChoice(entry.getValue());
                    if (ingredient != null) {
                        ingredient = ingredient.clone();
                        ingredient.setAmount(count);
                    }
                }

                if (ingredient != null && !ingredient.getType().isAir()) {
                    ingredients.add(ingredient);
                }
            }
        } else if (recipe instanceof ShapelessRecipe shapeless) {
            List<RecipeChoice> choices = shapeless.getChoiceList();
            for (int i = 0; i < choices.size(); i++) {
                boolean isTarget = target.positions.contains(String.valueOf(i));
                if (isTarget) {
                    ingredients.add(new ItemStack(selectedMaterial, 1));
                } else {
                    addChoice(choices.get(i), ingredients);
                }
            }
        } else if (recipe instanceof CookingRecipe<?> cooking) {
            if (target.positions.contains("0")) {
                ingredients.add(new ItemStack(selectedMaterial, 1));
            } else {
                addChoice(cooking.getInputChoice(), ingredients);
            }
        } else if (recipe instanceof StonecuttingRecipe stonecutting) {
            if (target.positions.contains("0")) {
                ingredients.add(new ItemStack(selectedMaterial, 1));
            } else {
                addChoice(stonecutting.getInputChoice(), ingredients);
            }
        } else {
            // 其他类型不支持变体，返回默认
            return getIngredients(recipe);
        }

        return ingredients;
    }

    /**
     * 从任意配方类型中提取原材料列表（基础版本，不处理变体）。
     */
    public static List<ItemStack> getIngredients(Recipe recipe) {
        List<ItemStack> ingredients = new ArrayList<>();

        if (recipe instanceof ShapedRecipe shaped) {
            parseShapedRecipe(shaped, ingredients);
        } else if (recipe instanceof ShapelessRecipe shapeless) {
            parseShapelessRecipe(shapeless, ingredients);
        } else if (recipe instanceof CookingRecipe<?> cooking) {
            addChoice(cooking.getInputChoice(), ingredients);
        } else if (recipe instanceof SmithingTransformRecipe smithing) {
            addChoice(smithing.getTemplate(), ingredients);
            addChoice(smithing.getBase(), ingredients);
            addChoice(smithing.getAddition(), ingredients);
        } else if (recipe instanceof SmithingTrimRecipe trim) {
            addChoice(trim.getTemplate(), ingredients);
            addChoice(trim.getBase(), ingredients);
            addChoice(trim.getAddition(), ingredients);
        } else if (recipe instanceof StonecuttingRecipe stonecutting) {
            addChoice(stonecutting.getInputChoice(), ingredients);
        } else if (recipe instanceof TransmuteRecipe transmute) {
            addChoice(transmute.getInput(), ingredients);
            addChoice(transmute.getMaterial(), ingredients);
        }

        return ingredients;
    }

    private static void parseShapedRecipe(ShapedRecipe recipe, List<ItemStack> ingredients) {
        Map<Character, RecipeChoice> choiceMap = recipe.getChoiceMap();
        String[] shape = recipe.getShape();

        Map<Character, Integer> charCount = new HashMap<>();
        for (String row : shape) {
            for (char c : row.toCharArray()) {
                if (choiceMap.containsKey(c)) {
                    charCount.put(c, charCount.getOrDefault(c, 0) + 1);
                }
            }
        }

        for (Map.Entry<Character, RecipeChoice> entry : choiceMap.entrySet()) {
            RecipeChoice choice = entry.getValue();
            int count = charCount.getOrDefault(entry.getKey(), 1);

            if (choice == null) continue;
            ItemStack ingredient = resolveChoice(choice);
            if (ingredient != null && !ingredient.getType().isAir()) {
                ingredient = ingredient.clone();
                ingredient.setAmount(count);
                ingredients.add(ingredient);
            }
        }
    }

    private static void parseShapelessRecipe(ShapelessRecipe recipe, List<ItemStack> ingredients) {
        for (RecipeChoice choice : recipe.getChoiceList()) {
            addChoice(choice, ingredients);
        }
    }

    public static int getResultAmount(Recipe recipe) {
        return recipe.getResult() != null ? recipe.getResult().getAmount() : 1;
    }

    public static String getRecipeTypeName(Recipe recipe) {
        return switch (recipe) {
            case ShapedRecipe r -> "有序合成";
            case ShapelessRecipe r -> "无序合成";
            case FurnaceRecipe r -> "熔炉";
            case BlastingRecipe r -> "高炉";
            case SmokingRecipe r -> "烟熏炉";
            case CampfireRecipe r -> "营火";
            case SmithingTransformRecipe r -> "锻造升级";
            case SmithingTrimRecipe r -> "盔甲镶纹";
            case StonecuttingRecipe r -> "切石机";
            case TransmuteRecipe r -> "转化配方";
            default -> "未知";
        };
    }

    private static void addChoice(RecipeChoice choice, List<ItemStack> list) {
        if (choice == null) return;
        ItemStack resolved = resolveChoice(choice);
        if (resolved != null && !resolved.getType().isAir()) {
            list.add(resolved);
        }
    }

    private static ItemStack resolveChoice(RecipeChoice choice) {
        if (choice instanceof RecipeChoice.MaterialChoice materialChoice) {
            List<Material> materials = materialChoice.getChoices();
            if (!materials.isEmpty()) {
                return new ItemStack(materials.get(0), 1);
            }
        } else if (choice instanceof RecipeChoice.ExactChoice exactChoice) {
            List<ItemStack> choices = exactChoice.getChoices();
            if (!choices.isEmpty()) {
                return choices.get(0).clone();
            }
        }
        return null;
    }

    private static String getMaterialDisplayName(Material material) {
        String[] parts = material.name().toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (!sb.isEmpty()) sb.append(" ");
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    /**
     * 记录多选项 MaterialChoice 及其在配方中的位置。
     */
    private static class MaterialChoiceInfo {
        final RecipeChoice.MaterialChoice choice;
        final List<String> positions;

        MaterialChoiceInfo(RecipeChoice.MaterialChoice choice, List<String> positions) {
            this.choice = choice;
            this.positions = positions;
        }
    }
}
