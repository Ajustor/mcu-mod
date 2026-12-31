package com.mcumod.phases.stark.line;

import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.gamerules.GameRules;

/** What the line knows how to make: the suits whose four pieces a crafting table makes, by the very recipes that are loaded. */
final class LineRecipes {

	/** The first one is made by hand in a cave, and nanites come out of their housings. */
	private static final int FIRST = 2, LAST = 47;
	private static final Pattern MARK = Pattern.compile("mark(\\d{1,3})");
	/** Gone with the recipes when they are read again. */
	static final Map<RecipeManager, Map<Item, List<Way>>> KNOWN = new WeakHashMap<>();

	/** One way to make a piece. @param slots the squares of a table it fills, from the top left */
	record Way(RecipeHolder<?> holder, CraftingRecipe recipe, int width, int height, List<Optional<Ingredient>> slots) {

		ResourceKey<Recipe<?>> id() {
			return holder.id();
		}

		/** What is laid on the table. @param given one for each ingredient, in the order of the slots that are not empty */
		CraftingInput table(List<ItemStack> given) {
			List<ItemStack> all = new ArrayList<>();
			int next = 0;
			for (Optional<Ingredient> slot : slots) all.add(slot.isEmpty() ? ItemStack.EMPTY : given.get(next++));
			return CraftingInput.of(width, height, all);
		}

		List<Ingredient> ingredients() {
			return slots.stream().flatMap(Optional::stream).toList();
		}
	}

	private LineRecipes() {
	}

	private static int number(SuitDefinition suit) {
		Matcher mark = MARK.matcher(suit.id());
		return mark.matches() ? Integer.parseInt(mark.group(1)) : 0;
	}

	/** In the order they were built in. */
	static List<SuitDefinition> suits(ServerLevel level) {
		Map<SuitDefinition, Map<SuitPiece, Item>> all = new HashMap<>();
		for (Item item : BuiltInRegistries.ITEM) {
			if (item instanceof MarkSuitPieceItem one && number(one.suit()) >= FIRST && number(one.suit()) <= LAST) all.computeIfAbsent(one.suit(), key -> new EnumMap<>(SuitPiece.class)).put(one.piece(), item);
		}
		Map<Item, List<Way>> ways = ways(level);
		all.values().removeIf(pieces -> pieces.size() < SuitPiece.values().length || !ways.keySet().containsAll(pieces.values()));
		return all.keySet().stream().sorted(Comparator.comparingInt(LineRecipes::number)).toList();
	}

	/** Null if it is not one of those it makes. */
	static SuitDefinition suit(ServerLevel level, String id) {
		return suits(level).stream().filter(suit -> suit.id().equals(id)).findFirst().orElse(null);
	}

	static List<Way> ways(ServerLevel level, SuitDefinition suit, SuitPiece piece) {
		for (Map.Entry<Item, List<Way>> each : ways(level).entrySet()) if (each.getKey() instanceof MarkSuitPieceItem one && one.suit() == suit && one.piece() == piece) return each.getValue();
		return List.of();
	}

	/** Whether a table would let them: the game's own rule, and nothing of ours. */
	static boolean isOpen(ServerPlayer player, Way way) {
		if (way.id().identifier().equals(com.mcumod.McuMod.id("falcon_wings")) && !com.mcumod.phases.falcon.FalconPlans.knows(player)) return false;
		return way.recipe.isSpecial() || !player.level().getGameRules().get(GameRules.LIMITED_CRAFTING) || player.getRecipeBook().contains(way.id());
	}

	private static Map<Item, List<Way>> ways(ServerLevel level) {
		return KNOWN.computeIfAbsent(level.recipeAccess(), recipes -> read(level, recipes));
	}

	private static Map<Item, List<Way>> read(ServerLevel level, RecipeManager recipes) {
		ContextMap context = SlotDisplayContext.fromLevel(level);
		Map<Item, List<Way>> all = new HashMap<>();
		for (RecipeHolder<?> holder : recipes.getRecipes()) {
			if (!(holder.value() instanceof CraftingRecipe recipe) || recipe.display().isEmpty()) continue;
			Item made = recipe.display().getFirst().result().resolveForFirstStack(context).getItem();
			if (made instanceof MarkSuitPieceItem && way(holder, recipe) instanceof Way way) all.computeIfAbsent(made, key -> new ArrayList<>()).add(way);
		}
		all.values().forEach(ways -> ways.sort(Comparator.comparing(way -> way.id().identifier().toString())));
		return all;
	}

	/** Null for one that nobody can tell how to lay out. */
	private static Way way(RecipeHolder<?> holder, CraftingRecipe recipe) {
		if (recipe instanceof ShapedRecipe shaped) return new Way(holder, recipe, shaped.getWidth(), shaped.getHeight(), shaped.getIngredients());
		if (recipe.placementInfo().isImpossibleToPlace()) return null;
		List<Optional<Ingredient>> slots = new ArrayList<>(recipe.placementInfo().ingredients().stream().map(Optional::of).toList());
		int width = Math.min(3, slots.size());
		if (width == 0 || slots.size() > 9) return null;
		while (slots.size() % width != 0) slots.add(Optional.empty());
		return new Way(holder, recipe, width, slots.size() / width, List.copyOf(slots));
	}
}
