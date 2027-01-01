package com.mcumod.phases.stark.craft;

import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * One kind of making: a table, a stonecutter, whatever machine. The chain of crafts knows nothing of them but this; whoever has another kind adds
 * it with {@link CraftMethods#register}.
 */
public interface CraftMethod {

	/**
	 * What a recipe asks for and gives.
	 *
	 * @param slots   what goes where, empty where nothing does
	 * @param station the block that does it, and has to touch the workshop; null when the workshop does it itself
	 */
	record Recipe(List<Optional<Ingredient>> slots, ItemStack makes, Item station) {
	}

	/** Null for a recipe that is none of its business, or that nobody can tell how to lay out. */
	Recipe read(ServerLevel level, RecipeHolder<?> holder);

	/**
	 * What comes out of it, with what is left of the ingredients; empty if it does not work after all. Never asked of a machine.
	 *
	 * @param laid one for each slot
	 */
	default List<ItemStack> make(ServerLevel level, RecipeHolder<?> holder, List<ItemStack> laid) {
		return List.of();
	}
}
