package com.example.nexusmind.compat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Shared item resolve / label helpers for recipe-style companion tools. */
public final class RecipeTextHelper {

    public static final String ARG_ITEM = "item";
    private static final int MAX_INGREDIENT_OPTIONS = 3;

    private RecipeTextHelper() {
    }

    public static ItemStack resolveTarget(Map<String, String> args, ServerPlayer player) {
        String raw = args == null ? "" : args.getOrDefault(ARG_ITEM, "").trim();
        if (raw.isEmpty() || "hand".equalsIgnoreCase(raw) || "mainhand".equalsIgnoreCase(raw)) {
            ItemStack held = player.getMainHandItem();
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

    public static boolean sameItemId(ItemStack a, ItemStack b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return false;
        }
        return a.getItem() == b.getItem();
    }

    public static boolean ingredientHasItem(Ingredient ingredient, ItemStack target) {
        if (ingredient == null || ingredient.isEmpty() || target == null || target.isEmpty()) {
            return false;
        }
        for (ItemStack stack : ingredient.getItems()) {
            if (sameItemId(stack, target)) {
                return true;
            }
        }
        return false;
    }

    public static String formatIngredients(List<Ingredient> ingredients) {
        if (ingredients == null || ingredients.isEmpty()) {
            return "（无）";
        }
        List<String> parts = new ArrayList<>();
        for (Ingredient ing : ingredients) {
            if (ing == null || ing.isEmpty()) {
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
            if (!options.isEmpty()) {
                parts.add(String.join("/", options));
            }
        }
        return parts.isEmpty() ? "（无）" : String.join(" + ", parts);
    }

    public static String label(ItemStack stack) {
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

    public static String joinLines(String head, List<String> lines) {
        StringBuilder out = new StringBuilder(head);
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                out.append('；');
            }
            out.append(lines.get(i));
        }
        return out.toString();
    }
}
