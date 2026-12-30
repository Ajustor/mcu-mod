package com.mcumod.phases.phase1.world;

import com.mcumod.McuMod;
import com.mcumod.core.world.Grain;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.network.Filterable;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.LecternBlockEntity;

/**
 * What is not a block around the meteorite: the beasts its light draws, and what the miner left in his gallery. Each comes once, along
 * with the land it is on, and never again.
 */
public final class MeteoriteLife {

	/** The beasts that came for the light. */
	public static final String DRAWN = "mcu.drawn_to_the_light";
	/** How far from their place they wander. */
	private static final int HOME = 9;
	/** Pages of the notebook, {@code book.mcu.miner.1} and on. */
	static final int PAGES = 5;

	private MeteoriteLife() {
	}

	private static double chance(WorldGenLevel level, BlockPos pos) {
		return new Grain(level.getSeed()).at(pos.getX(), pos.getY(), pos.getZ());
	}

	/** Those of the land around, that stay there from then on. */
	static void beast(WorldGenLevel level, BlockPos pos, Rotation turn) {
		double chance = chance(level, pos);
		EntityType<? extends Mob> type = level.getBiome(pos).is(BiomeTags.IS_JUNGLE) ? chance < 0.65 ? EntityTypes.PARROT : EntityTypes.OCELOT : chance < 0.6 ? EntityTypes.ARMADILLO : EntityTypes.RABBIT;
		Mob beast = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (beast == null) return;
		beast.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, (float) (chance * 360), 0);
		beast.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
		beast.setHomeTo(pos, HOME);
		beast.setPersistenceRequired();
		beast.addTag(DRAWN);
		level.addFreshEntity(beast);
	}

	static void cart(WorldGenLevel level, BlockPos pos, Rotation turn) {
		var cart = EntityTypes.MINECART.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (cart == null) return;
		cart.setInitialPos(pos.getX() + 0.5, pos.getY() + 0.0625, pos.getZ() + 0.5);
		level.addFreshEntity(cart);
	}

	static void chest(WorldGenLevel level, BlockPos pos, Rotation turn) {
		RandomSource random = RandomSource.create(Double.doubleToLongBits(chance(level, pos)));
		RandomizableContainer.setBlockEntityLootTable(level, random, pos, ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("chests/miner_gallery")));
	}

	static void notebook(WorldGenLevel level, BlockPos pos, Rotation turn) {
		if (level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) lectern.setBook(notebook());
	}

	/** Signed by nobody, and read in the language of whoever opens it. */
	static ItemStack notebook() {
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		List<Filterable<Component>> pages = IntStream.rangeClosed(1, PAGES).mapToObj(i -> Filterable.passThrough((Component) Component.translatable("book.mcu.miner." + i))).toList();
		book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(""), "", 0, pages, true));
		book.set(DataComponents.ITEM_NAME, Component.translatable("book.mcu.miner"));
		return book;
	}
}
