package com.mcumod.phases.phase2.world;

import com.mcumod.core.world.Grain;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Scenery;
import com.mcumod.core.world.Sketch;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Where Bor hid the Aether: one black spire, split from its point to its foot, and what it holds pouring out in between. The ground died
 * around it, and the stones it threw off never came down.
 *
 * <p>One stair goes under it, behind a slab that leans on the western half; veins of red lead there. Below, a hall of the Dark Elves, tall
 * and narrow, with the Aether at the very place where the spire is split.
 */
final class MonolithPlan {

	enum Kind {
		/** Two halves that lean apart, the tallest. */
		SPLIT(20, 17, 1.3, 1.5, 5),
		/** One half was snapped: its upper part still hangs there. */
		BROKEN(18, 17, 1.4, 1.5, 3),
		/** They fell on each other, and hold. */
		CROSSED(17, 15, 3.4, 3.4, -11);

		/** How tall each half is, how far its broken face is from the middle at its foot, how it leans outwards. */
		final double west, east, gapWest, gapEast, lean;

		Kind(double west, double east, double gapWest, double gapEast, double lean) {
			this.west = west;
			this.east = east;
			this.gapWest = gapWest;
			this.gapEast = gapEast;
			this.lean = Math.toRadians(lean);
		}
	}

	/** Where the spire was split, on both sides of which all of it is: the Aether is right under it. */
	static final int MIDDLE = 2;
	/** Where feet are in the hall. */
	static final int FLOOR = -13;
	/** What holds the stones that move. */
	private static final int HEART = 8;
	/** The first of the two blocks of the stair, and where it starts; the end of the hall one comes in by. */
	private static final int STAIR = -7, TOP = -4, SOUTH = 8, NORTH = -5;
	private static final int BLACK = 41, WEEPING = 9, RED = 8;

	private final Sketch s;
	private final Kind kind;
	/** The red that beats in the stone, and the Aether in the open air. */
	private final Block vein;
	private final BlockState light, heart;
	private final Grain grain;
	private final boolean bare;
	private final Set<BlockPos> dug = new HashSet<>();
	private final Set<BlockPos> floating = new HashSet<>();
	/** Where the ground burns, and where it could: in the order it was drawn, the same each time. */
	private final Set<BlockPos> burning = new HashSet<>(), warm = new LinkedHashSet<>();
	/** Broken faces that one sees: what is worth taking is there, as much as there ever was. */
	private final List<BlockPos> inner = new ArrayList<>();
	private final List<AetherLightBlockEntity.Stone> adrift = new ArrayList<>();

	private MonolithPlan(Sketch s, Kind kind, Block vein, BlockState light, BlockState heart) {
		this.s = s;
		this.kind = kind;
		this.vein = vein;
		this.light = light;
		this.heart = heart;
		this.grain = s.grain.of(9);
		this.bare = s.ground.cover() == Ground.Cover.SAND || s.ground.cover() == Ground.Cover.RED_SAND;
	}

	static Kind kind(Sketch s) {
		return Kind.values()[(int) (s.grain.at(5, 5, 5) * Kind.values().length)];
	}

	/** What a drawing leaves besides its blocks: stones held up by the Aether, those that move and those that do not (as drawn). */
	record Held(BlockPos heart, List<AetherLightBlockEntity.Stone> adrift, Set<BlockPos> floating) {
	}

	static Held draw(Sketch s, Kind kind, Block vein, BlockState light, BlockState heart) {
		MonolithPlan plan = new MonolithPlan(s, kind, vein, light, heart);
		plan.land();
		plan.veins();
		plan.spire();
		plan.shards();
		plan.dead();
		plan.hall();
		plan.stair();
		plan.walls();
		plan.aether();
		plan.stones();
		return new Held(new BlockPos(MIDDLE, HEART, 0), plan.adrift, plan.floating);
	}

	// ------------------------------------------------------------------------------------------------ the land

	/** From where it stands, or from the way down. */
	private static double away(double x, double z) {
		return Math.min(Math.hypot(x - MIDDLE, z), Math.hypot(x - STAIR - 0.5, z - Mth.clamp(z, TOP - 5, TOP + 2)) + 2.5);
	}

	/** The dead ground has points, like a star: that far that way. */
	private double reach(double x, double z) {
		double way = Math.atan2(z, x - MIDDLE), turn = grain.at(1, 1) * 6.3;
		return 10.5 + 2.4 * Math.sin(way * 5 + turn) + 1.6 * Math.sin(way * 9 + turn * 2) + (grain.patch(x, z, 3) - 0.5) * 3;
	}

	private void land() {
		List<Block> black = List.of(Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.BASALT, bare ? Blocks.SMOOTH_BASALT : Blocks.COARSE_DIRT, bare ? Blocks.TUFF : Blocks.COARSE_DIRT);
		for (int x = -20; x <= 24; x++) for (int z = -22; z <= 22; z++) {
			double away = away(x, z), before = s.before(x, z), reach = reach(x, z);
			double rough = (grain.patch(x, z, 2.5) - 0.5) * 1.3 * Mth.clamp((away - 4) / 4, 0, 1);
			s.land(x, z, rough, Mth.clamp((14.5 - away) / 8, 0, 1));
			if (away < reach + 3) s.clear(x, z);
			double where = away / reach;
			if (where + (grain.at(x, 2, z) - 0.5) * 0.2 > 1) continue;
			// Plates of it, and what runs between them.
			boolean crack = Math.abs(grain.patch(x + 40, z - 20, 3.2) - 0.5) < 0.035;
			s.soil(x, z, crack ? Blocks.TUFF : Scenery.blend(grain, x, z, where * 0.95, black), Blocks.BLACKSTONE);
		}
	}

	private void veins() {
		// Towards the way down first, for whoever looks at the ground.
		vein(MIDDLE - 1, -1, STAIR + 1, TOP - 4, 1);
		int arms = 6;
		for (int i = 0; i < arms; i++) {
			double way = (i + 0.2 + grain.at(i, 11) * 0.6) * Math.PI * 2 / arms, far = 9 + grain.at(i, 12) * 5;
			vein(MIDDLE, 0, MIDDLE + Math.cos(way) * far, Math.sin(way) * far, 100 + i * 50);
			double off = way + (grain.at(i, 13) < 0.5 ? 0.6 : -0.6);
			vein(MIDDLE + Math.cos(way) * far * 0.5, Math.sin(way) * far * 0.5, MIDDLE + Math.cos(off) * far * 0.95, Math.sin(off) * far * 0.95, 120 + i * 50);
		}
		// A little of it burns everywhere: that is what one knows the place by.
		for (BlockPos pos : warm) if (burning.size() < 6 && burning.add(pos)) s.soil(pos.getX(), pos.getZ(), Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE);
	}

	/** It breaks the ground in straight lines, never the shortest way. */
	private void vein(double x0, double z0, double x1, double z1, int which) {
		double length = Math.hypot(x1 - x0, z1 - z0), ax = (z0 - z1) / length, az = (x1 - x0) / length, off = 0;
		int knots = Math.max(2, (int) (length / 2.6));
		for (int k = 0; k < knots; k++) {
			double to = k == knots - 1 ? 0 : (grain.at(which + k, 21) - 0.5) * 2.6;
			for (double t = 0; t < 1; t += 0.12) {
				double u = (k + t) / knots, side = Mth.lerp(t, off, to);
				int x = (int) Math.round(Mth.lerp(u, x0, x1) + ax * side), z = (int) Math.round(Mth.lerp(u, z0, z1) + az * side);
				double roll = grain.at(x, 22, z), far = Math.hypot(x - MIDDLE, z);
				if (roll < u * 0.35) continue;
				// Hot where nobody has to walk.
				boolean apart = far > 3.5 && far < 7.5 && x > STAIR + 4 && Math.abs(x - MIDDLE) > 1, hot = roll > 0.72 && apart;
				if (apart) (hot ? burning : warm).add(new BlockPos(x, 0, z));
				s.soil(x, z, hot ? Blocks.MAGMA_BLOCK : roll > 0.66 ? Blocks.CRIMSON_NYLIUM : vein, Blocks.BLACKSTONE);
			}
			off = to;
		}
	}

	// ------------------------------------------------------------------------------------------------ the spire

	/** Of one half: how far behind its broken face, how high along it, how far to the north or south of its middle. Null outside. */
	private double[] half(double x, double y, double z, int side, double gap, double lean, double tall, boolean snapped) {
		double dx = side * (x - MIDDLE) - gap, u = dx * Math.cos(lean) - y * Math.sin(lean), v = dx * Math.sin(lean) + y * Math.cos(lean);
		double tapered = 1 - Math.max(0, v) / tall * 0.34, thick = 4.9 * tapered, wide = 3.5 * tapered;
		double behind = u - (grain.patch(z * 1.1 + side * 20, v + 30, 3) - 0.5) * 1.5 - (grain.at((int) Math.floor(v / 2) * side, 25, (int) Math.floor(z / 2)) - 0.5) * 0.7;
		if (behind < 0 || u > thick || Math.abs(z) > wide || u / thick + Math.abs(z) / wide > 1.5) return null;
		// Whole, it had one point, right where it is split.
		double cut = snapped ? tall - u * 0.5 + (grain.patch(u + 9, z * 1.4, 2) - 0.5) * 3.5 : tall - u * 1.15 - Math.abs(z) * 0.95;
		return v > cut ? null : new double[] {behind, v, u / thick, z / wide};
	}

	private void spire() {
		half(-1, kind.gapWest, kind.lean, kind.west, 0, 40, 0, 0, 0);
		if (kind == Kind.BROKEN) {
			half(1, kind.gapEast, kind.lean, kind.east, 0, 8.5, 0, 0, 0);
			// The rest of it, higher and further than it was, and no longer straight.
			half(1, kind.gapEast, kind.lean + Math.toRadians(13), kind.east, 8.5, 40, -0.6, 3.2, 0);
		} else half(1, kind.gapEast, kind.lean, kind.east, 0, 40, 0, 0, 0);
		inner.sort(Comparator.comparingDouble(pos -> grain.patch(pos.getZ() + pos.getX() * 3, pos.getY(), 2.2) + grain.at(pos.getX(), pos.getY(), pos.getZ()) * 0.4));
		for (int i = 0; i < Math.min(inner.size(), BLACK + WEEPING + RED); i++) {
			BlockPos pos = inner.get(i);
			s.put(pos.getX(), pos.getY(), pos.getZ(), i % 7 == 3 && i / 7 < RED ? Blocks.REDSTONE_BLOCK : i % 6 == 1 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN);
		}
	}

	private void half(int side, double gap, double lean, double tall, double from, double to, double out, double up, double south) {
		for (int x = MIDDLE - 15; x <= MIDDLE + 15; x++) for (int z = -5; z <= 5; z++) for (int y = -3; y <= 25; y++) {
			double px = x - side * out, py = y - up, pz = z - south;
			// What broke did it along a slant.
			double at = py + (side * (px - MIDDLE) - 3) * 0.45 + (grain.patch(px + 60, pz * 1.3, 2) - 0.5) * 1.6;
			if (at < from && from > 0 || at > to) continue;
			double[] in = half(px, py, pz, side, gap, lean, tall, side > 0 && kind == Kind.SPLIT);
			if (in == null) continue;
			boolean face = in[0] < 1.05;
			s.put(x, y, z, matter(side, in, x, y, z));
			if (face && y > 0) inner.add(new BlockPos(x, y, z));
			if (from > 0) floating.add(new BlockPos(x, y, z));
		}
	}

	private Block matter(int side, double[] in, int x, int y, int z) {
		double behind = in[0], v = in[1], out = in[2], across = in[3], roll = grain.at(x, y, z);
		if (behind < 1.05) return Math.abs(grain.patch(z * 1.2 + side * 40, v + 12, 2.8) - 0.5) < 0.13 ? vein : roll < 0.5 ? Blocks.BLACKSTONE : Blocks.SMOOTH_BASALT;
		int band = (int) Math.floor(v);
		// Two rows of signs around it, and one long groove on the side that nobody broke.
		if (band == 4 || band == 11) return roll < 0.1 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.CHISELED_POLISHED_BLACKSTONE;
		if (out > 0.72 && Math.abs(across) < 0.14 && band > 5 && band < 14) return vein;
		if (band == 3 || band == 5 || band == 10 || band == 12) return Blocks.POLISHED_BLACKSTONE_BRICKS;
		if (grain.patch(x + z, y * 0.8 + 70, 3) > 0.74) return Blocks.BLACKSTONE;
		return roll < 0.06 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE;
	}

	/** Pieces of the spire that did come down, driven into the ground all around, and pointing away from it. */
	private void shards() {
		for (int i = 0; i < 7; i++) {
			double way = (i + 0.25 + grain.at(i, 31) * 0.5) * Math.PI * 2 / 7, far = 7.5 + grain.at(i, 32) * 4.5;
			double x0 = MIDDLE + Math.cos(way) * far, z0 = Math.sin(way) * far;
			// Not on the way down, nor on the way to it.
			if (x0 < STAIR + 5 && z0 < TOP + 4) continue;
			double tall = 2.4 + grain.at(i, 33) * 3.4, wide = 0.75 + tall * 0.13;
			int base = s.feet((int) Math.round(x0), (int) Math.round(z0));
			for (int y = -2; y <= tall; y++) for (int x = (int) x0 - 6; x <= x0 + 6; x++) for (int z = (int) z0 - 6; z <= z0 + 6; z++) {
				double lean = Math.max(0, y) * 0.42, away = Math.max(Math.abs(x - x0 - Math.cos(way) * lean), Math.abs(z - z0 - Math.sin(way) * lean));
				if (away > wide * (1 - Math.max(0, y) / (tall + 1))) continue;
				double roll = grain.at(x, y + 3, z);
				s.put(x, base + y, z, roll < 0.08 ? vein : roll < 0.5 ? Blocks.POLISHED_BLACKSTONE : roll < 0.7 ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE);
			}
		}
	}

	private boolean free(int x, int z) {
		if (x < STAIR + 4 && z < TOP + 4 && z > -20 && x > STAIR - 4) return false;
		for (int up = 0; up < 3; up++) if (s.resting(x, up, z) != null) return false;
		int feet = s.feet(x, z);
		for (int y = feet; y < feet + 4; y++) if (s.get(x, y, z) != null) return false;
		return true;
	}

	/** Trees that dried where they stood, and what is left of the grass. */
	private void dead() {
		int[][] trees = {{-12, 6, 5}, {13, 8, 6}, {11, -10, 5}, {-3, 13, 4}, {-15, -4, 4}, {5, -14, 5}, {18, -2, 4}, {4, 17, 4}};
		for (int i = 0; i < trees.length; i++) {
			int x = trees[i][0] + grain.between(-1, 1, 50 + i), z = trees[i][1] + grain.between(-1, 1, 70 + i);
			if (bare && i % 3 != 0 || !free(x, z) || grain.at(i, 41) < 0.2) continue;
			if (i % 4 == 3) Scenery.fallenTree(s, x, z, Direction.from2DDataValue((int) (grain.at(i, 42) * 4)), 5, Blocks.DARK_OAK_LOG, Blocks.BASALT, 0.4);
			else bones(x, z, trees[i][2], i);
		}
		for (int x = -20; x <= 24; x++) for (int z = -20; z <= 20; z++) {
			double where = away(x, z) / reach(x, z), roll = grain.at(x, 43, z);
			if (where < 0.55 || where > 1.35 || roll > 0.16 || !free(x, z)) continue;
			boolean dry = where > 0.9 || bare;
			// Nothing takes root in stone.
			if (!dry && !bare) s.soil(x, z, Blocks.COARSE_DIRT, Blocks.BLACKSTONE);
			if (!bare && where > 0.9) s.soil(x, z, Blocks.COARSE_DIRT, Blocks.DIRT);
			if (bare && where < 1.05) continue;
			s.rest(x, 0, z, roll < 0.05 ? Blocks.DEAD_BUSH : roll < 0.11 ? Blocks.SHORT_DRY_GRASS : Blocks.TALL_DRY_GRASS);
		}
	}

	/** Black wood and no leaf, its arms up and away from what killed it. */
	private void bones(int x, int z, int high, int which) {
		Direction away = Direction.getApproximateNearest(x - MIDDLE, 0, z), side = grain.at(which, 44) < 0.5 ? away.getClockWise() : away.getCounterClockWise();
		int bent = high / 2 + 1, bx = x + away.getStepX(), bz = z + away.getStepZ();
		for (int y = 0; y < bent; y++) s.rest(x, y, z, Blocks.DARK_OAK_WOOD);
		// It bends once, and splits.
		for (int y = bent - 1; y < high; y++) s.rest(bx, y, bz, Blocks.DARK_OAK_WOOD);
		for (int y = bent; y < bent + 2; y++) s.rest(x, y, z, Blocks.DARK_OAK_FENCE);
		s.rest(bx + side.getStepX(), high - 1, bz + side.getStepZ(), Scenery.along(Blocks.DARK_OAK_WOOD, side.getAxis()));
		for (int y = high; y < high + 2; y++) s.rest(bx + side.getStepX() * 2, y - 1, bz + side.getStepZ() * 2, Blocks.DARK_OAK_FENCE);
		s.rest(bx, high, bz, Blocks.DARK_OAK_FENCE);
		for (int y = high - 1; y <= high; y++) s.rest(bx + away.getStepX(), y, bz + away.getStepZ(), Blocks.DARK_OAK_FENCE);
		s.rest(bx, high + (which & 1), bz, Blocks.DARK_OAK_FENCE);
		s.soil(x, z, Blocks.ROOTED_DIRT, Blocks.DIRT);
	}

	// ------------------------------------------------------------------------------------------------ under it

	private void dig(int x, int y, int z) {
		s.put(x, y, z, Blocks.AIR);
		dug.add(new BlockPos(x, y, z));
	}

	/** Half of the width of the hall, that high: upright, then in to a point. */
	private static double wide(int up) {
		return up < 4 ? 4 : 4 - (up - 3) * 0.72;
	}

	private void hall() {
		for (int up = 0; up <= 8; up++) for (int x = MIDDLE - 4; x <= MIDDLE + 4; x++) for (int z = NORTH; z <= SOUTH; z++) {
			int side = Math.abs(x - MIDDLE);
			if (side > wide(up) || 4 - side + Math.min(z - NORTH, SOUTH - z) < 2) continue;
			dig(x, FLOOR + up, z);
		}
		// What it stands on: dark plates, and red that comes from everywhere to one place.
		for (int x = MIDDLE - 4; x <= MIDDLE + 4; x++) for (int z = NORTH; z <= SOUTH; z++) if (dug.contains(new BlockPos(x, FLOOR, z))) {
			int side = Math.abs(x - MIDDLE);
			boolean run = side == 2 && z > 2 || side + Math.abs(z) == 4 && z <= 2 || z == 0 && side > 1 && side < 4;
			s.put(x, FLOOR - 1, z, run ? vein : (x + z) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
		}
		for (int z = NORTH + 2; z <= SOUTH - 1; z += 3) rib(z);
		// The nine worlds in a line, on both walls.
		for (int side = -1; side <= 1; side += 2) for (int z = -3; z <= 5; z++) {
			int x = MIDDLE + side * 5;
			s.put(x, FLOOR + 2, z, Blocks.CHISELED_POLISHED_BLACKSTONE);
			s.put(x, FLOOR + 1, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
			s.put(x, FLOOR + 3, z, z % 3 == 0 ? vein : Blocks.RED_NETHER_BRICKS);
		}
		altar();
	}

	/** A black arch from one side to the other, up to the point of the vault. */
	private void rib(int z) {
		for (int side = -1; side <= 1; side += 2) for (int up = 0; up <= 8; up++) {
			int x = MIDDLE + side * (int) Math.floor(wide(up));
			if (!dug.contains(new BlockPos(x, FLOOR + up, z))) continue;
			dug.remove(new BlockPos(x, FLOOR + up, z));
			s.put(x, FLOOR + up, z, up == 0 || up == 3 ? Blocks.POLISHED_BLACKSTONE : up == 2 ? vein : Blocks.POLISHED_BLACKSTONE_BRICKS);
		}
	}

	private void altar() {
		for (int x = MIDDLE - 1; x <= MIDDLE + 1; x++) for (int z = -1; z <= 1; z++) {
			dug.remove(new BlockPos(x, FLOOR, z));
			boolean front = z == 1;
			s.put(x, FLOOR, z, front ? Scenery.steps(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.NORTH) : (x == MIDDLE ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE).defaultBlockState());
		}
		s.put(MIDDLE, FLOOR + 1, 0, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
		dug.remove(new BlockPos(MIDDLE, FLOOR + 1, 0));
		// Behind it, tall and thin, what they thought was worth a kingdom.
		for (int side = -2; side <= 2; side += 2) for (int up = 0; up <= (side == 0 ? 6 : 4); up++) {
			int z = NORTH + (side == 0 ? 0 : 1);
			dug.remove(new BlockPos(MIDDLE + side, FLOOR + up, z));
			s.put(MIDDLE + side, FLOOR + up, z, up == (side == 0 ? 6 : 4) ? Blocks.POLISHED_BLACKSTONE_WALL : up == 3 ? vein : up % 2 == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.CHISELED_POLISHED_BLACKSTONE);
		}
		BlockState candles = Blocks.DYED_CANDLE.pick(DyeColor.BLACK).defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true);
		for (int side = -1; side <= 1; side += 2) s.put(MIDDLE + side, FLOOR + 1, -1, candles);
		// Whoever kept it: only the hem of their hangings is left.
		for (int side = -1; side <= 1; side += 2) for (int z = -1; z <= 2; z += 3) s.put(MIDDLE + side * 3, FLOOR, z, Blocks.CARPET.pick(DyeColor.RED));
	}

	private void stair() {
		for (int i = 0; i < -FLOOR; i++) {
			int y = -1 - i, z = TOP + i;
			for (int x = STAIR; x <= STAIR + 1; x++) {
				s.put(x, y, z, Scenery.steps(grain.at(x, y, 51) < 0.7 ? Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS : Blocks.BLACKSTONE_STAIRS, Direction.NORTH));
				s.put(x, y - 1, z, Blocks.BLACKSTONE);
				for (int up = y + 1; up <= Math.min(y + 4, 1); up++) dig(x, up, z);
			}
		}
		// Along the end of the hall, then in by its middle.
		int end = TOP - FLOOR;
		for (int x = STAIR; x <= MIDDLE + 1; x++) for (int z = end; z <= end + 1; z++) for (int up = 0; up <= 3; up++) dig(x, FLOOR + up, z);
		for (int x = MIDDLE - 1; x <= MIDDLE + 1; x++) for (int up = 0; up <= (x == MIDDLE ? 4 : 3); up++) {
			dig(x, FLOOR + up, SOUTH);
			dig(x, FLOOR + up, SOUTH + 1);
			dig(x, FLOOR + up, end);
		}
		for (int x = STAIR; x <= MIDDLE + 1; x++) for (int z = SOUTH + 1; z <= end + 1; z++) if (dug.contains(new BlockPos(x, FLOOR, z)) && s.get(x, FLOOR - 1, z) == null) {
			s.put(x, FLOOR - 1, z, grain.at(x, 52, z) < 0.2 ? vein : grain.at(x, 53, z) < 0.5 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE);
		}
		// The lips of the crack, and the slab that hides it: it came off the spire, and leans on it.
		for (int x = STAIR - 1; x <= STAIR + 2; x += 3) for (int z = TOP - 1; z <= TOP + 3; z++) if (s.get(x, 0, z) == null && grain.at(x, 54, z) < 0.7) s.put(x, 0, z, grain.at(x, 55, z) < 0.5 ? Blocks.BLACKSTONE : Blocks.SMOOTH_BASALT);
		for (int x = STAIR; x <= STAIR + 1; x++) s.soil(x, TOP - 1, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE);
		for (int z = TOP - 2; z <= TOP + 4; z++) for (int x = STAIR - 4; x <= STAIR + 4; x++) for (int y = -1; y <= 6; y++) {
			double slant = y - (x - (STAIR - 3.4)) * 0.8, end0 = TOP - 2 + (grain.at(y, 56) - 0.5) + Math.max(0, y - 3) * 0.5;
			if (slant < -0.2 || slant > 1.35 || z < end0 || s.get(x, y, z) != null) continue;
			if ((x == STAIR || x == STAIR + 1) && y < 3) continue;
			s.put(x, y, z, grain.at(x, y, z) < 0.12 ? Blocks.CHISELED_POLISHED_BLACKSTONE : grain.at(x, y + 9, z) < 0.3 ? Blocks.BLACKSTONE : Blocks.POLISHED_BLACKSTONE);
		}
	}

	private void walls() {
		for (BlockPos pos : dug) for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
			int x = pos.getX() + i, y = pos.getY() + j, z = pos.getZ() + k;
			if (s.get(x, y, z) != null || y >= s.feet(x, z)) continue;
			double roll = grain.at(x, y + 30, z);
			boolean run = Math.abs(grain.patch(x + z * 0.8 + 15, y + 40 - z * 0.2, 2.8) - 0.5) < 0.05;
			boolean hall = z <= SOUTH + 1 && Math.abs(x - MIDDLE) <= 5;
			if (run) s.put(x, y, z, vein);
			else if (hall) s.put(x, y, z, roll < 0.5 ? Blocks.POLISHED_BLACKSTONE_BRICKS : roll < 0.62 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : roll < 0.85 ? Blocks.POLISHED_BLACKSTONE : Blocks.DEEPSLATE_TILES);
			else s.put(x, y, z, roll < 0.45 ? Blocks.BLACKSTONE : roll < 0.7 ? Blocks.POLISHED_BLACKSTONE_BRICKS : roll < 0.85 ? Blocks.SMOOTH_BASALT : Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS);
		}
	}

	// ------------------------------------------------------------------------------------------------ the Aether

	/** From what holds it below, through the rock, to between the two halves. */
	private void aether() {
		for (int y = FLOOR + 2; y < -4; y++) if (dug.contains(new BlockPos(MIDDLE, y, 0))) s.put(MIDDLE, y, 0, light);
		for (int y = -5; y < 0; y++) if (s.get(MIDDLE, y, 0) == null || s.get(MIDDLE, y, 0).isSolidRender()) s.put(MIDDLE, y, 0, vein);
		s.soil(MIDDLE, 0, vein, Blocks.BLACKSTONE);
		int top = (int) (Math.min(kind.west, kind.east) - (kind == Kind.CROSSED ? 5 : 2));
		for (int y = 0; y <= top; y++) {
			glow(MIDDLE, y, 0);
			// In places it is as wide as the gap lets it.
			double most = 1 - Math.abs(y - top * 0.45) / (top * 0.6);
			for (Direction way : Direction.Plane.HORIZONTAL) for (int far = 1; far <= 2; far++) {
				double wisp = grain.patch(y * 0.9 + way.get2DDataValue() * 17, far * 6, 2.4);
				if (y < 2 || wisp > most * (way.getAxis() == Direction.Axis.Z ? 0.85 : 0.6) - (far - 1) * 0.3) break;
				glow(MIDDLE + way.getStepX() * far, y, way.getStepZ() * far);
			}
		}
		s.put(MIDDLE, HEART, 0, heart);
	}

	private void glow(int x, int y, int z) {
		if (s.get(x, y, z) == null) s.put(x, y, z, light);
	}

	/** What it tore off, and never let go of: around it like a ring that is not finished. */
	private void stones() {
		int top = (int) Math.min(kind.west, kind.east);
		for (int i = 0; i < 9; i++) {
			boolean moves = i % 2 == 0;
			double way = i * 2.4 + grain.at(3, 61) * 6.3, far = 5.8 + grain.at(i, 62) * 2.2, high = 6 + i * (top - 4) / 8.0;
			// To the north and to the south there is nothing in the way.
			double x0 = MIDDLE + Math.cos(way) * far * 0.8, z0 = Math.sin(way) * far + Math.signum(Math.sin(way)) * 1.5;
			if (!room(x0, high, z0, moves)) continue;
			// Splinters of a wall, each on its own slant.
			double size = moves ? 1.35 + grain.at(i, 63) * 0.4 : 1.7 + grain.at(i, 63) * 0.7, turn = grain.at(i, 64) * Math.PI, tilt = 0.35 + grain.at(i, 65) * 0.6;
			List<BlockPos> stone = new ArrayList<>();
			for (int x = -3; x <= 3; x++) for (int y = -3; y <= 3; y++) for (int z = -3; z <= 3; z++) {
				double a = x * Math.cos(turn) + z * Math.sin(turn), thin = z * Math.cos(turn) - x * Math.sin(turn), up = y * Math.cos(tilt) + a * Math.sin(tilt), along = a * Math.cos(tilt) - y * Math.sin(tilt);
				if (Math.abs(up) / size + Math.abs(along) / (size * 0.75) < 1 && Math.abs(thin) < 0.62) stone.add(new BlockPos((int) Math.round(x0) + x, (int) Math.round(high) + y, (int) Math.round(z0) + z));
			}
			for (BlockPos pos : stone) {
				double roll = grain.at(pos.getX(), pos.getY(), pos.getZ());
				Block of = roll < 0.18 ? vein : roll < 0.65 ? Blocks.POLISHED_BLACKSTONE : Blocks.BLACKSTONE;
				if (moves) adrift.add(new AetherLightBlockEntity.Stone(s.turned(pos.getX(), pos.getY(), pos.getZ()).subtract(s.turned(MIDDLE, HEART, 0)), of.defaultBlockState(), i / 2));
				else {
					s.put(pos.getX(), pos.getY(), pos.getZ(), of);
					floating.add(pos);
				}
			}
		}
	}

	/** Whether nothing is there already, nor just above and below for those that move. */
	private boolean room(double x0, double y0, double z0, boolean moves) {
		int up = moves ? 4 : 3;
		for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -up; y <= up; y++) {
			if (s.get((int) Math.round(x0) + x, (int) Math.round(y0) + y, (int) Math.round(z0) + z) != null && Math.abs(x) + Math.abs(z) < 5) return false;
		}
		return true;
	}
}
