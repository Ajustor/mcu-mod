package com.mcumod.core.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Puts a {@link Sketch} in a world, column by column, within the blocks it is given: a chunk only draws what is its own. */
public final class Stamp {

	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	/** How tall what grows may be, how far a crown goes from its trunk, and how deep caves are filled in under what is built. */
	private static final int PLANTS = 34, CROWN = 6, FILL = 10;

	private final WorldGenLevel level;
	private final Sketch sketch;
	private final BlockPos middle;
	private final BoundingBox within;
	private final List<BlockPos> joined = new ArrayList<>();

	private Stamp(Sketch sketch, WorldGenLevel level, BlockPos middle, BoundingBox within) {
		this.sketch = sketch;
		this.level = level;
		this.middle = middle;
		this.within = within;
	}

	/** @param middle where feet are in the middle of the place */
	public static void put(Sketch sketch, WorldGenLevel level, BlockPos middle, BoundingBox within) {
		new Stamp(sketch, level, middle, within).all();
	}

	/** The highest block of the land there, under whatever grows or was left on it. */
	public static int natural(WorldGenLevel level, int x, int z) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1, z);
		for (; pos.getY() > level.getMinY(); pos.move(Direction.DOWN)) {
			BlockState state = level.getBlockState(pos);
			if (state.isSolidRender() && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES)) break;
		}
		return pos.getY();
	}

	private void all() {
		Map<Long, List<Map.Entry<Integer, BlockState>>> fixed = byColumn(sketch.fixed), resting = byColumn(sketch.resting);
		Map<Long, Integer> feet = new HashMap<>();
		for (int x = Math.max(within.minX(), middle.getX() - Sketch.REACH); x <= Math.min(within.maxX(), middle.getX() + Sketch.REACH); x++) {
			for (int z = Math.max(within.minZ(), middle.getZ() - Sketch.REACH); z <= Math.min(within.maxZ(), middle.getZ() + Sketch.REACH); z++) {
				int dx = x - middle.getX(), dz = z - middle.getZ();
				Sketch.Column column = sketch.columnAt(dx, dz);
				if (column == null) continue;
				long key = key(dx, dz);
				feet.put(key, column(column, x, z, fixed.getOrDefault(key, List.of()), resting.getOrDefault(key, List.of())));
			}
		}
		Rotation turn = sketch.turn();
		for (Sketch.Late late : sketch.late) {
			BlockPos at = middle.offset(late.at());
			if (late.onGround()) at = new BlockPos(at.getX(), feet.getOrDefault(key(late.at().getX(), late.at().getZ()), middle.getY()) + late.at().getY(), at.getZ());
			if (at.getX() >= within.minX() && at.getX() <= within.maxX() && at.getZ() >= within.minZ() && at.getZ() <= within.maxZ()) late.touch().apply(level, at, turn);
		}
		// Fences and walls hold hands once those of the next chunk are there as well.
		for (BlockPos pos : joined) {
			if (level.getLevel() != level) level.getChunk(pos).markPosForPostProcessing(pos);
			else level.setBlock(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos), QUIET);
		}
	}

	private static long key(int x, int z) {
		return (long) x << 32 | z & 0xFFFFFFFFL;
	}

	private static Map<Long, List<Map.Entry<Integer, BlockState>>> byColumn(Map<Long, BlockState> blocks) {
		Map<Long, List<Map.Entry<Integer, BlockState>>> columns = new HashMap<>();
		blocks.forEach((at, state) -> columns.computeIfAbsent(key(BlockPos.getX(at), BlockPos.getZ(at)), k -> new ArrayList<>()).add(Map.entry(BlockPos.getY(at), state)));
		return columns;
	}

	/** @return where feet are there now */
	private int column(Sketch.Column c, int x, int z, List<Map.Entry<Integer, BlockState>> fixed, List<Map.Entry<Integer, BlockState>> resting) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int base = middle.getY(), surface = natural(level, x, z), land = c.weight > 0 ? base + Sketch.land(c, surface + 1 - base) - 1 : surface;
		BlockState skin = level.getBlockState(pos.set(x, surface, z));
		if (c.cleared) for (int y = surface + 1; y <= surface + PLANTS; y++) if (level.getBlockState(pos.set(x, y, z)).is(BlockTags.LOGS) && !drawn(pos)) fell(pos.immutable());
		if (c.cleared) for (int y = surface + 1; y <= surface + PLANTS; y++) if (level.getBlockState(pos.set(x, y, z)).is(Blocks.MUSHROOM_STEM) && !drawn(pos)) pick(pos.immutable());
		// Bamboo is no tree, and nothing holds the top of it once its foot is gone.
		if (c.cleared) for (int y = surface + 1; y <= surface + PLANTS; y++) if (level.getBlockState(pos.set(x, y, z)).is(Blocks.BAMBOO)) clear(pos);
		// Built below the ground, or the ground itself moved: what grew there goes with it.
		boolean moved = land != surface || c.top != null;
		int lowest = fixed.stream().mapToInt(e -> e.getKey() + base).min().orElse(Integer.MAX_VALUE);
		if (moved || !resting.isEmpty() || !fixed.isEmpty()) for (int y = land + 1; y <= Math.max(surface, land) + 2; y++) clear(pos.set(x, y, z));
		if (land < surface) for (int y = surface + 3; !level.getBlockState(pos.set(x, y, z)).isAir() && !level.getBlockState(pos).is(BlockTags.LEAVES) && y < surface + PLANTS; y++) clear(pos);
		if (c.weight > 0 || !fixed.isEmpty()) {
			// Down to what was there, and through what caves or a pond left just under it.
			BlockState top = c.top != null ? c.top : skin, under = c.under != null ? c.under : under(skin);
			for (int y = land, depth = 0; y > level.getMinY() && (y >= surface - 3 || depth < FILL); y--, depth++) {
				BlockState here = level.getBlockState(pos.set(x, y, z));
				if (depth == 0 ? moved : depth < 4 && c.under != null) level.setBlock(pos, depth == 0 ? top : under, QUIET);
				else if (y > surface || !here.isSolidRender()) level.setBlock(pos, depth < 4 ? under : Blocks.STONE.defaultBlockState(), QUIET);
			}
			// What a room under the ground goes through: no water behind its walls, nothing that would fall in.
			if (lowest < land) for (int y = land - FILL; y >= lowest - 2 && y > level.getMinY(); y--) if (!level.getBlockState(pos.set(x, y, z)).isSolidRender()) level.setBlock(pos, Blocks.STONE.defaultBlockState(), QUIET);
		}
		for (Map.Entry<Integer, BlockState> one : fixed) set(pos.set(x, base + one.getKey(), z), one.getValue());
		for (Map.Entry<Integer, BlockState> one : resting) set(pos.set(x, land + 1 + one.getKey(), z), one.getValue());
		return land + 1;
	}

	private static BlockState under(BlockState skin) {
		if (skin.is(Blocks.SAND)) return Blocks.SANDSTONE.defaultBlockState();
		if (skin.is(Blocks.RED_SAND)) return Blocks.RED_SANDSTONE.defaultBlockState();
		return skin.is(BlockTags.DIRT) || skin.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState() : skin;
	}

	private void clear(BlockPos pos) {
		if (!level.getBlockState(pos).isAir()) level.setBlock(pos, AIR, QUIET);
	}

	private void set(BlockPos pos, BlockState state) {
		if (state.isAir() && level.isEmptyBlock(pos)) return;
		level.setBlock(pos, state, QUIET);
		if (state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof WallBlock || state.getBlock() instanceof StairBlock) joined.add(pos.immutable());
	}

	/** A block of the drawing, that another chunk may already have put there: a tree of the place is no tree to fell. */
	private boolean drawn(BlockPos pos) {
		BlockState there = level.getBlockState(pos);
		int x = pos.getX() - middle.getX(), z = pos.getZ() - middle.getZ();
		BlockState here = sketch.fixed.get(BlockPos.asLong(x, pos.getY() - middle.getY(), z));
		if (here == null) here = sketch.resting.get(BlockPos.asLong(x, pos.getY() - natural(level, pos.getX(), pos.getZ()) - 1, z));
		return here != null && there.is(here.getBlock());
	}

	/** The whole tree with its crown, but not that of the one next to it. */
	private void fell(BlockPos trunk) {
		List<BlockPos> wood = connected(trunk);
		Map<BlockPos, Integer> crown = new HashMap<>();
		List<BlockPos> others = new ArrayList<>();
		ArrayDeque<BlockPos> next = new ArrayDeque<>(wood);
		wood.forEach(pos -> crown.put(pos, 0));
		while (!next.isEmpty()) {
			BlockPos at = next.poll();
			int far = crown.get(at) + 1;
			if (far > CROWN + 1) continue;
			for (Direction way : Direction.values()) {
				BlockPos near = at.relative(way);
				if (crown.containsKey(near) || outside(near, trunk)) continue;
				BlockState state = level.getBlockState(near);
				if (state.is(BlockTags.LOGS)) others.add(near);
				if (!state.is(BlockTags.LEAVES) || drawn(near)) continue;
				crown.put(near, far);
				next.add(near);
			}
		}
		crown.forEach((pos, far) -> {
			if (far > 0 && nearest(others, pos) < nearest(wood, pos)) return;
			level.setBlock(pos, AIR, QUIET);
			// Snow lying on it, vines hanging from it.
			for (Direction way : Direction.values()) {
				BlockState state = level.getBlockState(pos.relative(way));
				if (state.is(Blocks.SNOW) || state.is(Blocks.VINE) || state.is(Blocks.COCOA) || state.is(Blocks.PALE_HANGING_MOSS)) level.setBlock(pos.relative(way), AIR, QUIET);
				// All that hung from it, down to the last bit.
				if (state.is(Blocks.VINE) || state.is(Blocks.PALE_HANGING_MOSS)) for (BlockPos low = pos.relative(way).below(); level.getBlockState(low).is(state.getBlock()) && !level.getBlockState(low).canSurvive(level, low); low = low.below()) level.setBlock(low, AIR, QUIET);
			}
		});
	}

	/** A giant mushroom, foot and cap. */
	private void pick(BlockPos stem) {
		ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(stem));
		level.setBlock(stem, AIR, QUIET);
		while (!next.isEmpty()) {
			BlockPos at = next.poll();
			for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
				BlockState state = level.getBlockState(near);
				if (!state.is(Blocks.MUSHROOM_STEM) && !state.is(Blocks.RED_MUSHROOM_BLOCK) && !state.is(Blocks.BROWN_MUSHROOM_BLOCK) || outside(near, stem) || drawn(near)) continue;
				level.setBlock(near, AIR, QUIET);
				next.add(near.immutable());
			}
		}
	}

	private boolean outside(BlockPos pos, BlockPos trunk) {
		return Math.max(Math.abs(pos.getX() - trunk.getX()), Math.abs(pos.getZ() - trunk.getZ())) > CROWN + 2;
	}

	private List<BlockPos> connected(BlockPos trunk) {
		List<BlockPos> wood = new ArrayList<>(List.of(trunk));
		for (int i = 0; i < wood.size(); i++) for (BlockPos near : BlockPos.betweenClosed(wood.get(i).offset(-1, -1, -1), wood.get(i).offset(1, 1, 1))) {
			if (level.getBlockState(near).is(BlockTags.LOGS) && !outside(near, trunk) && !wood.contains(near) && !drawn(near)) wood.add(near.immutable());
		}
		return wood;
	}

	private static double nearest(List<BlockPos> wood, BlockPos pos) {
		double best = Double.MAX_VALUE;
		for (BlockPos one : wood) best = Math.min(best, one.distSqr(pos));
		return best;
	}
}
