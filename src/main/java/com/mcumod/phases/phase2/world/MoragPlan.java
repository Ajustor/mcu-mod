package com.mcumod.phases.phase2.world;

import com.mcumod.core.world.Grain;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Scenery;
import com.mcumod.core.world.Sketch;
import com.mcumod.core.world.Touches;
import com.mcumod.phases.phase2.entity.Orloni;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The vault of Morag: a cliff the sea is leaving, a temple cut in it, and in front the water that is left, with a causeway through it.
 * The sea is on every side or on none: the pool is closed, whatever the land around does.
 *
 * <p>From the causeway: the hall, its side rooms, the choir over it, then the field of light and the room of the Orb. Behind the
 * waterfall of the west, what looters kept for themselves.
 */
final class MoragPlan {

	enum Kind {
		/** A front with columns and a pediment. */
		TEMPLE,
		/** A round gate between needles of basalt. */
		NEEDLES,
		/** The front has fallen in the water, and green grows over it. */
		SUNK
	}

	/** The front of the cliff, the middle of the room of the Orb and half of its width, how far up the choir is. */
	private static final int FACE = -2, ORB = -18, ROUND = 7, CHOIR = 8;
	private static final BlockState WATER = Blocks.WATER.defaultBlockState(), LANTERN = Blocks.SEA_LANTERN.defaultBlockState();

	private final Sketch s;
	private final Kind kind;
	private final Grain grain;
	private final BlockState field, rune;
	private final List<Block> rock, high, bricks;
	private final Block trim;
	/** By z then x, from -32: how high the cliff is, 0 where there is none. */
	private final int[][] cliff = new int[2 * Sketch.REACH + 1][2 * Sketch.REACH + 1];

	private MoragPlan(Sketch s, Kind kind, BlockState field, BlockState rune) {
		this.s = s;
		this.kind = kind;
		this.field = field;
		this.rune = rune;
		this.grain = s.grain.of(6);
		rock = switch (kind) {
			case TEMPLE -> List.of(Blocks.PRISMARINE, Blocks.PRISMARINE, Blocks.TUFF, Blocks.PRISMARINE);
			case NEEDLES -> List.of(Blocks.TUFF, Blocks.SMOOTH_BASALT, Blocks.TUFF, Blocks.PRISMARINE);
			case SUNK -> List.of(Blocks.PRISMARINE, Blocks.MOSSY_COBBLESTONE, Blocks.TUFF, Blocks.PRISMARINE);
		};
		high = switch (kind) {
			case TEMPLE -> List.of(Blocks.TUFF, Blocks.ANDESITE, Blocks.TUFF, Blocks.STONE);
			case NEEDLES -> List.of(Blocks.SMOOTH_BASALT, Blocks.DEEPSLATE, Blocks.SMOOTH_BASALT, Blocks.TUFF);
			case SUNK -> List.of(Blocks.STONE, Blocks.MOSSY_COBBLESTONE, Blocks.ANDESITE, Blocks.STONE);
		};
		bricks = kind == Kind.SUNK ? List.of(Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE, Blocks.MOSSY_STONE_BRICKS) : List.of(Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE);
		trim = Blocks.DARK_PRISMARINE;
	}

	static Kind kind(Sketch s) {
		return Kind.values()[(int) (s.grain.at(5, 5, 5) * Kind.values().length)];
	}

	/** @param field what shuts the room of the Orb from west to east, @param rune the stones its light runs through */
	static void draw(Sketch s, Kind kind, BlockState field, BlockState rune) {
		MoragPlan plan = new MoragPlan(s, kind, field, rune);
		plan.cliff();
		plan.pool();
		plan.causeway();
		if (kind == Kind.NEEDLES) plan.needles();
		else plan.front();
		plan.hall();
		plan.sides();
		plan.choir();
		plan.vault();
		plan.falls(-16, true);
		plan.falls(16, false);
		plan.den();
		plan.columns();
		if (kind != Kind.SUNK) plan.bones();
		plan.growth();
		plan.life();
	}

	private void life() {
		for (int[] at : new int[][] {{-9, 0, 2}, {8, 0, 1}, {-6, 0, -7}, {1, 0, -4}}) s.then(at[0], at[1], at[2], Touches.somebody(l -> new Orloni(Phase2Entities.ORLONI, l), one -> one.setHomeTo(one.blockPosition(), Orloni.ROAMS)));
	}

	// ------------------------------------------------------------------------------------------------ the cliff

	private static boolean inside(int x, int z) {
		return Math.abs(x) <= Sketch.REACH && Math.abs(z) <= Sketch.REACH;
	}

	private int high(int x, int z) {
		return inside(x, z) ? cliff[z + Sketch.REACH][x + Sketch.REACH] : 0;
	}

	private void cliff() {
		for (int z = -31; z <= FACE; z++) for (int x = -27; x <= 27; x++) {
			double away = Math.pow(x / 25.0, 4) + Math.pow((z + 14.5) / 16.5, 4) + (grain.patch(x, z, 5) - 0.5) * 0.35;
			double top = 13 + 7 * grain.of(2).patch(x, z, 9) + 5 * Math.exp(-(x * x + (z + 12.0) * (z + 12)) / 90);
			int h = (int) Math.round(top * Mth.clamp((1 - away) * 2.4, 0, 1));
			// In steps, as rock breaks.
			h -= Math.floorMod(h + (int) (grain.patch(x, z, 7) * 3), 3);
			if (Math.abs(x) <= 13 && z >= -12) h = Math.max(h, 16);
			else if (Math.abs(x) <= 20 && z >= -11) h = Math.max(h, 8 + (int) (grain.patch(x + 90, z, 6) * 5));
			if (Math.hypot(x, z - ORB) < ROUND + 3) h = Math.max(h, 14);
			int before = (int) Math.round(s.before(x, z));
			if (h > Math.max(0, before)) cliff[z + Sketch.REACH][x + Sketch.REACH] = h;
		}
		for (int z = -31; z <= FACE; z++) for (int x = -27; x <= 27; x++) {
			int h = high(x, z);
			if (h == 0) continue;
			s.land(x, z, h, 1);
			boolean green = s.ground.cover() == Ground.Cover.GRASS && grain.patch(x, z, 4) > (kind == Kind.SUNK ? 0.25 : 0.55);
			s.soil(x, z, s.ground.cover() == Ground.Cover.SNOW ? Blocks.SNOW_BLOCK : green ? Blocks.MOSS_BLOCK : rock(x, h, z), Blocks.STONE);
			int low = h;
			for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) low = Math.min(low, high(x + dx, z + dz) > 0 ? high(x + dx, z + dz) : (int) Math.round(s.before(x + dx, z + dz)));
			for (int y = Math.max(low, -14) - 2; y < h - 1; y++) s.put(x, y, z, rock(x, y, z));
		}
	}

	private Block rock(int x, int y, int z) {
		int layer = y + (int) Math.round(grain.patch(x, z, 8) * 4);
		return grain.pick(layer < 9 ? rock : high, x / 2, layer / 2, z / 2);
	}

	private Block brick(int x, int y, int z) {
		return grain.pick(bricks, x, y, z);
	}

	/** Digs that, and lines what is around it with bricks. */
	private void room(int x0, int y0, int z0, int x1, int y1, int z1) {
		for (int x = x0 - 1; x <= x1 + 1; x++) for (int y = y0 - 1; y <= y1 + 1; y++) for (int z = z0 - 1; z <= z1 + 1; z++) {
			boolean open = x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1;
			if (open) s.put(x, y, z, Blocks.AIR);
			else if (z <= FACE && !air(x, y, z)) s.put(x, y, z, y < y0 ? tile(x, z) : brick(x, y, z));
		}
	}

	private boolean air(int x, int y, int z) {
		BlockState there = s.get(x, y, z);
		return there != null && there.isAir();
	}

	private Block tile(int x, int z) {
		return Math.floorMod(x + z, 4) == 0 ? trim : brick(x, 40, z);
	}

	// ------------------------------------------------------------------------------------------------ the water

	private static boolean apron(int x, int z) {
		return Math.abs(x) <= 13 && z <= 3;
	}

	private static boolean pool(int x, int z) {
		if (apron(x, z) || z <= FACE) return false;
		return Math.abs(x) >= 14 && Math.abs(x) <= 18 && z <= 9 || Math.pow(x / 20.0, 2) + Math.pow((z - 14) / 12.5, 2) < 1;
	}

	private void pool() {
		for (int z = FACE + 1; z <= Sketch.REACH; z++) for (int x = -28; x <= 28; x++) {
			if (pool(x, z)) {
				int floor = pool(x - 2, z) && pool(x + 2, z) && pool(x, z + 2) && pool(x, z - 2) ? -3 - (int) (grain.patch(x, z, 5) * 1.6) : -2;
				s.land(x, z, floor, 1);
				double kind = grain.patch(x, z, 4);
				s.soil(x, z, kind < 0.35 ? Blocks.SAND : kind < 0.6 ? Blocks.GRAVEL : kind < 0.8 ? Blocks.CLAY : Blocks.PRISMARINE, Blocks.CLAY);
				s.fill(x, floor, z, x, -1, z, WATER);
				continue;
			}
			double away = 9;
			for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) if (pool(x + dx, z + dz) || apron(x + dx, z + dz) && z + dz > FACE) away = Math.min(away, Math.hypot(dx, dz));
			if (away > 7) continue;
			double before = s.before(x, z);
			s.land(x, z, Math.max(0, Math.min(before, away)), away < 2.9 ? 1 : Math.max(0, 1 - (away - 2.5) / 4.5));
			if (away < 4 + grain.patch(x, z, 3) * 2) s.soil(x, z, grain.pick(List.of(Blocks.GRAVEL, Blocks.PRISMARINE, Blocks.SAND, Blocks.TUFF, Blocks.GRAVEL), x, 8, z), Blocks.TUFF);
			else s.clear(x, z);
		}
		// What is left of a wall around it, and rocks.
		for (int z = 4; z <= 26; z++) for (int x = -22; x <= 22; x++) {
			if (pool(x, z) || !(pool(x - 1, z) || pool(x + 1, z) || pool(x, z - 1) || pool(x, z + 1)) || Math.abs(x) < 4) continue;
			int tall = (int) Math.floor(grain.patch(x, z, 4) * 5 - 1.6);
			for (int y = 0; y < tall; y++) s.put(x, y, z, brick(x, y, z));
			if (tall > 0) s.put(x, tall, z, Blocks.PRISMARINE_BRICK_SLAB);
		}
		Scenery.boulder(s, -24, 12, 2.6, rock);
		Scenery.boulder(s, 24, 17, 3, rock);
		Scenery.boulder(s, 16, 27, 2, rock);
	}

	/** Slabs over the water, as many as are left. */
	private void causeway() {
		for (int x = -13; x <= 13; x++) for (int z = FACE + 1; z <= 3; z++) {
			s.land(x, z, 0, 1);
			s.soil(x, z, z == 3 || Math.abs(x) == 13 ? trim : tile(x, z), Blocks.PRISMARINE);
			for (int y = -5; y < -1; y++) if (z == 3 || Math.abs(x) == 13) s.put(x, y, z, brick(x, y, z));
		}
		for (int z = 4; z <= Sketch.REACH; z++) for (int x = -2; x <= 2; x++) {
			boolean pier = Math.floorMod(z, 5) == 0, over = pool(x, z);
			if (!over) {
				s.land(x, z, z < 28 ? 0 : s.before(x, z) * (z - 27) / 6.0, 1);
				s.soil(x, z, z < 28 || grain.at(x, 14, z) < 0.6 - (z - 28) * 0.12 ? tile(x, z) : Blocks.GRAVEL, Blocks.PRISMARINE);
				continue;
			}
			double worn = grain.at(x, 13, z);
			if (pier && Math.abs(x) <= 1) for (int y = -5; y < -1; y++) s.put(x, y, z, brick(x, y, z));
			if (Math.abs(x) == 2 && worn < 0.45) continue;
			s.put(x, -1, z, worn > 0.72 && !pier ? Blocks.PRISMARINE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true) : tile(x, z).defaultBlockState());
		}
		// Two stones that stand where it begins, with the sign one will see again.
		for (int side = -1; side <= 1; side += 2) {
			s.fill(side * 4, 0, 27, side * 4, side < 0 || kind == Kind.SUNK ? 1 : 3, 27, trim);
			s.put(side * 4, 1, 27, rune);
		}
	}

	private void falls(int middle, boolean wide) {
		int top = 99, half = wide ? 1 : 0;
		for (int x = middle - half - 1; x <= middle + half + 1; x++) for (int z = FACE - 3; z <= FACE; z++) top = Math.min(top, high(x, z));
		for (int x = middle - half - 1; x <= middle + half + 1; x++) for (int z = FACE - 3; z <= FACE; z++) {
			for (int y = top; y < high(x, z); y++) if (Math.abs(x - middle) <= half && z > FACE - 3) s.put(x, y, z, Blocks.AIR);
			if (Math.abs(x - middle) <= half && z > FACE - 3) s.put(x, top - 1, z, WATER);
			else s.put(x, top - 1, z, rock(x, top - 1, z));
			s.put(x, top - 2, z, rock(x, top - 2, z));
		}
		for (int x = middle - half; x <= middle + half; x++) {
			s.put(x, top - 1, FACE + 1, WATER.setValue(LiquidBlock.LEVEL, 1));
			for (int y = top - 2; y >= 0; y--) s.put(x, y, FACE + 1, WATER.setValue(LiquidBlock.LEVEL, 8));
		}
		for (int side = -1; side <= 1; side += 2) s.put(middle + side * (half + 1), -1, FACE + 1, rune);
	}

	// ------------------------------------------------------------------------------------------------ the front

	private void front() {
		boolean sunk = kind == Kind.SUNK;
		for (int x = -12; x <= 12; x++) for (int y = 0; y <= 13; y++) s.put(x, y, FACE + 1, Math.abs(x) == 12 ? trim : y == 5 || y == 11 ? trim : brick(x, y, 0));
		for (int x : new int[] {-10, -5, 4, 9}) {
			int stands = sunk && x == 9 ? 3 : sunk && x == 4 ? 7 : 99;
			for (int dx = 0; dx <= 1; dx++) for (int dz = 1; dz <= 2; dz++) {
				int px = x + dx, pz = FACE + 1 + dz;
				int tall = Math.min(10, stands + (int) (grain.at(px, 21, pz) * 3));
				for (int y = 0; y <= tall; y++) s.put(px, y, pz, y == 0 || y == 10 ? trim : brick(px, y, pz));
			}
		}
		// What lies on the columns, and the pediment over it.
		for (int y = 11; y <= 19; y++) {
			int half = y <= 13 ? 12 : 12 - (y - 13) * 2;
			for (int x = -half; x <= half; x++) for (int z = FACE + 1; z <= FACE + 3; z++) {
				if (sunk && x > 1 - (y - 11) * 0.8 + grain.at(x, y, z) * 1.6) continue;
				if (y > 13 && z > FACE + 2 && Math.abs(x) < half - 1) continue;
				boolean edge = y == 11 || y == 13 || y > 13 && Math.abs(x) >= half - 1;
				s.put(x, y, z, edge ? trim : brick(x, y, z));
			}
			if (y > 13 && !sunk) for (int side = -1; side <= 1; side += 2) s.put(side * (half + 1), y, FACE + 3, Blocks.PRISMARINE_BRICK_SLAB);
		}
		if (!sunk) for (int x = -1; x <= 1; x++) for (int y = 14; y <= 16; y++) s.put(x, y, FACE + 2, x == 0 && y == 15 ? LANTERN : x == 0 || y == 15 ? rune : trim.defaultBlockState());
		gate(5);
		for (int side = -1; side <= 1; side += 2) for (int y = 1; y <= 3; y += 2) s.put(side * 3, y, FACE + 1, rune);
		if (!sunk) return;
		// Its other half, where it fell.
		for (int i = 0; i < 26; i++) {
			int x = 5 + (int) (grain.at(i, 41, 0) * 10), z = 1 + (int) (grain.at(i, 41, 1) * 12), y = pool(x, z) ? s.feet(x, z) : 0, tall = pool(x, z) ? -2 - y : 0;
			for (int up = 0; up < 1 + tall + grain.at(i, 41, 2) * 3; up++) if (s.get(x, y + up, z) == null || s.get(x, y + up, z).is(Blocks.WATER)) s.put(x, y + up, z, up == 0 ? brick(x, y, z) : grain.at(x, up, z) < 0.5 ? trim : brick(x, up, z));
		}
	}

	/** An arch, and the window of the choir over it with what one stands on. */
	private void gate(int tall) {
		for (int x = -2; x <= 2; x++) for (int z = FACE; z <= FACE + 1; z++) for (int y = 0; y < tall; y++) s.put(x, y, z, Blocks.AIR);
		for (int side = -1; side <= 1; side += 2) s.put(side * 2, tall - 1, FACE + 1, Scenery.stepsUpsideDown(Blocks.DARK_PRISMARINE_STAIRS, side < 0 ? Direction.WEST : Direction.EAST));
		for (int x = -1; x <= 1; x++) for (int y = CHOIR; y < CHOIR + 3; y++) for (int z = FACE; z <= FACE + 1; z++) s.put(x, y, z, Blocks.AIR);
		for (int x = -2; x <= 2; x++) s.put(x, CHOIR - 1, FACE + 2, Scenery.upper(Blocks.DARK_PRISMARINE_SLAB));
	}

	/** Basalt as it grows, higher the further it is from the gate. */
	private void needles() {
		for (int x = -14; x <= 14; x++) for (int z = FACE + 1; z <= FACE + 3; z++) {
			int from = Math.abs(x);
			if (from <= 5 && z > FACE + 1) continue;
			int cell = Math.floorDiv(x + (z & 1), 2);
			double tall = 9 + from * 0.75 + grain.at(cell, 51, z) * 7 - (z - FACE - 1) * 4.5;
			if (from <= 5) tall = 12 + grain.at(cell, 52, 0) * 4;
			Block of = grain.at(cell, 53, z) < 0.5 ? Blocks.BASALT : Blocks.POLISHED_BASALT;
			for (int y = 0; y < tall; y++) s.put(x, y, z, Scenery.along(of, Direction.Axis.Y));
		}
		// The gate: a ring of carved stone, its signs all lit.
		for (int x = -5; x <= 5; x++) for (int y = 0; y <= 8; y++) {
			double away = Math.hypot(x, y - 2.5);
			if (away > 5.4 || away < 2.6) continue;
			boolean sign = away > 3.2 && away < 4.4 && Math.floorMod(Math.round(Math.atan2(y - 2.5, x) / Math.PI * 8), 2) == 0;
			for (int z = FACE + 1; z <= FACE + 2; z++) s.put(x, y, z, away > 4.4 ? trim.defaultBlockState() : sign ? rune : brick(x, y, z).defaultBlockState());
		}
		gate(5);
		for (int x = -14; x <= 14; x++) if (Math.abs(x) > 6 && grain.at(x, 54, 0) < 0.4) for (int y = -3; y < 1 + grain.at(x, 54, 1) * 4; y++) s.put(x, y, 4 + (x & 1), Scenery.along(Blocks.BASALT, Direction.Axis.Y));
	}

	// ------------------------------------------------------------------------------------------------ inside

	private void hall() {
		room(-2, 0, -9, 2, 5, FACE);
		for (int z = -9; z <= FACE; z += 3) {
			for (int side = -1; side <= 1; side += 2) {
				for (int y = 0; y <= 5; y++) s.put(side * 3, y, z, trim);
				s.put(side * 2, 5, z, Scenery.stepsUpsideDown(Blocks.DARK_PRISMARINE_STAIRS, side < 0 ? Direction.WEST : Direction.EAST));
			}
			s.put(0, 6, z, z == -6 ? LANTERN : trim.defaultBlockState());
		}
		// Slabs one hears turn under the foot.
		for (int z = -8; z <= FACE; z++) for (int x = -1; x <= 1; x++) if (grain.at(x, 60, z) < 0.3) s.put(x, -1, z, Blocks.CRACKED_STONE_BRICKS);
		s.put(-2, 0, -4, Blocks.SKELETON_SKULL);
		s.put(-2, 0, -3, Blocks.COBWEB);
	}

	private void sides() {
		// To the east, the stone the light obeys. One follows it from the field.
		room(5, 0, -8, 9, 3, -4);
		s.air(3, 0, -7, 4, 2, -5);
		for (int x = 3; x <= 4; x++) for (int z = -7; z <= -5; z++) s.put(x, -1, z, tile(x, z));
		for (int z = -10; z <= -6; z++) s.put(2, -1, z, rune);
		for (int x = 3; x <= 7; x++) s.put(x, -1, -6, rune);
		for (int[] at : new int[][] {{6, -7}, {6, -5}, {8, -7}, {8, -5}}) s.put(at[0], -1, at[1], trim);
		s.put(7, 0, -6, Blocks.STONE_PRESSURE_PLATE);
		s.put(9, 1, -6, rune);
		s.put(7, 4, -6, LANTERN);
		for (int z : new int[] {-8, -4}) for (int x : new int[] {5, 9}) s.fill(x, 0, z, x, 3, z, trim);
		// To the west, those who did not find it, and the stair to the choir.
		room(-10, 0, -11, -5, 4, -3);
		s.air(-4, 0, -6, -3, 2, -5);
		for (int x = -4; x <= -3; x++) for (int z = -6; z <= -5; z++) s.put(x, -1, z, tile(x, z));
		for (int x = -10; x <= -9; x++) for (int up = 0; up < CHOIR; up++) {
			int z = -11 + up;
			for (int y = 0; y < up; y++) s.put(x, y, z, brick(x, y, z));
			s.put(x, up, z, Scenery.steps(Blocks.PRISMARINE_BRICK_STAIRS, Direction.SOUTH));
			for (int y = up + 1; y <= up + 3; y++) s.put(x, y, z, Blocks.AIR);
		}
		s.put(-6, 0, -10, Blocks.SKELETON_SKULL);
		s.put(-7, 0, -10, Scenery.along(Blocks.BONE_BLOCK, Direction.Axis.X));
		s.put(-5, 0, -9, Blocks.SKELETON_SKULL);
		s.put(-5, 0, -8, Blocks.COBWEB);
		s.put(-8, 0, -11, Blocks.DECORATED_POT);
		s.put(-5, 0, -11, Blocks.DECORATED_POT);
		s.put(-5, 0, -3, Blocks.SOUL_LANTERN);
		s.put(-7, 0, -7, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.EAST).setValue(LecternBlock.HAS_BOOK, true));
		s.then(-7, 0, -7, Touches.book("morag_log", "Kraglin", 5));
		s.put(-7, 5, -7, LANTERN);
	}

	private void choir() {
		room(-4, CHOIR, -9, 4, CHOIR + 3, FACE - 1);
		s.air(-1, CHOIR, FACE, 1, CHOIR + 2, FACE);
		// From the last step.
		for (int x = -10; x <= -5; x++) for (int z = -4; z <= -2; z++) for (int y = CHOIR - 1; y <= CHOIR + 3; y++) {
			boolean open = z == -3 && y >= CHOIR && y <= CHOIR + 2;
			if (open) s.put(x, y, z, Blocks.AIR);
			else if (z != -4 || x > -9) s.put(x, y, z, brick(x, y, z));
		}
		for (int z = -8; z <= -4; z += 2) for (int side = -1; side <= 1; side += 2) s.put(side * 5, CHOIR + 1, z, side < 0 && z == -4 ? trim.defaultBlockState() : rune);
		// The seat of whoever kept the Orb.
		s.put(0, CHOIR, -9, Scenery.steps(Blocks.DARK_PRISMARINE_STAIRS, Direction.NORTH));
		for (int side = -1; side <= 1; side += 2) {
			s.put(side, CHOIR, -9, Blocks.PRISMARINE_WALL);
			s.put(side * 3, CHOIR, -8, Blocks.PRISMARINE_WALL);
			s.put(side * 3, CHOIR + 1, -8, Blocks.SOUL_LANTERN);
		}
		s.put(0, CHOIR + 1, -10, rune);
		s.put(0, CHOIR + 2, -10, LANTERN);
		s.put(3, CHOIR, -4, Blocks.DECORATED_POT);
	}

	private void vault() {
		for (int z = ORB - ROUND - 2; z <= -11; z++) for (int x = -ROUND - 2; x <= ROUND + 2; x++) {
			double away = Math.hypot(x, z - ORB);
			for (int y = -1; y <= 11; y++) {
				double round = y < 5 ? ROUND + 0.4 : Math.sqrt(Math.max(0, 1 - Math.pow((y - 4) / 6.4, 2))) * (ROUND + 0.4);
				if (y >= 0 && away <= round) s.put(x, y, z, Blocks.AIR);
				else if (away <= round + 1.7 || y == 10 && away < 3) {
					boolean rib = y >= 0 && Math.floorMod(Math.round(Math.atan2(z - ORB, x) / Math.PI * 6), 2) == 0 && away <= round + 0.9;
					s.put(x, y, z, y < 0 ? Math.abs(away - 5) < 0.5 ? rune : Math.abs(away - 3) < 0.5 ? trim.defaultBlockState() : brick(x, y, z).defaultBlockState() : rib || y == 5 ? trim.defaultBlockState() : brick(x, y, z).defaultBlockState());
				}
			}
		}
		// Its door: the frame, the light, and its way out for whoever is in.
		for (int x = -3; x <= 3; x++) for (int y = 0; y <= 6; y++) for (int z = -11; z <= -10; z++) s.put(x, y, z, Math.abs(x) == 3 || y > 4 ? trim : Blocks.AIR);
		for (int x = -2; x <= 2; x++) {
			for (int y = 0; y <= 4; y++) s.put(x, y, -10, field);
			s.put(x, -1, -10, rune);
			s.put(x, -1, -11, trim);
		}
		s.fill(2, -1, -13, 2, -1, -11, rune);
		s.put(2, 0, -13, Blocks.STONE_PRESSURE_PLATE);
		// What was written by those who had understood.
		s.put(-2, 2, -9, Blocks.WARPED_WALL_SIGN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
		s.then(-2, 2, -9, Touches.sign("morag", DyeColor.LIGHT_BLUE, true));
		// The Orb.
		Sketch.disc(0, ORB, 1.5, (x, z) -> s.put(x, 0, z, x == 0 && z == ORB ? LANTERN : trim.defaultBlockState()));
		for (Direction way : Direction.Plane.HORIZONTAL) s.put(way.getStepX() * 2, 0, ORB + way.getStepZ() * 2, Scenery.steps(Blocks.DARK_PRISMARINE_STAIRS, way.getOpposite()));
		s.put(0, 1, ORB, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
		s.then(0, 1, ORB, Touches.loot("morag_vault"));
		s.put(0, 10, ORB, LANTERN);
		s.put(0, 9, ORB, Blocks.IRON_CHAIN);
		s.put(0, 8, ORB, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		for (int side = -1; side <= 1; side += 2) for (int dz = -4; dz <= 4; dz += 8) {
			s.fill(side * 4, 0, ORB + dz, side * 4, 3, ORB + dz, brick(side, 1, dz));
			s.put(side * 4, 4, ORB + dz, rune);
		}
	}

	private void den() {
		room(-18, 0, -8, -13, 2, -4);
		s.air(-16, 0, -3, -16, 1, FACE);
		s.put(-16, -1, -3, Blocks.GRAVEL);
		s.put(-16, -1, FACE, Blocks.PRISMARINE);
		s.put(-14, 0, -8, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		s.then(-14, 0, -8, Touches.loot("morag_looter"));
		s.put(-13, 0, -8, Blocks.CRAFTING_TABLE);
		s.put(-13, 0, -5, Blocks.SOUL_CAMPFIRE);
		s.put(-18, 0, -8, Blocks.SKELETON_SKULL);
		s.put(-18, 0, -7, Blocks.CARPET.pick(DyeColor.BROWN));
		s.put(-18, 0, -6, Blocks.CARPET.pick(DyeColor.BROWN));
		s.put(-16, 0, -8, Blocks.LODESTONE);
		s.put(-16, 1, -8, Blocks.LIGHTNING_ROD.waxed().unaffected());
	}

	// ------------------------------------------------------------------------------------------------ what lies around

	private void columns() {
		for (int z : new int[] {8, 13, 18, 23}) for (int side = -1; side <= 1; side += 2) {
			int x = side < 0 ? -7 : 6, which = z + side;
			if (!pool(x, z) || !pool(x + 1, z + 1)) continue;
			int tall = 2 + (int) (grain.at(which, 70, 0) * 8);
			for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
				int top = tall == 9 ? 9 : tall + (int) (grain.at(x + dx, 71, z + dz) * 2.6);
				for (int y = -6; y <= top; y++) s.put(x + dx, y, z + dz, y == 9 || y == 0 ? trim.defaultBlockState() : y == -1 && dx + dz == 1 ? rune : brick(x + dx, y, z + dz).defaultBlockState());
			}
			// Its other end in the water, away from the causeway.
			if (tall < 6) for (int i = 0; i < 4; i++) for (int dz = 0; dz <= 1; dz++) {
				int px = x + (side < 0 ? -3 - i : 4 + i);
				if (pool(px, z + dz)) for (int y = s.feet(px, z + dz); y <= (i < 2 ? -2 : -1); y++) s.put(px, y, z + dz, i == 3 ? trim : brick(px, y, z + dz));
			}
		}
	}

	/** Something big that the water left behind. */
	private void bones() {
		int x0 = 12;
		for (int i = 0; i < 13; i++) {
			int z = 8 + i, x = x0 + (int) Math.round(Math.sin(i * 0.35) * 1.4);
			if (!pool(x, z)) continue;
			s.put(x, -2, z, Scenery.along(Blocks.BONE_BLOCK, Direction.Axis.Z));
			s.put(x, -1, z, Scenery.along(Blocks.BONE_BLOCK, Direction.Axis.Z));
			if (i % 3 != 0 || i == 12) continue;
			int tall = 4 - Math.abs(i - 5) / 3;
			for (int side = -1; side <= 1; side += 2) {
				if (grain.at(i, 80, side) < 0.18) continue;
				s.put(x + side, -1, z, Scenery.along(Blocks.BONE_BLOCK, Direction.Axis.X));
				s.put(x + side * 2, 0, z, Scenery.along(Blocks.BONE_BLOCK, Direction.Axis.X));
				for (int y = 1; y < tall; y++) s.put(x + side * 3, y, z, Scenery.along(Blocks.BONE_BLOCK, Direction.Axis.Y));
				s.put(x + side * 2, tall, z, Scenery.along(Blocks.BONE_BLOCK, Direction.Axis.X));
			}
		}
	}

	private void growth() {
		boolean cold = s.ground.cover() == Ground.Cover.SNOW;
		for (int z = 4; z <= 27; z++) for (int x = -20; x <= 20; x++) {
			if (!pool(x, z)) continue;
			int floor = s.feet(x, z);
			BlockState low = s.get(x, floor, z), over = s.get(x, floor + 1, z);
			if (low == null || !low.is(Blocks.WATER) || over != null && !over.is(Blocks.WATER) && floor < -2) continue;
			double chance = grain.at(x, 90, z);
			if (chance < 0.22) s.put(x, floor, z, Blocks.SEAGRASS);
			else if (chance < 0.25 && !cold) s.put(x, floor, z, Blocks.SEA_PICKLE.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true).setValue(BlockStateProperties.PICKLES, 3));
			if (kind == Kind.SUNK && !cold && chance > 0.9 && Math.abs(x) > 3 && s.get(x, 0, z) == null && s.get(x, -1, z).is(Blocks.WATER)) s.put(x, 0, z, Blocks.LILY_PAD);
		}
		if (kind == Kind.SUNK && !cold) for (int x = -26; x <= 26; x++) for (int z = -31; z <= FACE; z++) for (Direction way : Direction.Plane.HORIZONTAL) {
			// From the edge of the rock, down its side.
			int h = high(x, z), ox = x + way.getStepX(), oz = z + way.getStepZ(), foot = Math.max(high(ox, oz), (int) Math.round(s.before(ox, oz)));
			if (h - foot < 4 || grain.at(x * 5 + way.get2DDataValue(), 95, z) > 0.16) continue;
			for (int y = h - 2, long_ = 2 + (int) (grain.at(x, 96, z) * 6); y > foot && long_ > 0; y--, long_--) {
				if (s.get(ox, y, oz) != null) break;
				s.put(ox, y, oz, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(way.getOpposite()), true));
			}
		}
		for (int x = -26; x <= 26; x++) for (int z = -31; z <= Sketch.REACH; z++) {
			if (pool(x, z) || apron(x, z) || s.ground.cover() != Ground.Cover.GRASS || grain.at(x, 97, z) > (kind == Kind.SUNK ? 0.1 : 0.05)) continue;
			boolean top = high(x, z) > 0;
			if (top && z > FACE - 2 || Math.abs(x) < 4 && z > 0) continue;
			if (s.resting(x, 0, z) == null && (top || s.get(x, s.feet(x, z), z) == null)) s.rest(x, 0, z, top ? Blocks.MOSS_CARPET : Blocks.SHORT_GRASS);
		}
	}
}
