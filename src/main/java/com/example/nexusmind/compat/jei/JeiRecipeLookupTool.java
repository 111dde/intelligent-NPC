package com.example.nexusmind.compat.jei;

import com.example.nexusmind.compat.ItemIdNormalize;
import com.example.nexusmind.tools.CompanionTool;
import com.example.nexusmind.tools.ToolContext;
import com.example.nexusmind.tools.ToolResult;
import com.example.nexusmind.tools.ToolSession;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Deep JEI-gated adapter: when JEI is loaded, look up crafting/smelting recipes
 * via the server {@link RecipeManager} (authoritative for dedicated servers too).
 * Does not import JEI classes so missing JEI never crashes classloading.
 */
public final class JeiRecipeLookupTool implements CompanionTool {

    public static final String ID = "nexus.jei.recipe";
    public static final String ARG_ITEM = "item";
    private static final int MAX_RECIPES = 3;
    private static final int MAX_INGREDIENT_OPTIONS = 3;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String description() {
        return "若已安装 JEI：按物品 id 查合成/熔炼配方。参数 item=命名空间:路径，省略则用手持主手物品。";
    }

    @Override
    public boolean available() {
        try {
            return ModList.get().isLoaded("jei");
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public Set<String> allowedArgs() {
        return Set.of(ARG_ITEM);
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
        ItemStack target = resolveTarget(args == null ? Map.of() : args, session);
        if (target.isEmpty()) {
            return ToolResult.deny("message.nexusmind.tool.jei.bad_item");
        }

        ServerLevel level = session.level();
        RecipeManager recipes = level.getServer().getRecipeManager();
        var access = level.registryAccess();
        List<String> lines = new ArrayList<>();

        collectCrafting(recipes, access, target, lines);
        collectCooking(recipes, RecipeType.SMELTING, "熔炼", access, target, lines);
        collectCooking(recipes, RecipeType.BLASTING, "高炉", access, target, lines);
        collectCooking(recipes, RecipeType.SMOKING, "烟熏", access, target, lines);

        if (lines.isEmpty()) {
            return ToolResult.success("JEI 在，但我这边没查到 "
                    + label(target) + " 的合成或熔炼配方。");
        }
        StringBuilder out = new StringBuilder();
        out.append("查到 ").append(label(target)).append(" 的做法：");
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                out.append('；');
            }
            out.append(lines.get(i));
        }
        return ToolResult.success(out.toString());
    }

    private static ItemStack resolveTarget(Map<String, String> args, ToolSession session) {
        String raw = args.getOrDefault(ARG_ITEM, "").trim();
        if (raw.isEmpty() || "hand".equalsIgnoreCase(raw) || "mainhand".equalsIgnoreCase(raw)) {
            ItemStack held = session.player().getMainHandItem();
            return held == null ? ItemStack.EMPTY : held.copy();
        }
        String normalized = ItemIdNormalize.normalize(raw);
        if (normalized == null) {
            return ItemStack.EMPTY;
        }
        ResourceLocation id = ResourceLocation.tryParse(normalized);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        return new ItemStack(item);
    }

    private static void collectCrafting(
            RecipeManager recipes,
            net.minecraft.core.RegistryAccess access,
            ItemStack target,
            List<String> lines) {
        if (lines.size() >= MAX_RECIPES) {
            return;
        }
        for (RecipeHolder<?> holder : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack result = holder.value().getResultItem(access);
            if (!isSameItemId(result, target)) {
                continue;
            }
            String ingredients = formatIngredients(holder.value().getIngredients());
            int count = Math.max(1, result.getCount());
            lines.add("合成→" + count + "×" + label(result) + "，材料：" + ingredients);
            if (lines.size() >= MAX_RECIPES) {
                return;
            }
        }
    }

    private static <C extends net.minecraft.world.item.crafting.RecipeInput, T extends net.minecraft.world.item.crafting.Recipe<C>>
    void collectCooking(
            RecipeManager recipes,
            RecipeType<T> type,
            String kind,
            net.minecraft.core.RegistryAccess access,
            ItemStack target,
            List<String> lines) {
        if (lines.size() >= MAX_RECIPES) {
            return;
        }
        for (RecipeHolder<T> holder : recipes.getAllRecipesFor(type)) {
            ItemStack result = holder.value().getResultItem(access);
            if (!isSameItemId(result, target)) {
                continue;
            }
            String ingredients = formatIngredients(holder.value().getIngredients());
            int count = Math.max(1, result.getCount());
            lines.add(kind + "→" + count + "×" + label(result) + "，材料：" + ingredients);
            if (lines.size() >= MAX_RECIPES) {
                return;
            }
        }
    }

    private static boolean isSameItemId(ItemStack a, ItemStack b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return false;
        }
        return a.getItem() == b.getItem();
    }

    private static String formatIngredients(List<Ingredient> ingredients) {
        if (ingredients == null || ingredients.isEmpty()) {
            return "（无）";
        }
        List<String> parts = new ArrayList<>();
        for (Ingredient ing : ingredients) {
            if (ing.isEmpty()) {
                continue;
            }
            ItemStack[] stacks = ing.getItems();
            if (stacks.length == 0) {
                continue;
            }
            LinkedHashSet<String> options = new LinkedHashSet<>();
            for (ItemStack stack : stacks) {
                if (!stack.isEmpty()) {
                    options.add(label(stack));
                }
                if (options.size() >= MAX_INGREDIENT_OPTIONS) {
                    break;
                }
            }
            if (options.isEmpty()) {
                continue;
            }
            parts.add(String.join("/", options));
        }
        return parts.isEmpty() ? "（无）" : String.join(" + ", parts);
    }

    private static String label(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "空";
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String id = key == null ? "unknown" : key.toString();
        String name = stack.getHoverName().getString();
        if (name == null || name.isBlank() || name.equals(id)) {
            return id;
        }
        return name + "(" + id + ")";
    }
}
