package com.mcumod.client.render.energy;

import com.mcumod.core.energy.EnergyDome;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The savanna made up where a dome hides a place: from the position alone, so that it is the same from near ({@link DomeMirage}) and from far
 * ({@link FarLand}), for everyone and every day.
 */
record Meadow(double x, double z, float core, int ground) {

	/** A crown never hangs further from its trunk; the highest block of a tree above the ground it grows from. */
	static final int CROWN = 9, HIGHEST = CROWN + 5;

	static Meadow of(EnergyDome dome) {
		return new Meadow(dome.centre().x, dome.centre().z, dome.core(), dome.ground());
	}

	/** Whether the place itself stands there: then this is a mirage. */
	boolean within(int x, int z) {
		double dx = x + 0.5 - this.x, dz = z + 0.5 - this.z;
		return dx * dx + dz * dz < core * core;
	}

	/** Whether a tree there may have its crown on both sides of the edge: it is seen whole. */
	boolean isEdge(int x, int z) {
		return within(x, z) && Math.hypot(x + 0.5 - this.x, z + 0.5 - this.z) > core - CROWN;
	}

	/** Highest ground: level with the edge there, a low hill or two in the middle. */
	int top(int x, int z) {
		double dx = x + 0.5 - this.x, dz = z + 0.5 - this.z, in = Math.clamp((core - Math.sqrt(dx * dx + dz * dz)) / 24, 0, 1);
		double hills = 1.8 + 1.8 * Math.sin(x * 0.061 + 1.3) * Math.cos(z * 0.053 - 0.6) + 0.6 * Math.sin((x + z) * 0.11);
		return ground + (int) Math.round(in * in * (3 - 2 * in) * hills);
	}

	/** What is there but for the trees. */
	BlockState at(int x, int y, int z) {
		int top = top(x, z);
		if (y < top) return Blocks.DIRT.defaultBlockState();
		if (y == top) return Blocks.GRASS_BLOCK.defaultBlockState();
		// Grass comes in patches.
		if (y == top + 1 && (mixed(x, z) & 15) < 3 + (Math.sin(x * 0.21) * Math.cos(z * 0.17 + 0.8) + 0.4 * Math.sin((x - z) * 0.37)) * 5) return Blocks.SHORT_GRASS.defaultBlockState();
		return Blocks.AIR.defaultBlockState();
	}

	private static long mixed(int x, int z) {
		long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
		h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
		return h ^ h >>> 29;
	}

	/** Acacias of the usual shape: a leaning trunk, one or two flat crowns. */
	void plant(Long2ObjectOpenHashMap<BlockState> trees) {
		int cell = 17, cx = (int) Math.floor(x), cz = (int) Math.floor(z), reach = (int) core / cell + 1;
		for (int i = -reach; i <= reach; i++) for (int j = -reach; j <= reach; j++) {
			long h = mixed(cx + i * 7919, cz + j * 104729);
			if ((h & 7) > 4) continue;
			int x = cx + i * cell + (int) (h >>> 8 & 7) - 4, z = cz + j * cell + (int) (h >>> 12 & 7) - 4;
			if (Math.hypot(x - this.x, z - this.z) > core - 6) continue;
			Direction lean = Direction.from2DDataValue((int) (h >>> 16 & 3)), other = (h >>> 20 & 1) == 0 ? lean.getClockWise() : lean.getCounterClockWise();
			int height = 4 + (int) (h >>> 24 & 1), bent = 2 + (int) (h >>> 26 & 1), y = top(x, z);
			BlockPos at = new BlockPos(x, y, z);
			for (int k = 1; k <= height + 1; k++) {
				if (k > bent && k <= bent + 2) at = at.relative(lean);
				log(trees, at.atY(y + k));
			}
			crown(trees, at.atY(y + height + 1), 3);
			if ((h >>> 28 & 1) == 0) {
				BlockPos branch = new BlockPos(x, y + bent, z);
				for (int k = 1; k <= 2; k++) log(trees, branch = branch.relative(other).above());
				crown(trees, branch, 2);
			}
		}
	}

	private static void log(Long2ObjectOpenHashMap<BlockState> trees, BlockPos at) {
		trees.put(at.asLong(), Blocks.ACACIA_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
	}

	private static void crown(Long2ObjectOpenHashMap<BlockState> trees, BlockPos at, int wide) {
		for (int x = -wide; x <= wide; x++) for (int z = -wide; z <= wide; z++) {
			if (Math.abs(x) != wide || Math.abs(z) != wide) trees.putIfAbsent(at.offset(x, 0, z).asLong(), Blocks.ACACIA_LEAVES.defaultBlockState());
			if (Math.abs(x) < wide && Math.abs(z) < wide && Math.abs(x) + Math.abs(z) < 2 * wide - 2) trees.putIfAbsent(at.offset(x, 1, z).asLong(), Blocks.ACACIA_LEAVES.defaultBlockState());
		}
	}
}
