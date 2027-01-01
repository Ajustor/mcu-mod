package com.mcumod.phases.stark.craft;

import com.mcumod.McuMod;
import com.mcumod.phases.falcon.FalconPlans;
import com.mcumod.phases.stark.craft.CraftPlan.Need;
import com.mcumod.phases.stark.craft.CraftPlan.Way;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.gamerules.GameRules;

/** Every way there is to make something, by the very recipes that are loaded. */
public final class CraftMethods {

	/** How a way is done. @param slots for each place, which of its needs goes there; -1 for none */
	public record How(CraftMethod method, RecipeHolder<?> holder, List<Integer> slots, Item station) {
		public boolean isByHand() {
			return station == null;
		}
	}

	/** @param stations every block some recipe needs: it is a machine, and no chest */
	record Known(Map<Item, List<Way<Item, How>>> ways, Set<Item> stations) {
	}

	/** Gone with the recipes when they are read again. */
	static final Map<RecipeManager, Known> KNOWN = new WeakHashMap<>();
	private static final List<CraftMethod> ALL = new ArrayList<>(List.of(new Table(), new Stonecutter(), new Smithing(), new Machine()));

	private CraftMethods() {
	}

	/** While the mod starts. Asked before those already there. */
	public static void register(CraftMethod method) {
		ALL.addFirst(method);
	}

	static Known known(ServerLevel level) {
		return KNOWN.computeIfAbsent(level.recipeAccess(), recipes -> read(level, recipes));
	}

	/** Whether that recipe is for them: the game's own rule, and the wings of whoever found their plans. @param player null when they are away */
	public static boolean isOpen(ServerLevel level, ServerPlayer player, RecipeHolder<?> holder) {
		if (holder.id().identifier().equals(McuMod.id("falcon_wings")) && (player == null || !FalconPlans.knows(player))) return false;
		return holder.value().isSpecial() || !level.getGameRules().get(GameRules.LIMITED_CRAFTING) || player != null && player.getRecipeBook().contains(holder.id());
	}

	private static Known read(ServerLevel level, RecipeManager recipes) {
		Map<Item, List<Way<Item, How>>> ways = new HashMap<>();
		for (RecipeHolder<?> holder : recipes.getRecipes()) {
			if (holder.value().isSpecial()) continue;
			for (CraftMethod method : ALL) {
				if (!(method.read(level, holder) instanceof CraftMethod.Recipe recipe)) continue;
				if (way(method, holder, recipe) instanceof Way<Item, How> way) ways.computeIfAbsent(way.makes(), key -> new ArrayList<>()).add(way);
				break;
			}
		}
		// By the workshop itself first; a block is only broken up when there is no other way.
		ways.replaceAll((made, all) -> all.stream().sorted(Comparator.comparing((Way<Item, How> way) -> isBack(ways, way)).thenComparing(way -> !way.how().isByHand())
				.thenComparing(way -> way.how().holder.id().identifier().toString())).toList());
		return new Known(ways, ways.values().stream().flatMap(List::stream).map(way -> way.how().station).filter(java.util.Objects::nonNull).collect(Collectors.toSet()));
	}

	/** What it takes is itself made of what it gives: nine ingots and their block. */
	private static boolean isBack(Map<Item, List<Way<Item, How>>> ways, Way<Item, How> way) {
		if (way.needs().size() != 1) return false;
		return way.needs().getFirst().options().stream().anyMatch(one -> ways.getOrDefault(one, List.of()).stream().anyMatch(other -> other.needs().size() == 1 && other.needs().getFirst().options().contains(way.makes())));
	}

	private static Way<Item, How> way(CraftMethod method, RecipeHolder<?> holder, CraftMethod.Recipe recipe) {
		if (recipe.makes().isEmpty()) return null;
		List<List<Item>> options = new ArrayList<>();
		List<Integer> counts = new ArrayList<>(), slots = new ArrayList<>();
		for (Optional<Ingredient> slot : recipe.slots()) {
			if (slot.isEmpty()) {
				slots.add(-1);
				continue;
			}
			List<Item> some = items(slot.get());
			if (some.isEmpty()) return null;
			int at = options.indexOf(some);
			if (at < 0) {
				at = options.size();
				options.add(some);
				counts.add(0);
			}
			counts.set(at, counts.get(at) + 1);
			slots.add(at);
		}
		// A furnace turns whatever is made of iron into a nugget: nobody asked for their sword to go there.
		if (recipe.station() != null) options.replaceAll(some -> some.stream().filter(one -> !new ItemStack(one).isDamageableItem()).toList());
		if (options.isEmpty() || options.stream().anyMatch(List::isEmpty)) return null;
		List<Need<Item>> needs = new ArrayList<>();
		for (int i = 0; i < options.size(); i++) needs.add(new Need<>(options.get(i), counts.get(i)));
		return new Way<>(new How(method, holder, List.copyOf(slots), recipe.station()), List.copyOf(needs), recipe.makes().getItem(), recipe.makes().getCount());
	}

	@SuppressWarnings("deprecation")
	private static List<Item> items(Ingredient ingredient) {
		return ingredient.items().map(Holder::value).toList();
	}

	private static ItemStack shown(ServerLevel level, RecipeDisplay display) {
		ContextMap context = SlotDisplayContext.fromLevel(level);
		return display.result().resolveForFirstStack(context);
	}

	// ------------------------------------------------------------------------------------------------ by the workshop itself

	private static final class Table implements CraftMethod {

		@Override
		public Recipe read(ServerLevel level, RecipeHolder<?> holder) {
			if (!(holder.value() instanceof CraftingRecipe recipe) || recipe.display().isEmpty()) return null;
			ItemStack makes = shown(level, recipe.display().getFirst());
			if (recipe instanceof ShapedRecipe shaped) return new Recipe(shaped.getIngredients(), makes, null);
			if (recipe.placementInfo().isImpossibleToPlace()) return null;
			return new Recipe(recipe.placementInfo().ingredients().stream().map(Optional::of).toList(), makes, null);
		}

		@Override
		public List<ItemStack> make(ServerLevel level, RecipeHolder<?> holder, List<ItemStack> laid) {
			CraftingRecipe recipe = (CraftingRecipe) holder.value();
			int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : Math.min(3, laid.size());
			List<ItemStack> all = new ArrayList<>(laid);
			while (all.size() % width != 0) all.add(ItemStack.EMPTY);
			CraftingInput input = CraftingInput.of(width, all.size() / width, all);
			if (!recipe.matches(input, level)) return List.of();
			List<ItemStack> out = new ArrayList<>(List.of(recipe.assemble(input)));
			out.addAll(recipe.getRemainingItems(input));
			return out;
		}
	}

	private static final class Stonecutter implements CraftMethod {

		@Override
		public Recipe read(ServerLevel level, RecipeHolder<?> holder) {
			return holder.value() instanceof StonecutterRecipe recipe ? new Recipe(List.of(Optional.of(recipe.input())), shown(level, recipe.display().getFirst()), null) : null;
		}

		@Override
		public List<ItemStack> make(ServerLevel level, RecipeHolder<?> holder, List<ItemStack> laid) {
			return List.of(((StonecutterRecipe) holder.value()).assemble(new SingleRecipeInput(laid.getFirst())));
		}
	}

	private static final class Smithing implements CraftMethod {

		@Override
		public Recipe read(ServerLevel level, RecipeHolder<?> holder) {
			return holder.value() instanceof SmithingTransformRecipe recipe
					? new Recipe(List.of(recipe.templateIngredient(), Optional.of(recipe.baseIngredient()), recipe.additionIngredient()), shown(level, recipe.display().getFirst()), null) : null;
		}

		@Override
		public List<ItemStack> make(ServerLevel level, RecipeHolder<?> holder, List<ItemStack> laid) {
			return List.of(((SmithingTransformRecipe) holder.value()).assemble(new SmithingRecipeInput(laid.get(0), laid.get(1), laid.get(2))));
		}
	}

	// ------------------------------------------------------------------------------------------------ by a machine

	/** Furnaces, and the machines of any mod whose recipes say where they are done, what they take and what they give. */
	private static final class Machine implements CraftMethod {

		@Override
		public Recipe read(ServerLevel level, RecipeHolder<?> holder) {
			net.minecraft.world.item.crafting.Recipe<?> recipe = holder.value();
			if (recipe instanceof CraftingRecipe || recipe.display().isEmpty() || recipe.placementInfo().isImpossibleToPlace()) return null;
			Item station = recipe.display().getFirst().craftingStation().resolveForFirstStack(SlotDisplayContext.fromLevel(level)).getItem();
			if (station == Items.AIR || station == Items.CAMPFIRE || station == Items.SMITHING_TABLE) return null;
			return new Recipe(recipe.placementInfo().ingredients().stream().map(Optional::of).toList(), shown(level, recipe.display().getFirst()), station);
		}
	}
}
