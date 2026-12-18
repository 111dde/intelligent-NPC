package com.example.nexusmind.compat.farmersdelight;

import com.example.nexusmind.compat.RecipeTextHelper;
import com.example.nexusmind.tools.CompanionTool;
import com.example.nexusmind.tools.ToolContext;
import com.example.nexusmind.tools.ToolResult;
import com.example.nexusmind.tools.ToolSession;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Deep Farmer's Delight adapter: cooking-pot and cutting-board recipes via
 * registered recipe types ({@code farmersdelight:cooking} / {@code cutting}).
 * No FD class imports — missing jar never crashes classloading.
 */
public final class FarmersDelightRecipeTool implements CompanionTool {

    public static final String ID = "nexus.farmersdelight.recipe";
    private static final String MOD_ID = "farmersdelight";
    private static final int MAX_RECIPES = 4;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String description() {
        return "若已安装农夫乐事：查灶台锅烹饪与砧板切割。参数 item=命名空间:路径，省略则用手持主手物品。";
    }

    @Override
    public boolean available() {
        try {
            return ModList.get().isLoaded(MOD_ID);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public Set<String> allowedArgs() {
        return Set.of(RecipeTextHelper.ARG_ITEM);
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, String> args) {
        return ToolResult.deny("message.nexusmind.tool.denied");
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, String> args, ToolSession session) {
        if (session == null || !session.live()) {
            return ToolResult.deny("message.nexusmind.tool.denied");
        }
        ItemStack target = RecipeTextHelper.resolveTarget(args == null ? Map.of() : args, session.player());
        if (target.isEmpty()) {
            return ToolResult.deny("message.nexusmind.tool.farmersdelight.bad_item");
        }

        ServerLevel level = session.level();
        RecipeManager recipes = level.getServer().getRecipeManager();
        var access = level.registryAccess();
        List<String> lines = new ArrayList<>();

        collectByOutput(recipes, recipeType("cooking"), "灶台锅", access, target, lines);
        collectCutting(recipes, access, target, lines);

        if (lines.isEmpty()) {
            return ToolResult.success("农夫乐事在，但我这边没查到 "
                    + RecipeTextHelper.label(target) + " 的灶台锅或砧板做法。");
        }
        return ToolResult.success(RecipeTextHelper.joinLines(
                "农夫乐事里 " + RecipeTextHelper.label(target) + "：", lines));
    }

    private static void collectByOutput(
            RecipeManager recipes,
            @Nullable RecipeType<?> type,
            String kind,
            net.minecraft.core.RegistryAccess access,
            ItemStack target,
            List<String> lines) {
        if (type == null || lines.size() >= MAX_RECIPES) {
            return;
        }
        for (RecipeHolder<?> holder : allOf(recipes, type)) {
            ItemStack result = holder.value().getResultItem(access);
            if (!RecipeTextHelper.sameItemId(result, target)) {
                continue;
            }
            String ingredients = RecipeTextHelper.formatIngredients(holder.value().getIngredients());
            int count = Math.max(1, result.getCount());
            lines.add(kind + "→" + count + "×" + RecipeTextHelper.label(result) + "，材料：" + ingredients);
            if (lines.size() >= MAX_RECIPES) {
                return;
            }
        }
    }

    private static void collectCutting(
            RecipeManager recipes,
            net.minecraft.core.RegistryAccess access,
            ItemStack target,
            List<String> lines) {
        RecipeType<?> type = recipeType("cutting");
        if (type == null || lines.size() >= MAX_RECIPES) {
            return;
        }
        for (RecipeHolder<?> holder : allOf(recipes, type)) {
            Recipe<?> recipe = holder.value();
            ItemStack result = recipe.getResultItem(access);
            List<Ingredient> ingredients = recipe.getIngredients();
            boolean asOutput = RecipeTextHelper.sameItemId(result, target);
            boolean asInput = false;
            for (Ingredient ing : ingredients) {
                if (RecipeTextHelper.ingredientHasItem(ing, target)) {
                    asInput = true;
                    break;
                }
            }
            if (!asOutput && !asInput) {
                continue;
            }
            String materials = RecipeTextHelper.formatIngredients(ingredients);
            String toolHint = cuttingToolHint(recipe);
            StringBuilder line = new StringBuilder("砧板");
            if (asInput && !asOutput) {
                line.append("切 ").append(materials).append("→")
                        .append(Math.max(1, result.getCount())).append('×')
                        .append(RecipeTextHelper.label(result));
            } else {
                line.append("→").append(Math.max(1, result.getCount())).append('×')
                        .append(RecipeTextHelper.label(result))
                        .append("，原料：").append(materials);
            }
            if (!toolHint.isBlank()) {
                line.append("，工具：").append(toolHint);
            }
            lines.add(line.toString());
            if (lines.size() >= MAX_RECIPES) {
                return;
            }
        }
    }

    /** Best-effort: CuttingBoardRecipe#getTool via reflection when FD is present. */
    private static String cuttingToolHint(Recipe<?> recipe) {
        try {
            var method = recipe.getClass().getMethod("getTool");
            Object tool = method.invoke(recipe);
            if (tool instanceof Ingredient ingredient) {
                return RecipeTextHelper.formatIngredients(List.of(ingredient));
            }
        } catch (ReflectiveOperationException ignored) {
            // Soft — tool line is optional.
        }
        return "";
    }

    @Nullable
    private static RecipeType<?> recipeType(String path) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
        if (!BuiltInRegistries.RECIPE_TYPE.containsKey(id)) {
            return null;
        }
        return BuiltInRegistries.RECIPE_TYPE.get(id);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<RecipeHolder<?>> allOf(RecipeManager recipes, RecipeType<?> type) {
        List holders = recipes.getAllRecipesFor((RecipeType) type);
        return holders;
    }
}
