package com.mcumod.client.render.energy;

import com.mcumod.core.energy.DomeGround;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;

/**
 * The land without what a dome hides: the real blocks around it, the sheet of {@link DomeGround} where the place stands, nothing above. A tree
 * of the edge is not cut in two: it is there whole if a part of it is outside, or not at all if that cannot be. Copied beforehand, read from
 * other threads.
 */
final class ClearedLand implements BlockAndTintGetter {

	/** A tree has its crown that close to its trunk; where there is more trunk, or it is wider, somebody lives there, or trees have grown into one another. */
	private static final int CROWN = 7, WIDEST = 9, MOST = 260;
	/** How far inside the edge its trees are looked for. */
	private static final int BAND = 15;

	private final ClientLevel level;
	private final DomeGround ground;
	private final Long2ObjectMap<PalettedContainer<BlockState>> real;
	private final LevelLightEngine light;
	private final boolean sky;
	/** Of the trees of the edge, what is inside; and air instead of what is left outside of those that are not there. */
	private final Long2ObjectOpenHashMap<BlockState> trees = new Long2ObjectOpenHashMap<>();
	/** Light of lamps and lava on the sheet: what comes in from the edge. */
	private final byte[] glow;

	/** @param real the blocks, by piece of terrain; one that is not there is empty */
	ClearedLand(ClientLevel level, DomeGround ground, Long2ObjectMap<PalettedContainer<BlockState>> real) {
		this.level = level;
		this.ground = ground;
		this.real = real;
		light = level.getLightEngine();
		sky = level.dimensionType().hasSkyLight();
		plant();
		pour();
		glow = shine();
	}

	Long2ObjectOpenHashMap<BlockState> trees() {
		return trees;
	}

	byte[] glow() {
		return glow;
	}

	private BlockState real(int x, int y, int z) {
		PalettedContainer<BlockState> states = real.get(SectionPos.asLong(x >> 4, y >> 4, z >> 4));
		return states == null ? Blocks.AIR.defaultBlockState() : states.get(x & 15, y & 15, z & 15);
	}

	// ------------------------------------------------------------------------------------------------ the trees of the edge

	private static boolean trunk(BlockState state) {
		return state.is(BlockTags.LOGS) || state.is(Blocks.MUSHROOM_STEM) || state.is(Blocks.MANGROVE_ROOTS) || chorus(state);
	}

	/** It has no crown, and spreads. */
	private static boolean chorus(BlockState state) {
		return state.is(Blocks.CHORUS_PLANT) || state.is(Blocks.CHORUS_FLOWER);
	}

	/** Leaves somebody placed are a hedge, or a roof. */
	private static boolean crown(BlockState state) {
		if (state.is(BlockTags.LEAVES)) return !state.hasProperty(LeavesBlock.PERSISTENT) || !state.getValue(LeavesBlock.PERSISTENT);
		return state.is(BlockTags.WART_BLOCKS) || state.is(Blocks.SHROOMLIGHT) || state.is(Blocks.RED_MUSHROOM_BLOCK) || state.is(Blocks.BROWN_MUSHROOM_BLOCK);
	}

	/** Whether what stands there cannot be seen. */
	private boolean away(int x, int y, int z) {
		int column = ground.at(x, z);
		return ground.changes(column) && ground.covers(column, y) && y > ground.floor(column) && y <= ground.highest(column);
	}

	private static final class Tree {
		private int trunk, crown, minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
		/** Whether some of it is outside; whether it is a chorus. */
		private boolean outside, chorus;
		/** What is out of sight, and what is not. */
		private final List<BlockPos> inside = new ArrayList<>(), left = new ArrayList<>();

		private void add(int x, int z) {
			minX = Math.min(minX, x);
			maxX = Math.max(maxX, x);
			minZ = Math.min(minZ, z);
			maxZ = Math.max(maxZ, z);
		}

		private boolean stands() {
			int widest = chorus ? 2 * WIDEST : WIDEST;
			return outside && !inside.isEmpty() && grown() && trunk <= MOST && maxX - minX < widest && maxZ - minZ < widest;
		}

		/** Somebody's beams have no leaves. */
		private boolean grown() {
			return chorus || crown >= 4;
		}
	}

	private void plant() {
		Long2ByteOpenHashMap wood = new Long2ByteOpenHashMap();
		for (var piece : real.long2ObjectEntrySet()) {
			if (!piece.getValue().maybeHas(state -> trunk(state) || crown(state))) continue;
			int bx = SectionPos.sectionToBlockCoord(SectionPos.x(piece.getLongKey())), by = SectionPos.sectionToBlockCoord(SectionPos.y(piece.getLongKey())), bz = SectionPos.sectionToBlockCoord(SectionPos.z(piece.getLongKey()));
			double cx = Math.abs(bx + 8 - ground.centre().x) + 8, cy = Math.abs(by + 8 - ground.centre().y) + 8, cz = Math.abs(bz + 8 - ground.centre().z) + 8, in = ground.radius() - BAND;
			if (in > 0 && cx * cx + cy * cy + cz * cz < in * in) continue; // wholly in the middle
			BlockState last = null;
			byte kind = 0;
			for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
				BlockState state = piece.getValue().get(x, y, z);
				if (state != last) {
					last = state;
					kind = (byte) (state.isAir() ? 0 : trunk(state) ? 1 : crown(state) ? 2 : 0);
				}
				if (kind != 0) wood.put(BlockPos.asLong(bx + x, by + y, bz + z), kind);
			}
		}
		if (wood.isEmpty()) return;
		// Each trunk is a tree; then each leaf belongs to the nearest one.
		Long2IntOpenHashMap owner = new Long2IntOpenHashMap();
		owner.defaultReturnValue(-1);
		List<Tree> all = new ArrayList<>();
		LongArrayFIFOQueue crowns = new LongArrayFIFOQueue(), todo = new LongArrayFIFOQueue();
		long[] trunks = wood.long2ByteEntrySet().stream().filter(e -> e.getByteValue() == 1).mapToLong(Long2ByteOpenHashMap.Entry::getLongKey).sorted().toArray();
		for (long from : trunks) {
			if (owner.containsKey(from)) continue;
			int index = all.size();
			Tree tree = new Tree();
			all.add(tree);
			owner.put(from, index);
			todo.enqueue(from);
			while (!todo.isEmpty()) {
				long at = todo.dequeueLong();
				int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
				tree.trunk++;
				tree.add(x, z);
				tree.chorus |= chorus(real(x, y, z));
				count(tree, x, y, z);
				crowns.enqueue(at);
				for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
					long next = BlockPos.asLong(x + dx, y + dy, z + dz);
					if (wood.get(next) == 1 && !owner.containsKey(next)) {
						owner.put(next, index);
						todo.enqueue(next);
					}
				}
			}
		}
		Long2LongOpenHashMap stems = new Long2LongOpenHashMap();
		for (int far = 0; far < CROWN; far++) for (int left = crowns.size(); left > 0; left--) {
			long at = crowns.dequeueLong();
			int index = owner.get(at);
			long stem = stems.getOrDefault(at, at);
			for (Direction side : Direction.values()) {
				long next = BlockPos.offset(at, side);
				if (wood.get(next) != 2 || owner.containsKey(next)) continue;
				owner.put(next, index);
				Tree tree = all.get(index);
				tree.crown++;
				stems.put(next, stem);
				count(tree, BlockPos.getX(next), BlockPos.getY(next), BlockPos.getZ(next));
				crowns.enqueue(next);
			}
		}
		LongOpenHashSet held = held(wood, trunks);
		for (Tree tree : all) if (!tree.stands() && tree.grown()) {
			for (BlockPos at : tree.left) if (!held.contains(stems.getOrDefault(at.asLong(), at.asLong()))) drop(at);
			for (BlockPos at : tree.inside) bare(at);
		}
		for (Tree tree : all) if (tree.stands()) for (BlockPos at : tree.inside) keep(at);
	}

	/** The trunks that are seen down to their foot; that far from the dome they are not its business. */
	private LongOpenHashSet held(Long2ByteOpenHashMap wood, long[] trunks) {
		LongOpenHashSet held = new LongOpenHashSet();
		double far = ground.radius() + CROWN + 1;
		LongArrayFIFOQueue todo = new LongArrayFIFOQueue();
		for (long at : trunks) {
			int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
			if (away(x, y, z)) continue;
			boolean stands = !away(x, y - 1, z) && foot(real(x, y - 1, z)) || Math.hypot(x + 0.5 - ground.centre().x, z + 0.5 - ground.centre().z) > far;
			if (stands && held.add(at)) todo.enqueue(at);
		}
		while (!todo.isEmpty()) {
			long at = todo.dequeueLong();
			int x = BlockPos.getX(at), y = BlockPos.getY(at), z = BlockPos.getZ(at);
			for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
				long next = BlockPos.asLong(x + dx, y + dy, z + dz);
				if (wood.get(next) == 1 && !away(x + dx, y + dy, z + dz) && held.add(next)) todo.enqueue(next);
			}
		}
		return held;
	}

	private static boolean foot(BlockState under) {
		return !under.isAir() && !trunk(under) && !crown(under) && under.getFluidState().isEmpty();
	}

	private void count(Tree tree, int x, int y, int z) {
		if (away(x, y, z)) tree.inside.add(new BlockPos(x, y, z));
		else if (!ground.covers(ground.at(x, z), y)) {
			tree.outside = true;
			tree.left.add(new BlockPos(x, y, z));
		}
	}

	/** Leaves whose trunk is out of sight would hang in the air. */
	private void drop(BlockPos at) {
		trees.put(at.asLong(), Blocks.AIR.defaultBlockState());
		if (real(at.getX(), at.getY() + 1, at.getZ()).is(Blocks.SNOW)) trees.put(at.above().asLong(), Blocks.AIR.defaultBlockState());
		bare(at);
	}

	/** And so would the vines on them. */
	private void bare(BlockPos at) {
		for (Direction side : Direction.Plane.HORIZONTAL) for (BlockPos vine = at.relative(side); real(vine.getX(), vine.getY(), vine.getZ()).is(Blocks.VINE); vine = vine.below()) trees.put(vine.asLong(), Blocks.AIR.defaultBlockState());
	}

	private void keep(BlockPos at) {
		BlockState state = real(at.getX(), at.getY(), at.getZ());
		trees.put(at.asLong(), state);
		if (away(at.getX(), at.getY() + 1, at.getZ()) && real(at.getX(), at.getY() + 1, at.getZ()).is(Blocks.SNOW)) trees.put(at.above().asLong(), real(at.getX(), at.getY() + 1, at.getZ()));
		// The sheet may be lower than where it grew.
		if (trunk(state) && foot(real(at.getX(), at.getY() - 1, at.getZ()))) for (int down = 1; away(at.getX(), at.getY() - down, at.getZ()); down++) {
			if (!crown(real(at.getX(), at.getY() - down, at.getZ()))) trees.putIfAbsent(at.below(down).asLong(), state);
		}
	}

	/** Lava or water that falls onto the dome from above falls on down to the sheet: it would stop in the air. The top of a cane whose foot is hidden would hang there. */
	private void pour() {
		int size = ground.size();
		for (int i = 0; i < size * size; i++) if (ground.changes(i) && ground.floor(i) != DomeGround.NONE) {
			int x = ground.minX() + i % size, z = ground.minZ() + i / size, high = ground.highest(i), low = ground.wet(i) ? ground.water(i) : ground.floor(i);
			if (high <= low || high - low > level.getHeight()) continue;
			BlockState above = real(x, high + 1, z);
			for (int y = high + 1; cane(real(x, y, z)) && cane(real(x, high, z)); y++) trees.put(BlockPos.asLong(x, y, z), Blocks.AIR.defaultBlockState());
			if (!(above.getBlock() instanceof LiquidBlock) || above.getFluidState().isSource()) continue;
			for (int y = high; y > low; y--) trees.putIfAbsent(BlockPos.asLong(x, y, z), above);
		}
	}

	private static boolean cane(BlockState state) {
		return state.is(Blocks.BAMBOO) || state.is(Blocks.SUGAR_CANE) || state.is(Blocks.CACTUS);
	}

	// ------------------------------------------------------------------------------------------------ light

	/** Goes down by one for each step away from the edge, as light does. */
	private byte[] shine() {
		int size = ground.size();
		byte[] glow = new byte[size * size];
		boolean[] sheet = new boolean[size * size];
		for (int i = 0; i < sheet.length; i++) sheet[i] = ground.changes(i) && ground.floor(i) != DomeGround.NONE;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		var lamps = light.getLayerListener(LightLayer.BLOCK);
		int most = 0;
		for (int i = 0; i < sheet.length; i++) if (sheet[i]) for (int side = 0; side < 4; side++) {
			int next = i + (side == 0 ? 1 : side == 1 ? -1 : side == 2 ? size : -size);
			if (next < 0 || next >= sheet.length || sheet[next] || ground.changes(next)) continue;
			int y = ground.wet(i) ? ground.water(i) : ground.floor(i);
			for (int up = 1; up <= 2; up++) glow[i] = (byte) Math.max(glow[i], lamps.getLightValue(pos.set(ground.minX() + next % size, y + up, ground.minZ() + next / size)) - 1);
			most = Math.max(most, glow[i]);
		}
		for (int turn = 1; turn < most; turn++) {
			boolean more = false;
			for (int i = size; i < sheet.length - size; i++) if (sheet[i]) {
				int best = Math.max(Math.max(glow[i - 1], glow[i + 1]), Math.max(glow[i - size], glow[i + size])) - 1;
				if (best > glow[i]) {
					glow[i] = (byte) best;
					more = true;
				}
			}
			if (!more) break;
		}
		return glow;
	}

	// ------------------------------------------------------------------------------------------------ what is asked while drawing

	BlockState at(int x, int y, int z) {
		int column = ground.at(x, z);
		if (!ground.covers(column, y) || !ground.changes(column)) {
			BlockState left = trees.isEmpty() ? null : trees.get(BlockPos.asLong(x, y, z));
			if (left != null) return left;
			BlockState state = real(x, y, z);
			// The upper half of a flower that is not there.
			return state.getBlock() instanceof DoublePlantBlock && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER && away(x, y - 1, z) ? Blocks.AIR.defaultBlockState() : state;
		}
		if (y > ground.floor(column) && !trees.isEmpty()) {
			BlockState tree = trees.get(BlockPos.asLong(x, y, z));
			if (tree != null) return tree;
		}
		BlockState there = real(x, y, z), seen = ground.seen(column, y, there.isSolidRender());
		return seen == null ? there : seen;
	}

	@Override
	public BlockState getBlockState(BlockPos pos) {
		return at(pos.getX(), pos.getY(), pos.getZ());
	}

	@Override
	public FluidState getFluidState(BlockPos pos) {
		return getBlockState(pos).getFluidState();
	}

	@Override
	public BlockEntity getBlockEntity(BlockPos pos) {
		return null;
	}

	@Override
	public int getHeight() {
		return level.getHeight();
	}

	@Override
	public int getMinY() {
		return level.getMinY();
	}

	@Override
	public CardinalLighting cardinalLighting() {
		return level.cardinalLighting();
	}

	@Override
	public int getBlockTint(BlockPos pos, ColorResolver resolver) {
		return level.getBlockTint(pos, resolver);
	}

	@Override
	public LevelLightEngine getLightEngine() {
		return light;
	}

	@Override
	public int getBrightness(LightLayer layer, BlockPos pos) {
		int column = ground.at(pos.getX(), pos.getZ()), y = pos.getY();
		if (!away(pos.getX(), y, pos.getZ()) || ground.floor(column) == DomeGround.NONE) {
			if (column >= 0 && ground.changes(column) && ground.covers(column, y) && y <= ground.floor(column)) return 0;
			if (column < 0 || !ground.changes(column) || !ground.covers(column, y)) return light.getLayerListener(layer).getLightValue(pos);
			return layer == LightLayer.SKY && sky ? 15 : 0;
		}
		BlockState tree = trees.get(pos.asLong());
		if (tree != null && tree.isSolidRender()) return 0;
		int under = ground.wet(column) ? Math.max(0, ground.water(column) - y + 1) : 0;
		if (layer == LightLayer.SKY) return sky ? Math.max(0, 15 - under) : 0;
		return Math.max(0, glow[column] - under - Math.max(0, y - 1 - (ground.wet(column) ? ground.water(column) : ground.floor(column))));
	}

	@Override
	public int getRawBrightness(BlockPos pos, int darkening) {
		return Math.max(getBrightness(LightLayer.SKY, pos) - darkening, getBrightness(LightLayer.BLOCK, pos));
	}
}
