package com.mcumod.phases.wakanda.world;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase3.block.Phase3Blocks;
import com.mcumod.phases.wakanda.WakandaPlan.Mat;
import com.mcumod.phases.wakanda.WakandaPlan;
import com.mcumod.phases.wakanda.block.WakandaBlocks;
import com.mcumod.village.McuVillagers;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/** Puts {@link WakandaPlan} in a world, one column at a time: a chunk that generates only ever writes within itself. */
public final class WakandaCity {

	private static final Map<Mat, BlockState> PALETTE = new EnumMap<>(Mat.class);
	/** How tall what grows in a savanna may be. */
	private static final int PLANTS = 18;
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	/** How high the land was there before the city: the first free block. */
	public interface Natural {
		int at(int x, int z);
	}

	private WakandaCity() {
	}

	/** @param middle the block one walks on in the middle of the plaza; @param within only there */
	public static void draw(WorldGenLevel level, BlockPos middle, BoundingBox within, Natural natural, RandomSource random) {
		int x0 = Math.max(within.minX(), middle.getX() - WakandaPlan.RIM), x1 = Math.min(within.maxX(), middle.getX() + WakandaPlan.RIM);
		int z0 = Math.max(within.minZ(), middle.getZ() - WakandaPlan.RIM), z1 = Math.min(within.maxZ(), middle.getZ() + WakandaPlan.RIM);
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
			double far = Math.hypot(x - middle.getX(), z - middle.getZ());
			if (far < WakandaPlan.RIM) column(level, middle, x, z, far, natural.at(x, z) - 1, random);
		}
	}

	/** @param surface the highest natural block there */
	/** The whole tree, crown included: nothing would make its leaves wither here. */
	private static void fell(WorldGenLevel level, BlockPos trunk) {
		ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(trunk));
		level.setBlock(trunk, Blocks.AIR.defaultBlockState(), QUIET);
		while (!next.isEmpty()) {
			BlockPos at = next.poll();
			for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
				if (Math.max(Math.abs(near.getX() - trunk.getX()), Math.abs(near.getZ() - trunk.getZ())) > 7) continue;
				BlockState state = level.getBlockState(near);
				if (!state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES)) continue;
				level.setBlock(near, Blocks.AIR.defaultBlockState(), QUIET);
				next.add(near.immutable());
			}
		}
	}

	private static void column(WorldGenLevel level, BlockPos middle, int x, int z, double far, int surface, RandomSource random) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int ground = middle.getY(), land = WakandaPlan.land(far, surface, ground);
		BlockState top = level.getBlockState(pos.set(x, surface, z));
		if (!top.getFluidState().isEmpty() || !top.isSolidRender()) top = Blocks.GRASS_BLOCK.defaultBlockState();
		for (int y = land + 1; y <= surface; y++) level.setBlock(pos.set(x, y, z), Blocks.AIR.defaultBlockState(), QUIET);
		// What the chunk next to this one has already sown here, and which would be left hanging.
		if (land < surface || far <= WakandaPlan.CORE + 1) for (int y = Math.max(land, surface) + 1; y <= surface + PLANTS; y++) {
			BlockState there = level.getBlockState(pos.set(x, y, z));
			if (there.is(BlockTags.LOGS)) fell(level, pos.immutable());
			else if (!there.isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
		}
		// Down to what was there, and through what caves left just under it.
		boolean moved = land != surface || far <= WakandaPlan.CORE + 1;
		if (moved) for (int y = land, depth = 0; y > level.getMinY() && (y >= surface - 3 || depth < 8); y--, depth++) {
			BlockState here = level.getBlockState(pos.set(x, y, z));
			if (depth == 0) level.setBlock(pos, top, QUIET);
			else if (y > surface || here.isAir() || !here.getFluidState().isEmpty()) level.setBlock(pos, depth < 4 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState(), QUIET);
		}
		int dx = x - middle.getX(), dz = z - middle.getZ();
		for (int y = WakandaPlan.LOWEST; y <= WakandaPlan.HIGHEST; y++) {
			Mat mat = WakandaPlan.at(dx, y, dz);
			if (mat == Mat.KEEP) continue;
			pos.set(x, ground + y, z);
			if (mat == Mat.AIR && level.isEmptyBlock(pos)) continue;
			level.setBlock(pos, state(mat), QUIET);
			if (mat == Mat.CHEST_SOUTH || mat == Mat.CHEST_EAST) RandomizableContainer.setBlockEntityLootTable(level, random, pos, chest(mat == Mat.CHEST_SOUTH ? "wakanda_treasury" : "wakanda_laboratory"));
		}
	}

	private static ResourceKey<LootTable> chest(String name) {
		return ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("chests/" + name));
	}

	/** Not read before everything is registered. */
	private static synchronized BlockState state(Mat mat) {
		return PALETTE.computeIfAbsent(mat, WakandaCity::find);
	}

	private static BlockState stairs(Direction facing) {
		return WakandaBlocks.STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing);
	}

	private static BlockState find(Mat mat) {
		return switch (mat) {
			case KEEP, AIR -> Blocks.AIR.defaultBlockState();
			case GRASS -> Blocks.GRASS_BLOCK.defaultBlockState();
			case DIRT -> Blocks.DIRT.defaultBlockState();
			// Nothing springs from it and no ore replaces it.
			case ROCK -> Blocks.DRIPSTONE_BLOCK.defaultBlockState();
			case ORE_ROCK -> Blocks.SMOOTH_BASALT.defaultBlockState();
			case CLAY -> WakandaBlocks.CLAY.defaultBlockState();
			case CLAY_DARK -> WakandaBlocks.DARK_CLAY.defaultBlockState();
			case CARVED -> WakandaBlocks.CARVING.defaultBlockState();
			case METAL -> WakandaBlocks.METAL.defaultBlockState();
			case METAL_LIT -> WakandaBlocks.VEIN.defaultBlockState();
			case PAVING -> WakandaBlocks.PAVING.defaultBlockState();
			case PAVING_LIT -> WakandaBlocks.LIT_PAVING.defaultBlockState();
			case THATCH -> WakandaBlocks.THATCH.defaultBlockState();
			case WINDOW -> WakandaBlocks.WINDOW.defaultBlockState();
			case GLASS -> Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE).defaultBlockState();
			case LAMP -> WakandaBlocks.LAMP.defaultBlockState();
			case WOOD -> Blocks.ACACIA_PLANKS.defaultBlockState();
			case STAIR_NORTH, THRONE -> stairs(Direction.NORTH);
			case STAIR_SOUTH -> stairs(Direction.SOUTH);
			case STAIR_EAST -> stairs(Direction.EAST);
			case STAIR_WEST -> stairs(Direction.WEST);
			case LADDER_NORTH -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
			case WATER -> Blocks.WATER.defaultBlockState();
			case FALLS -> Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);
			case REEDS -> Blocks.SUGAR_CANE.defaultBlockState();
			case TRUNK -> Blocks.ACACIA_LOG.defaultBlockState();
			case LEAVES -> Blocks.ACACIA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
			case HERB -> Phase3Blocks.HEART_SHAPED_HERB.defaultBlockState();
			case HERB_SOIL -> Blocks.MOSS_BLOCK.defaultBlockState();
			case FLOWER -> Blocks.ALLIUM.defaultBlockState();
			case FLOWER_RED -> Blocks.POPPY.defaultBlockState();
			case VIBRANIUM -> Phase1Blocks.VIBRANIUM_ORE.defaultBlockState();
			case CRYSTAL -> Blocks.AMETHYST_BLOCK.defaultBlockState();
			case CARPET -> Blocks.CARPET.pick(DyeColor.PURPLE).defaultBlockState();
			case BENCH -> WakandaBlocks.BENCH.defaultBlockState();
			case GENERATOR -> WakandaBlocks.GENERATOR.defaultBlockState();
			case STALL -> McuVillagers.WAKANDAN_TRADER.block().defaultBlockState();
			case AWNING -> Blocks.WOOL.pick(DyeColor.ORANGE).defaultBlockState();
			case AWNING_PALE -> Blocks.WOOL.pick(DyeColor.PURPLE).defaultBlockState();
			case CHEST_SOUTH -> Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH);
			case CHEST_EAST -> Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST);
			case POT -> Blocks.POTTED_ACACIA_SAPLING.defaultBlockState();
			case SCREEN -> WakandaBlocks.SCREEN.defaultBlockState();
		};
	}
}
