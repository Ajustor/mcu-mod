package com.mcumod.phases.stark.station;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.enchantment.Repairable;

/**
 * The metal a piece of a suit is repaired with, read off the game's own data: what an anvil takes for it, or else the ingot there is most of in
 * its recipe, and as many of them as {@link RepairRules#ingots} makes of that recipe. Nothing but metal: never a circuit.
 *
 * @param items  any of them will do; empty when there is nothing to repair it with
 * @param ingots for a piece that was about to break
 */
record RepairMetal(HolderSet<Item> items, int ingots) {

	/** Gone with the recipes when they are read again. */
	private static final Map<RecipeManager, Map<Item, RepairMetal>> KNOWN = new WeakHashMap<>();

	static RepairMetal of(ServerLevel level, ItemStack piece) {
		return KNOWN.computeIfAbsent(level.recipeAccess(), recipes -> new HashMap<>()).computeIfAbsent(piece.getItem(), item -> read(level, piece));
	}

	boolean is(Item item) {
		return items.contains(item.builtInRegistryHolder());
	}

	Component name() {
		return items.size() == 0 ? Component.empty() : new ItemStack(items.get(0)).getHoverName();
	}

	private static RepairMetal read(ServerLevel level, ItemStack piece) {
		Repairable anvil = piece.get(DataComponents.REPAIRABLE);
		HolderSet<Item> items = anvil == null ? HolderSet.empty() : anvil.items();
		Map<Holder<Item>, Integer> metals = Map.of();
		ContextMap context = SlotDisplayContext.fromLevel(level);
		for (RecipeHolder<?> holder : level.recipeAccess().getRecipes()) {
			if (!(holder.value() instanceof CraftingRecipe recipe) || recipe.display().stream().noneMatch(d -> d.result().resolveForFirstStack(context).is(piece.getItem()))) continue;
			Map<Holder<Item>, Integer> there = metals(recipe.placementInfo(), items, piece);
			if (sum(there) > sum(metals)) metals = there;
		}
		if (items.size() == 0 && !metals.isEmpty()) items = HolderSet.direct(List.of(metals.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey()));
		return new RepairMetal(items, RepairRules.ingots(sum(metals)));
	}

	private static int sum(Map<Holder<Item>, Integer> metals) {
		return metals.values().stream().mapToInt(Integer::intValue).sum();
	}

	/** How many slots each metal fills. None for a recipe that changes a piece there already is. */
	private static Map<Holder<Item>, Integer> metals(PlacementInfo recipe, HolderSet<Item> anvil, ItemStack piece) {
		Map<Holder<Item>, Integer> metals = new HashMap<>();
		for (int slot : recipe.slotsToIngredientIndex()) {
			if (slot == PlacementInfo.EMPTY_SLOT) continue;
			Ingredient ingredient = recipe.ingredients().get(slot);
			if (ingredient.test(piece)) return Map.of();
			ingredient.items().filter(item -> item.is(ConventionalItemTags.INGOTS) || anvil.contains(item)).findFirst().ifPresent(item -> metals.merge(item, 1, Integer::sum));
		}
		return metals;
	}
}
