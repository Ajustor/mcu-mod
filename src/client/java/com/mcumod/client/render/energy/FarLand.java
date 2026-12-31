package com.mcumod.client.render.energy;

import com.mcumod.core.energy.DomeGround;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What one sees instead of a place a dome hides, for a mod that draws the far land in cubes: of one block, then of two, four, eight and
 * sixteen. A bigger cube is what the eight in it are, as such a mod reckons for the land around: the most opaque of them, the highest first.
 * Never changes once made: asked from other threads.
 */
final class FarLand {

	/** Sizes of cubes. */
	static final int LEVELS = 5;
	/** Nothing is seen instead: what is really there is. */
	static final char REAL = 0;
	/** In a bigger cube: ground that is as it is in the world, known only so that the cube is not taken for air. */
	private static final char KEPT = 1 << 15;
	private static final char OPEN_AIR = 1 << 4 | 15;

	/** Block by block. */
	private interface Place {

		char at(int x, int y, int z);

		/** The same, and what is known of the real ground beside. */
		default char known(int x, int y, int z) {
			return at(x, y, z);
		}

		/** Whether a real tree that is there stays. */
		default boolean isEdge(int x, int y, int z) {
			return false;
		}
	}

	private final Reference2IntOpenHashMap<BlockState> numbers = new Reference2IntOpenHashMap<>();
	private final List<BlockState> states = new ArrayList<>();
	/** In blocks, all multiples of the biggest cube. */
	private final int minX, minY, minZ, wide, high;
	/** Whether all that is above is open air. */
	private final boolean open;
	private final char[][] cubes = new char[LEVELS][];
	private Place place;

	private FarLand(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean open) {
		this.minX = minX & -16;
		this.minY = minY & -16;
		this.minZ = minZ & -16;
		wide = Math.max(maxX - this.minX, maxZ - this.minZ) + 16 & -16;
		high = maxY - this.minY + 16 & -16;
		this.open = open;
		numbers.defaultReturnValue(-1);
		number(Blocks.AIR.defaultBlockState());
	}

	/** The savanna over a city. */
	static FarLand of(Meadow meadow) {
		int reach = (int) Math.ceil(meadow.core()), x = (int) Math.floor(meadow.x()), z = (int) Math.floor(meadow.z());
		FarLand land = new FarLand(x - reach, DomeVeil.lowest(meadow.ground()) << 4, z - reach, x + reach, meadow.ground() + 4 + Meadow.HIGHEST, z + reach, true);
		land.make(land.new Savanna(meadow));
		return land;
	}

	/** The plain ground over any other place. */
	static FarLand of(DomeGround ground, boolean sky) {
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
		for (int i = 0; i < ground.size() * ground.size(); i++) if (ground.changes(i) && ground.lowest(i) <= ground.highest(i)) {
			low = Math.min(low, ground.lowest(i));
			high = Math.max(high, ground.highest(i));
		}
		if (low > high) low = high = (int) ground.centre().y;
		FarLand land = new FarLand(ground.minX(), low, ground.minZ(), ground.minX() + ground.size() - 1, high, ground.minZ() + ground.size() - 1, false);
		land.make(land.new Sheet(ground, sky));
		return land;
	}

	private int number(BlockState state) {
		int number = numbers.getInt(state);
		if (number >= 0) return number;
		numbers.put(state, states.size());
		states.add(state);
		return states.size() - 1;
	}

	/** With the light it has: none if it is full, for what shows is lit by what is beside. */
	private char cell(BlockState state, int light) {
		return (char) (number(state) + 1 << 4 | (state.isSolidRender() ? 0 : light));
	}

	// ------------------------------------------------------------------------------------------------ the two kinds

	private final class Savanna implements Place {
		private final Meadow meadow;
		private final Long2ObjectOpenHashMap<BlockState> trees = new Long2ObjectOpenHashMap<>();
		/** By column: the highest ground, what is on it; {@code Integer.MIN_VALUE} outside. */
		private final int[] top = new int[wide * wide];
		private final boolean[] grass = new boolean[wide * wide];
		private final char dirt = cell(Blocks.DIRT.defaultBlockState(), 0), ground = cell(Blocks.GRASS_BLOCK.defaultBlockState(), 0), blades = cell(Blocks.SHORT_GRASS.defaultBlockState(), 15);

		private Savanna(Meadow meadow) {
			this.meadow = meadow;
			meadow.plant(trees);
			for (int i = 0; i < top.length; i++) {
				int x = minX + i % wide, z = minZ + i / wide;
				top[i] = meadow.within(x, z) ? meadow.top(x, z) : Integer.MIN_VALUE;
				grass[i] = !meadow.at(x, top[i] + 1, z).isAir();
			}
		}

		@Override
		public char at(int x, int y, int z) {
			int dx = x - minX, dz = z - minZ;
			if (dx < 0 || dz < 0 || dx >= wide || dz >= wide || y < minY) return REAL;
			int i = dz * wide + dx, top = this.top[i];
			if (top == Integer.MIN_VALUE) return REAL;
			if (y <= top) return y == top ? ground : dirt;
			BlockState tree = y <= top + Meadow.HIGHEST ? trees.get(BlockPos.asLong(x, y, z)) : null;
			return tree != null ? cell(tree, 15) : y == top + 1 && grass[i] ? blades : OPEN_AIR;
		}

		@Override
		public boolean isEdge(int x, int y, int z) {
			return y > meadow.ground() && y < meadow.ground() + Meadow.HIGHEST && meadow.isEdge(x, z);
		}
	}

	private final class Sheet implements Place {
		private final DomeGround ground;
		private final int light;

		private Sheet(DomeGround ground, boolean sky) {
			this.ground = ground;
			light = sky ? 15 : 0;
		}

		private int light(int column, int y) {
			return ground.wet(column) ? Math.clamp(light - Math.max(0, ground.water(column) - y + 1), 0, 15) : light;
		}

		@Override
		public char at(int x, int y, int z) {
			int column = ground.at(x, z);
			BlockState seen = ground.seen(column, y, true);
			return seen == null ? REAL : cell(seen, light(column, y));
		}

		@Override
		public char known(int x, int y, int z) {
			char seen = at(x, y, z);
			if (seen != REAL) return seen;
			int column = ground.at(x, z);
			BlockState under = column < 0 ? null : ground.under(column, y);
			return under == null ? REAL : (char) (cell(under, light(column, y)) | KEPT);
		}
	}

	// ------------------------------------------------------------------------------------------------ the cubes

	private void make(Place place) {
		this.place = place;
		int[] opacity = new int[256];
		char[] eight = new char[8];
		for (int level = 1; level < LEVELS; level++) {
			int w = wide >> level, h = high >> level, size = 1 << level - 1, at = 0;
			char[] made = cubes[level] = new char[w * w * h];
			for (int y = 0; y < h; y++) for (int z = 0; z < w; z++) for (int x = 0; x < w; x++) {
				for (int i = 0; i < 8; i++) {
					int cx = x * 2 + (i >> 2), cy = y * 2 + (i >> 1 & 1), cz = z * 2 + (i & 1);
					eight[i] = level == 1 ? place.known(minX + cx, minY + cy, minZ + cz) : cubes[level - 1][(cy * (wide >> level - 1) + cz) * (wide >> level - 1) + cx];
				}
				if (opacity.length < states.size()) opacity = java.util.Arrays.copyOf(opacity, states.size() * 2);
				made[at++] = together(eight, opacity);
			}
		}
	}

	/** What Voxy makes of eight cubes (its Mipper), those of which nothing is known left out. @param opacity by number, 0 for one that was not asked yet, else one more than it is */
	private char together(char[] eight, int[] opacity) {
		int best = -1, light = 0, airs = 0, changed = 0;
		for (int i = 0; i < 8; i++) {
			char each = eight[i];
			if (each == REAL) continue;
			if ((each & KEPT) == 0) changed++;
			int number = ((each & ~KEPT) >> 4) - 1;
			if (number == 0) {
				light += each & 15;
				airs++;
				continue;
			}
			if (opacity[number] == 0) {
				BlockState state = states.get(number);
				opacity[number] = 1 + (state.getBlock() instanceof LeavesBlock ? 15 : state.getLightDampening());
			}
			best = Math.max(best, opacity[number] << 4 | i);
		}
		char kept = changed == 0 ? KEPT : 0;
		if (best >= 0) return (char) (eight[best & 7] & ~KEPT | kept);
		return airs == 0 ? REAL : (char) (1 << 4 | (light + airs - 1) / airs | kept);
	}

	// ------------------------------------------------------------------------------------------------ what is asked while drawing

	/** What is seen in that cube, places counted in cubes of that size: {@link #REAL}, or for {@link #state} and {@link #light}. */
	char at(int level, int x, int y, int z) {
		if (level == 0) return place.at(x, y, z);
		int w = wide >> level, dx = x - (minX >> level), dy = y - (minY >> level), dz = z - (minZ >> level);
		if (dx < 0 || dz < 0 || dy < 0 || dx >= w || dz >= w) return REAL;
		if (dy >= high >> level) return open && cubes[level][dz * w + dx] != REAL ? OPEN_AIR : REAL;
		char cube = cubes[level][(dy * w + dz) * w + dx];
		return (cube & KEPT) == 0 ? cube : REAL;
	}

	/** Number of a block in {@link #states}. */
	static int state(char cube) {
		return (cube >> 4) - 1;
	}

	/** Of the sky, 0 to 15. */
	static int light(char cube) {
		return cube & 15;
	}

	/** All that is seen in it; the first is air. */
	List<BlockState> states() {
		return states;
	}

	/** Whether a tree that really is there is still seen, for it stands on the edge. */
	boolean isEdge(int level, int x, int y, int z) {
		int half = (1 << level) / 2;
		return place.isEdge((x << level) + half, (y << level) + half, (z << level) + half);
	}

	/** Whether anything in that piece of {@code size} cubes a side may be seen otherwise. */
	boolean reaches(int level, int size, int x, int y, int z) {
		int side = size << level;
		return (x + 1) * side > minX && x * side < minX + wide && (z + 1) * side > minZ && z * side < minZ + wide && (y + 1) * side > minY && (open || y * side < minY + high);
	}

	int minX() {
		return minX;
	}

	int minY() {
		return minY;
	}

	int minZ() {
		return minZ;
	}

	/** In blocks, along both sides. */
	int wide() {
		return wide;
	}

	/** Highest block that may be seen otherwise. */
	int maxY(int world) {
		return open ? world : minY + high - 1;
	}
}
