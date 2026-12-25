package com.mcumod.phases.phase2.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.chunk.ChunkGenerator;

/**
 * A HYDRA outpost: a concrete blockhouse in the woods, and under it the laboratory where they study Loki's scepter.
 * Its soldiers never leave it.
 */
public record HydraBaseFeature() implements LootRuin {

	public static final HydraBaseFeature INSTANCE = new HydraBaseFeature();
	public static final MapCodec<HydraBaseFeature> CODEC = MapCodec.unit(INSTANCE);

	/** Floor of the laboratory, its ceiling, and how far it goes on both sides and to the back. */
	private static final int FLOOR = -11, CEILING = -5, WIDE = 6, NORTH = -3, SOUTH = 9;
	/** The many heads, on the back wall. */
	private static final String[] EMBLEM = {
			".#####.",
			".#.#.#.",
			"..###..",
			"#.###.#",
			".#.#.#."};

	@Override
	public MapCodec<HydraBaseFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		Block wall = concrete(DyeColor.GRAY), dark = concrete(DyeColor.BLACK), red = concrete(DyeColor.RED);
		blockhouse(level, random, origin, wall, dark);
		for (int x = -WIDE - 1; x <= WIDE + 1; x++) for (int z = NORTH; z <= SOUTH; z++) for (int y = FLOOR; y <= CEILING; y++) {
			boolean side = Math.abs(x) == WIDE + 1 || z == NORTH || z == SOUTH;
			Block block = side ? y == FLOOR + 2 ? red : wall : y == FLOOR ? (x + z & 1) == 0 ? Blocks.POLISHED_DEEPSLATE : dark : y == CEILING ? wall : Blocks.AIR;
			LootRuin.put(level, origin.offset(x, y, z), block);
		}
		// The way down, one block wide.
		for (int y = CEILING; y < 0; y++) for (int x = -1; x <= 1; x++) for (int z = NORTH; z <= NORTH + 2; z++) {
			if (x != 0 || z != NORTH + 1) LootRuin.put(level, origin.offset(x, y, z), wall);
		}
		for (int y = FLOOR + 1; y <= 0; y++) {
			level.setBlock(origin.offset(0, y, NORTH + 1), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), 2);
		}
		laboratory(level, random, origin, dark, red);
		BlockPos floor = origin.offset(0, FLOOR + 1, 0);
		guard(level, EntityTypes.PILLAGER, origin.offset(1, 0, 1));
		guard(level, EntityTypes.PILLAGER, floor.offset(-4, 0, 3));
		guard(level, EntityTypes.PILLAGER, floor.offset(4, 0, 3));
		guard(level, EntityTypes.VINDICATOR, floor.offset(-1, 0, 4));
		guard(level, EntityTypes.VINDICATOR, floor.offset(2, 0, 4));
		return true;
	}

	private static void blockhouse(WorldGenLevel level, RandomSource random, BlockPos origin, Block wall, Block dark) {
		LootRuin.clear(level, origin, 3, 6, wall);
		for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
			boolean side = Math.abs(x) == 3 || Math.abs(z) == 3;
			boolean slit = Math.abs(x) == 3 && Math.abs(z) == 1;
			for (int y = 0; y < 3 && side; y++) LootRuin.put(level, origin.offset(x, y, z), slit && y == 1 ? Blocks.IRON_BARS : random.nextFloat() < 0.1f ? Blocks.CRACKED_STONE_BRICKS : wall);
			LootRuin.put(level, origin.offset(x, 3, z), dark);
		}
		for (int y = 0; y < 2; y++) {
			LootRuin.put(level, origin.offset(0, y, 3), Blocks.AIR);
			for (int out = 4; out <= 6; out++) for (int x = -1; x <= 1; x++) LootRuin.put(level, origin.offset(x, y, out), Blocks.AIR);
		}
		LootRuin.put(level, origin.offset(0, 3, 0), Blocks.SEA_LANTERN);
	}

	private static void laboratory(WorldGenLevel level, RandomSource random, BlockPos origin, Block dark, Block red) {
		for (int x = -4; x <= 4; x += 4) for (int z = 1; z <= 7; z += 3) LootRuin.put(level, origin.offset(x, CEILING, z), Blocks.SEA_LANTERN);
		for (int row = 0; row < EMBLEM.length; row++) for (int i = 0; i < 7; i++) {
			LootRuin.put(level, origin.offset(i - 3, CEILING - 1 - row, SOUTH), EMBLEM[row].charAt(i) == '#' ? red : dark);
		}
		int y = FLOOR + 1;
		// The scepter's stand, under the emblem; benches and cells along the walls.
		for (int x = -1; x <= 1; x++) LootRuin.put(level, origin.offset(x, y, SOUTH - 1), Blocks.IRON_BLOCK);
		LootRuin.chest(level, random, origin.offset(0, y + 1, SOUTH - 1), Direction.NORTH, "hydra_base");
		for (int side = -1; side <= 1; side += 2) {
			for (int z = 5; z <= 7; z++) LootRuin.put(level, origin.offset(side * WIDE, y, z), z == 6 ? Blocks.BREWING_STAND : Blocks.SMITHING_TABLE);
			for (int z = 0; z <= 2; z++) for (int up = 0; up < 5; up++) LootRuin.put(level, origin.offset(side * 4, y + up, z), Blocks.IRON_BARS);
			for (int up = 0; up < 5; up++) for (int x = 5; x <= WIDE; x++) if (x != WIDE || up > 1) LootRuin.put(level, origin.offset(side * x, y + up, 2), Blocks.IRON_BARS);
			LootRuin.put(level, origin.offset(side * WIDE, y, -1), Blocks.COBWEB);
		}
	}

	private static Block concrete(DyeColor color) {
		return Blocks.CONCRETE.pick(color);
	}

	private static void guard(WorldGenLevel level, EntityType<? extends Mob> type, BlockPos at) {
		Mob soldier = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (soldier == null) return;
		soldier.setPersistenceRequired();
		soldier.snapTo(at, level.getRandom().nextFloat() * 360, 0);
		soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.STRUCTURE, null);
		soldier.setCustomName(Component.translatable("entity.mcu.hydra_soldier"));
		level.addFreshEntityWithPassengers(soldier);
	}
}
