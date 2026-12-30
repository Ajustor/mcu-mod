package com.mcumod.phases.phase1.world;

import com.mcumod.core.world.Grain;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Scenery;
import com.mcumod.core.world.Sketch;
import com.mcumod.core.world.Touches;
import com.mcumod.phases.story.entity.Keeper;
import com.mcumod.phases.story.entity.StoryEntities;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The church of Tønsberg: a base of stone, standing timber above it, steep roofs one over the other, and in front a tower that half fell.
 * Around it the graves, a low wall, a dead tree. Under the choir, by a stair in the west aisle, the crypt: its north wall is the tree of the
 * world, and behind the tree is what the guardians hid.
 *
 * <p>One comes in by the south, through the tower.
 */
final class ChapelPlan {

	enum Kind {
		/** Somebody looks after it. */
		KEPT(0.1),
		/** Those who came for the Tesseract went through its wall. */
		BREACHED(0.22),
		/** The forest takes it back. */
		OVERGROWN(0.34);

		final double worn;

		Kind(double worn) {
			this.worn = worn;
		}
	}

	/** Where feet are in the nave, in the choir and in the crypt. */
	private static final int NAVE = 1, CHOIR = 2, CRYPT = -6;
	/** Half of it with its aisles, half of the high nave, its two ends, the back of the choir, the front of the tower. */
	private static final int AISLE = 6, HIGH = 3, BACK = -4, FRONT = 8, CHEVET = -10, TOWER = 13;
	/** The wall with the tree: its middle, and how far it goes on each side. */
	private static final int FRESCO = -8;

	private final Sketch s;
	private final Kind kind;
	private final Grain grain;

	private ChapelPlan(Sketch s, Kind kind) {
		this.s = s;
		this.kind = kind;
		this.grain = s.grain.of(2);
	}

	static Kind kind(Sketch s) {
		return Kind.values()[(int) (s.grain.at(4, 4, 4) * Kind.values().length)];
	}

	/** @param fresco the block of the wall there: 0 to 4 from west to east, then 0 to 3 from the ground up, 5 times that */
	static void draw(Sketch s, Kind kind, BlockState tesseract, IntFunction<BlockState> fresco) {
		ChapelPlan plan = new ChapelPlan(s, kind);
		plan.land();
		plan.path();
		plan.yard();
		plan.graves();
		plan.nave();
		plan.choir();
		plan.sacristy();
		plan.tower();
		plan.inside();
		plan.crypt(tesseract, fresco);
		if (kind == Kind.BREACHED) plan.breach();
		if (kind == Kind.OVERGROWN) plan.overgrown();
		plan.life();
	}

	/** Where the Tesseract is, from the middle. */
	static BlockPos tesseract() {
		return new BlockPos(0, CRYPT + 1, FRESCO - 1);
	}

	/** Somebody still keeps it, unless the forest does: then only bats live there. */
	private void life() {
		if (kind != Kind.OVERGROWN) {
			BlockPos bell = kind == Kind.KEPT ? BELL : LOW_BELL;
			s.then(6, CHOIR, -7, (level, pos, turn) -> {
				BlockPos middle = pos.subtract(s.turned(6, CHOIR, -7));
				Touches.somebody(l -> new Keeper(StoryEntities.KEEPER, l), keeper -> keeper.lives(middle.offset(s.turned(bell.getX(), bell.getY(), bell.getZ())), middle.offset(s.turned(0, NAVE, bell.getZ())), pos)).apply(level, pos, turn);
			});
		}
		if (kind != Kind.KEPT) for (int[] at : new int[][] {{-1, CRYPT + 3, -3}, {1, CRYPT + 3, -5}, {-1, 9, 11}}) {
			s.then(at[0], at[1], at[2], Touches.somebody(level -> new Bat(EntityTypes.BAT, level), bat -> bat.setResting(true)));
		}
	}

	// ------------------------------------------------------------------------------------------------ matter

	private static final List<Block> WALL = List.of(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.CRACKED_STONE_BRICKS),
			MOSSY = List.of(Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_STONE_BRICKS);

	/** Moss climbs from the ground, by patches. */
	private Block stone(int x, int y, int z) {
		double moss = grain.patch(x + y * 0.7, z + y * 0.7, 3.5) + (kind == Kind.OVERGROWN ? 0.2 : 0) - Math.max(0, y) * 0.05;
		return moss > 0.68 ? grain.pick(MOSSY, x, y, z) : grain.pick(WALL, x, y, z);
	}

	private void stone(int x0, int y0, int z0, int x1, int y1, int z1) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (int y = y0; y <= y1; y++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) s.put(x, y, z, stone(x, y, z));
	}

	/** Shingles, some of them of another age. */
	private boolean old(int x, int y, int z) {
		return grain.patch(x + y, z, 2.5) > 0.7;
	}

	private BlockState shingle(int x, int y, int z, Direction up) {
		return Scenery.steps(old(x, y, z) ? Blocks.SPRUCE_STAIRS : Blocks.DARK_OAK_STAIRS, up);
	}

	private boolean hole(int x, int z) {
		return grain.patch(x + 50, z + 50, 4.5) > 1 - kind.worn || kind != Kind.KEPT && Math.hypot(x - 3, z - 2) + grain.at(x, 71, z) < kind.worn * 11;
	}

	private void roofed(int x, int y, int z, BlockState state) {
		if (!hole(x, z)) s.put(x, y, z, state);
	}

	// ------------------------------------------------------------------------------------------------ around it

	private void land() {
		for (int x = -32; x <= 32; x++) for (int z = -32; z <= 32; z++) {
			int ax = x < 0 ? Math.max(0, -AISLE - 1 - x) : Math.max(0, x - 10), az = z < 0 ? Math.max(0, CHEVET - 1 - z) : Math.max(0, z - TOWER - 1);
			double out = Math.hypot(ax, az);
			if (out < 7) s.land(x, z, 0, out <= 1 ? 1 : 1 - (out - 1) / 6);
			if (inYard(x, z, -4)) s.clear(x, z);
		}
	}

	/** Whether that is within the low wall, so many blocks at least. */
	private boolean inYard(int x, int z, double margin) {
		double u = (x + 4) / (17.5 - margin), v = (z - 2) / (18.5 - margin);
		return Math.pow(Math.abs(u), 3) + Math.pow(Math.abs(v), 3) < 1;
	}

	private void path() {
		int bend = grain.at(1, 72) < 0.5 ? -5 : 5;
		Scenery.path(s, new int[][] {{0, TOWER + 1}, {0, 21}, {bend / 2, 26}, {bend, 32}}, 1.6, List.of(Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.GRAVEL, Blocks.COARSE_DIRT, Blocks.COBBLESTONE));
		Scenery.path(s, new int[][] {{0, TOWER + 2}, {-10, 9}, {-14, 2}, {-14, -8}}, 1.1, List.of(Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.COARSE_DIRT));
	}

	private void yard() {
		for (int x = -26; x <= 18; x++) for (int z = -20; z <= 24; z++) {
			if (!inYard(x, z, 0) || inYard(x, z, 1) || Math.abs(x) <= 1 && z > 0) continue;
			double fallen = grain.patch(x, z, 3);
			if (fallen > 0.86 - kind.worn * 0.5) {
				if (grain.at(x, 73, z) < 0.5) s.rest(x, 0, z, Blocks.COBBLESTONE_SLAB);
				continue;
			}
			boolean moss = grain.patch(x + 30, z, 4) > 0.55;
			s.rest(x, 0, z, moss ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
			if (grain.at(x, 74, z) < 0.86) s.rest(x, 1, z, moss ? Blocks.MOSSY_COBBLESTONE_SLAB : Blocks.COBBLESTONE_SLAB);
		}
		// The gate to the churchyard, under its own little roof.
		int gate = 21;
		for (int side = -1; side <= 1; side += 2) {
			for (int y = 0; y < 3; y++) s.rest(side * 2, y, gate, y == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : Scenery.along(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
			for (int z = gate - 1; z <= gate + 1; z++) {
				Direction in = side < 0 ? Direction.EAST : Direction.WEST;
				s.rest(side * 3, 2, z, Scenery.steps(Blocks.DARK_OAK_STAIRS, in));
				s.rest(side * 2, 3, z, Scenery.steps(Blocks.DARK_OAK_STAIRS, in));
				s.rest(side, 4, z, Scenery.steps(Blocks.DARK_OAK_STAIRS, in));
			}
			s.rest(side, 3, gate, Scenery.along(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
		}
		for (int z = gate - 1; z <= gate + 1; z++) s.rest(0, 5, z, Blocks.DARK_OAK_SLAB);
		s.rest(0, 3, gate, Scenery.along(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
		s.rest(0, 2, gate, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		deadTree(-17, -7);
		for (int[] at : new int[][] {{-3, 17}, {3, 24}, {-8, 13}}) {
			s.rest(at[0], 0, at[1], Blocks.COBBLESTONE_WALL);
			s.rest(at[0], 1, at[1], Blocks.SPRUCE_FENCE);
			s.rest(at[0], 2, at[1], Blocks.LANTERN);
		}
		// What grows where nobody mows.
		boolean snow = s.ground.cover() == Ground.Cover.SNOW;
		for (int x = -22; x <= 14; x++) for (int z = -17; z <= 21; z++) {
			if (!inYard(x, z, 1.5) || Math.abs(x) < 11 && z > CHEVET - 2 && z < TOWER + 2 || Math.abs(x) < 3 && z > 0 || s.resting(x, 0, z) != null) continue;
			double roll = grain.at(x, 75, z);
			if (roll < 0.05) s.soil(x, z, Blocks.PODZOL, Blocks.DIRT);
			else if (!snow && roll < 0.2) s.rest(x, 0, z, roll < 0.14 ? Blocks.SHORT_GRASS : roll < 0.18 ? Blocks.FERN : Blocks.LILY_OF_THE_VALLEY);
		}
	}

	/** Bare, crooked, and older than the church. */
	private void deadTree(int x, int z) {
		int base = s.feet(x, z);
		BlockState wood = Blocks.DARK_OAK_WOOD.defaultBlockState();
		for (int y = -1; y < 2; y++) for (int i = 0; i <= 1; i++) for (int j = 0; j <= 1; j++) if (y < 1 || i + j < 2) s.put(x + i, base + y, z + j, wood);
		for (int[] root : new int[][] {{-1, 0}, {2, 1}, {1, -1}, {0, 2}}) s.put(x + root[0], base, z + root[1], wood);
		for (int y = 2; y < 6; y++) s.put(x, base + y, z, wood);
		branch(x, base + 6, z, 0.35, 1, -0.25, 5, 0);
		branch(x, base + 5, z, -1, 0.45, 0.35, 6, 1);
		branch(x, base + 4, z, 0.75, 0.5, 0.85, 6, 2);
		branch(x, base + 6, z, 0.35, 0.7, -1, 5, 3);
		branch(x, base + 3, z, 1, 0.3, -0.4, 4, 4);
	}

	private void branch(double x, double y, double z, double dx, double dy, double dz, int length, int which) {
		int px = (int) x, py = (int) y, pz = (int) z;
		for (int i = 0; i < length; i++) {
			x += dx + (grain.at(which, 76, i) - 0.5) * 0.6;
			y += dy;
			z += dz + (grain.at(which, 77, i) - 0.5) * 0.6;
			int nx = (int) Math.round(x), ny = (int) Math.round(y), nz = (int) Math.round(z);
			boolean tip = i == length - 1;
			// One step after the other, never by a corner only.
			while (px != nx || py != ny || pz != nz) {
				Direction.Axis axis = px != nx ? Direction.Axis.X : pz != nz ? Direction.Axis.Z : Direction.Axis.Y;
				if (px != nx) px += Integer.signum(nx - px);
				else if (pz != nz) pz += Integer.signum(nz - pz);
				else py += Integer.signum(ny - py);
				s.put(px, py, pz, tip ? Blocks.DARK_OAK_FENCE.defaultBlockState() : Scenery.along(Blocks.DARK_OAK_WOOD, axis));
			}
		}
	}

	private void graves() {
		for (int row = 0; row < 7; row++) for (int i = 0; i < 4; i++) {
			int which = row * 4 + i;
			int x = -19 + i * 3 + (int) (grain.at(which, 81) * 2), z = -11 + row * 4 + (int) (grain.at(which, 82) * 2);
			if (grain.at(which, 83) < 0.16 || !inYard(x, z, 2) || !inYard(x, z + 2, 2) || Math.abs(x + 16.5) < 3 && Math.abs(z + 6.5) < 4) continue;
			grave(x, z, (int) (grain.at(which, 84) * 6), which);
		}
		for (int i = 0; i < 3; i++) grave(9 + i * 2, 9 + (i & 1), 1 + i, 60 + i);
		// The oldest of them all, by the gate.
		s.rest(5, 0, 18, Blocks.DEEPSLATE);
		s.rest(5, 1, 18, Blocks.CHISELED_DEEPSLATE);
		s.rest(5, 2, 18, Scenery.steps(Blocks.COBBLED_DEEPSLATE_STAIRS, Direction.EAST));
	}

	private void grave(int x, int z, int shape, int which) {
		boolean moss = grain.at(which, 85) < 0.4;
		switch (shape) {
			case 0 -> {
				s.rest(x, 0, z, moss ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
				s.rest(x, 1, z, Blocks.STONE_BRICK_SLAB);
			}
			case 1 -> { // a cross
				s.rest(x, 0, z, Blocks.COBBLESTONE_WALL);
				s.rest(x, 1, z, Blocks.STONE_BRICK_WALL);
				s.rest(x, 2, z, Blocks.STONE_BRICK_WALL);
				s.rest(x - 1, 1, z, Blocks.STONE_BRICK_WALL);
				s.rest(x + 1, 1, z, Blocks.STONE_BRICK_WALL);
			}
			case 2 -> s.rest(x, 0, z, Scenery.steps(moss ? Blocks.MOSSY_COBBLESTONE_STAIRS : Blocks.COBBLESTONE_STAIRS, Direction.NORTH));
			case 3 -> {
				s.rest(x, 0, z, Blocks.POLISHED_ANDESITE);
				s.rest(x, 1, z, moss ? Blocks.MOSSY_STONE_BRICK_WALL : Blocks.ANDESITE_WALL);
			}
			case 4 -> { // of wood
				s.rest(x, 0, z, Blocks.SPRUCE_FENCE);
				s.rest(x, 1, z, Blocks.SPRUCE_FENCE);
			}
			default -> {
				s.rest(x, 0, z, moss ? Blocks.MOSSY_COBBLESTONE : Blocks.TUFF);
				s.rest(x, 1, z, Blocks.TUFF_WALL);
			}
		}
		for (int i = 1; i <= 2; i++) {
			s.soil(x, z + i, grain.at(which, 86) < 0.5 ? Blocks.PODZOL : Blocks.COARSE_DIRT, Blocks.DIRT);
			if (shape == 3) s.rest(x, 0, z + i, Blocks.ANDESITE_SLAB);
			else s.rest(x, 0, z + i, i == 2 && grain.at(which, 87) < 0.3 ? Blocks.LILY_OF_THE_VALLEY : Blocks.AIR);
		}
	}

	// ------------------------------------------------------------------------------------------------ the church

	private static final BlockState POST = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();

	private void nave() {
		// A plinth all along, the floor, and the walls of the aisles.
		stone(-AISLE - 1, -2, BACK - 1, AISLE + 1, -1, FRONT + 1);
		for (int x = -AISLE; x <= AISLE; x++) for (int z = BACK; z <= FRONT; z++) {
			boolean side = Math.abs(x) == AISLE, end = z == BACK || z == FRONT;
			s.put(x, 0, z, side || end ? stone(x, 0, z) : floor(x, z));
			s.air(x, NAVE, z, x, 18, z);
			if (!side && !end) continue;
			boolean pier = side && Math.floorMod(z - BACK, 4) == 0;
			int top = side ? 3 : Math.abs(x) > HIGH ? 9 - Math.abs(x) : 0;
			for (int y = NAVE; y <= top; y++) s.put(x, y, z, stone(x, y, z));
			if (side && Math.floorMod(z - BACK, 4) == 2) for (int y = 2; y <= 3; y++) s.put(x, y, z, grain.at(x, 91, z) < 0.3 ? Blocks.AIR : Blocks.STAINED_GLASS_PANE.pick(grain.at(x, 92, z) < 0.5 ? DyeColor.BLUE : DyeColor.LIGHT_BLUE));
			if (pier) {
				int out = x + Integer.signum(x);
				s.put(out, 0, z, stone(out, 0, z));
				s.put(out, 1, z, stone(out, 1, z));
				s.put(out, 2, z, Scenery.steps(Blocks.STONE_BRICK_STAIRS, x < 0 ? Direction.EAST : Direction.WEST));
			}
		}
		// The roofs of the aisles lean against the high nave.
		for (int z = BACK - 1; z <= FRONT + 1; z++) for (int side = -1; side <= 1; side += 2) for (int i = 0; i <= 3; i++) {
			int x = side * (AISLE + 1 - i), y = 4 + i;
			roofed(x, y, z, shingle(x, y, z, side < 0 ? Direction.EAST : Direction.WEST));
			if (i > 0 && !hole(x, z) && z > BACK && z < FRONT) s.put(x, y - 1, z, Scenery.stepsUpsideDown(Blocks.SPRUCE_STAIRS, side < 0 ? Direction.WEST : Direction.EAST));
		}
		// The timber stands on stones, from the floor to the high roof.
		for (int z = BACK; z <= FRONT; z++) for (int side = -1; side <= 1; side += 2) {
			int x = side * HIGH;
			boolean post = Math.floorMod(z - FRONT, 3) == 1 || z == BACK || z == FRONT;
			if (post) {
				s.put(x, NAVE, z, Blocks.CHISELED_STONE_BRICKS);
				for (int y = NAVE + 1; y <= 11; y++) s.put(x, y, z, POST);
			}
			s.put(x, 7, z, Scenery.along(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z));
			for (int y = 8; y <= 11 && !post; y++) s.put(x, y, z, y == 11 ? Scenery.along(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z) : (y == 9 || y == 10) && Math.floorMod(z - FRONT, 3) == 2 ? Blocks.GLASS_PANE.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState());
			// Braces under the beam, like the ribs of a ship.
			if (post && z > BACK && z < FRONT) for (int way = -1; way <= 1; way += 2) s.put(x, 6, z + way, Scenery.stepsUpsideDown(Blocks.SPRUCE_STAIRS, way < 0 ? Direction.SOUTH : Direction.NORTH));
		}
		for (int z = BACK; z <= FRONT; z++) {
			if (Math.floorMod(z - FRONT, 3) == 1 && z > BACK && z < FRONT) for (int x = -2; x <= 2; x++) s.put(x, 10, z, Math.abs(x) == 2 ? Scenery.stepsUpsideDown(Blocks.SPRUCE_STAIRS, x < 0 ? Direction.WEST : Direction.EAST) : Scenery.along(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
		}
		high(BACK, FRONT, HIGH, 11);
		gable(FRONT, 1, HIGH, 11, NAVE);
		gable(BACK, -1, HIGH, 11, 9);
		// Between the nave and the choir, only an arch.
		for (int x = -HIGH + 1; x < HIGH; x++) for (int y = CHOIR; y <= 8; y++) s.put(x, y, BACK, y == 8 || y == 7 && Math.abs(x) == 2 ? Blocks.SPRUCE_PLANKS : Blocks.AIR);
		ridgeTurret(2);
	}

	private Block floor(int x, int z) {
		double worn = grain.patch(x, z + 20, 3);
		return worn > 0.72 ? Blocks.CRACKED_STONE_BRICKS : worn < 0.25 ? Blocks.COBBLESTONE : (x + z & 1) == 0 ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE;
	}

	/** Twice as steep as stairs: two blocks up for each one in. */
	private void high(int z0, int z1, int half, int eaves) {
		for (int z = z0 - 1; z <= z1 + 1; z++) {
			for (int side = -1; side <= 1; side += 2) {
				Direction in = side < 0 ? Direction.EAST : Direction.WEST;
				roofed(side * (half + 1), eaves, z, shingle(side * (half + 1), eaves, z, in));
				for (int i = 0; i < half; i++) {
					int x = side * (half - i), y = eaves + 1 + i * 2;
					roofed(x, y, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
					roofed(x, y + 1, z, shingle(x, y + 1, z, in));
				}
			}
			// What sticks out over the gables hangs from it.
			if (!hole(0, z) || z <= z0 || z >= z1) {
				s.put(0, eaves + 1 + half * 2, z, Blocks.DARK_OAK_PLANKS);
				s.put(0, eaves + 2 + half * 2, z, Blocks.DARK_OAK_SLAB);
			}
		}
	}

	/** Upright boards under the slope, and a dragon at the end of the ridge. */
	private void gable(int z, int out, int half, int eaves, int from) {
		for (int x = -half; x <= half; x++) for (int y = from; y <= eaves + (half - Math.abs(x)) * 2 + 1; y++) {
			if (y > eaves || Math.abs(x) < half) s.put(x, y, z, y < 4 ? stone(x, y, z).defaultBlockState() : Math.abs(x) % 2 == 1 ? Scenery.along(Blocks.SPRUCE_LOG, Direction.Axis.Y) : Blocks.SPRUCE_PLANKS.defaultBlockState());
		}
		for (int y = eaves + 1; y <= eaves + 3; y++) s.put(0, y, z, Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE));
		// Over the tower that stands there, the one in front has less room.
		int top = eaves + half * 2 + 1, far = out > 0 ? 1 : 2;
		Direction way = out > 0 ? Direction.NORTH : Direction.SOUTH;
		s.put(0, top, z + out * far, Scenery.stepsUpsideDown(Blocks.DARK_OAK_STAIRS, way));
		s.put(0, top + 1, z + out * far, Blocks.DARK_OAK_PLANKS);
		s.put(0, top + 2, z + out * far, Scenery.steps(Blocks.DARK_OAK_STAIRS, way));
		s.put(0, top + 2, z + out * (far + 1), Scenery.stepsUpsideDown(Blocks.DARK_OAK_STAIRS, way));
	}

	private void ridgeTurret(int z) {
		int y0 = 18;
		for (int x = -1; x <= 1; x++) for (int dz = -1; dz <= 1; dz++) {
			boolean corner = x != 0 && dz != 0;
			for (int y = y0 - 2; y <= y0 + 2; y++) s.put(x, y, z + dz, corner ? POST : x == 0 && dz == 0 ? Blocks.AIR.defaultBlockState() : y == y0 + 1 ? Blocks.SPRUCE_FENCE.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState());
		}
		for (int i = 0; i <= 2; i++) for (int x = -2 + i; x <= 2 - i; x++) for (int dz = -2 + i; dz <= 2 - i; dz++) {
			if (Math.max(Math.abs(x), Math.abs(dz)) != 2 - i) continue;
			int y = y0 + 3 + i * 2 - (i > 0 ? 1 : 0);
			Direction in = Math.abs(x) >= Math.abs(dz) ? x < 0 ? Direction.EAST : Direction.WEST : dz < 0 ? Direction.SOUTH : Direction.NORTH;
			if (i == 2) for (int up = y; up <= y + 2; up++) s.put(0, up, z, Blocks.DARK_OAK_PLANKS);
			else {
				if (i == 1) s.put(x, y, z + dz, Blocks.DARK_OAK_PLANKS);
				s.put(x, y + i, z + dz, Scenery.steps(Blocks.DARK_OAK_STAIRS, in));
			}
		}
		for (int y = y0 + 9; y <= y0 + 10; y++) s.put(0, y, z, Blocks.DARK_OAK_FENCE);
		s.put(0, y0 + 11, z, Blocks.LIGHTNING_ROD.waxed().oxidized());
	}

	private void choir() {
		int half = 4;
		stone(-half - 1, -2, CHEVET - 1, half + 1, -1, BACK);
		for (int x = -half; x <= half; x++) for (int z = CHEVET; z < BACK; z++) {
			boolean wall = Math.abs(x) == half || z == CHEVET;
			s.put(x, 0, z, stone(x, 0, z));
			s.put(x, 1, z, wall ? stone(x, 1, z) : floor(x, z));
			s.air(x, CHOIR, z, x, 13, z);
			if (!wall) continue;
			for (int y = CHOIR; y <= 7; y++) s.put(x, y, z, y < 5 ? stone(x, y, z).defaultBlockState() : (Math.abs(x) == half ? Math.floorMod(z, 3) == 0 : Math.abs(x) % 2 == 0) || z == CHEVET && Math.abs(x) == half ? POST : Blocks.SPRUCE_PLANKS.defaultBlockState());
			if (z == CHEVET && Math.abs(x) <= 1) for (int y = 4; y <= (x == 0 ? 7 : 6); y++) s.put(x, y, z, Blocks.STAINED_GLASS_PANE.pick(x == 0 ? DyeColor.LIGHT_BLUE : DyeColor.BLUE));
			if (Math.abs(x) == half && (z == -7 || z == -8 && x < 0)) for (int y = 4; y <= 5; y++) if (x < 0) s.put(x, y, z, Blocks.STAINED_GLASS_PANE.pick(DyeColor.BLUE));
		}
		// Lower than the nave, and as steep.
		for (int z = CHEVET - 1; z < BACK; z++) for (int side = -1; side <= 1; side += 2) {
			Direction in = side < 0 ? Direction.EAST : Direction.WEST;
			roofed(side * 5, 7, z, shingle(side * 5, 7, z, in));
			roofed(side * 4, 8, z, shingle(side * 4, 8, z, in));
			roofed(side * 3, 9, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
			roofed(side * 3, 10, z, shingle(side * 3, 10, z, in));
			roofed(side * 2, 11, z, shingle(side * 2, 11, z, in));
			roofed(side, 12, z, shingle(side, 12, z, in));
			if (!hole(0, z) || z <= CHEVET) s.put(0, 13, z, Blocks.DARK_OAK_SLAB);
			if (z == CHEVET) for (int x = 0; x <= 3; x++) for (int y = 8; y <= 12 - x; y++) s.put(side * x, y, z, x % 2 == 1 ? Scenery.along(Blocks.SPRUCE_LOG, Direction.Axis.Y) : Blocks.SPRUCE_PLANKS.defaultBlockState());
		}
		s.put(0, 13, CHEVET - 2, Scenery.stepsUpsideDown(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
		s.put(0, 14, CHEVET - 2, Scenery.steps(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
		// Up to it, all across the arch.
		for (int x = -HIGH + 1; x < HIGH; x++) s.put(x, 1, BACK, Scenery.steps(Blocks.STONE_BRICK_STAIRS, Direction.NORTH));
	}

	/** Where the keeper lives: a bed, a stove, a table, against the choir. */
	private void sacristy() {
		int x0 = 4, x1 = 9, z0 = -10, z1 = -5;
		stone(x0, -2, z0 - 1, x1 + 1, -1, z1);
		for (int x = x0 + 1; x <= x1; x++) for (int z = z0; z <= z1; z++) {
			boolean wall = x == x1 || z == z0 || z == z1;
			s.put(x, 0, z, stone(x, 0, z));
			s.put(x, 1, z, wall ? stone(x, 1, z) : Blocks.SPRUCE_PLANKS);
			s.air(x, 2, z, x, 7, z);
			int top = x == x1 ? 4 : 4 + Math.min(2, x1 - x);
			if (wall) for (int y = 2; y <= top; y++) s.put(x, y, z, y == 2 ? stone(x, y, z).defaultBlockState() : x == x1 && (z == z0 || z == z1) ? POST : Blocks.SPRUCE_PLANKS.defaultBlockState());
		}
		for (int z = z0 - 1; z <= z1 + 1; z++) for (int i = 0; i <= 4; i++) {
			if (z == z1 + 1 && i > 3) continue;
			int x = x1 + 1 - i, y = 4 + Math.min(i, 3);
			s.put(x, y, z, i > 3 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : shingle(x, y, z, Direction.WEST));
		}
		s.put(x0, 2, -8, Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST));
		s.put(x0, 3, -8, Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		s.put(x1, 3, -8, Blocks.GLASS_PANE);
		s.put(x1, 3, -7, Blocks.GLASS_PANE);
		s.put(7, 3, z1, Blocks.GLASS_PANE);
		s.put(8, 2, -9, Blocks.BED.pick(DyeColor.GRAY).defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
		s.put(8, 2, -8, Blocks.BED.pick(DyeColor.GRAY).defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH));
		s.put(6, 2, -9, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.SOUTH));
		s.put(5, 2, -9, Blocks.SMOKER.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.SOUTH));
		s.put(5, 2, -6, Blocks.BOOKSHELF);
		s.put(6, 2, -6, Scenery.upper(Blocks.SPRUCE_SLAB));
		s.put(6, 3, -6, candles(2, true));
		s.put(7, 2, -6, Scenery.steps(Blocks.SPRUCE_STAIRS, Direction.EAST));
		s.put(8, 2, -6, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		s.then(8, 2, -6, Touches.loot("tonsberg_sacristy"));
		// The chimney, and the smoke of a fire that never burns anything.
		stone(6, 3, z0 - 1, 6, 9, z0 - 1);
		stone(6, 0, z0 - 1, 6, 2, z0 - 1);
		s.put(6, 9, z0 - 1, Blocks.CAMPFIRE);
		for (Direction way : Direction.Plane.HORIZONTAL) s.put(6 + way.getStepX(), 9, z0 - 1 + way.getStepZ(), trap(way));
	}

	private static BlockState trap(Direction out) {
		return Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, out).setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true);
	}

	private static BlockState candles(int count, boolean lit) {
		return Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, count).setValue(CandleBlock.LIT, lit);
	}

	private void tower() {
		if (kind == Kind.KEPT) belfry();
		else fallenTower();
		// The door, all in stone.
		int z1 = TOWER;
		for (int x = -1; x <= 1; x++) for (int y = NAVE; y <= (x == 0 ? 4 : 3); y++) {
			s.put(x, y, z1, Blocks.AIR);
			s.put(x, y, FRONT, Blocks.AIR);
		}
		for (int side = -1; side <= 1; side += 2) for (int z : new int[] {z1, FRONT}) s.put(side, 4, z, Scenery.stepsUpsideDown(Blocks.STONE_BRICK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST));
		for (int x = -2; x <= 2; x++) s.put(x, 0, z1 + 1, Math.abs(x) == 2 ? Blocks.STONE_BRICKS.defaultBlockState() : Scenery.steps(Blocks.STONE_BRICK_STAIRS, Direction.NORTH));
	}

	/** Where the bell hangs in the tower that stands, and in the one that fell. */
	private static final BlockPos BELL = new BlockPos(0, 20, 11), LOW_BELL = new BlockPos(-1, 14, 11);

	/** The whole of it: stone up to the ridge of the nave, then timber around the bell, then a spire one sees from afar. */
	private void belfry() {
		int half = 3, z0 = FRONT + 1, z1 = TOWER, mid = BELL.getZ(), stone = 16, eaves = 22;
		stone(-half - 1, -2, z0, half + 1, -1, z1 + 1);
		for (int x = -half; x <= half; x++) for (int z = z0; z <= z1; z++) {
			boolean corner = Math.abs(x) == half && (z == z0 || z == z1);
			s.put(x, 0, z, Math.abs(x) == half || z == z1 ? stone(x, 0, z) : floor(x, z));
			s.air(x, NAVE, z, x, 36, z);
			for (int y = NAVE; y <= stone; y++) {
				if (Math.abs(x) < half && z != z1 && (z != z0 || y < 6)) continue;
				boolean slit = z != z0 && (y == 7 || y == 8 || y == 13 || y == 14) && (x == 0 || z == mid && Math.abs(x) == half);
				if (slit) s.put(x, y, z, Blocks.STAINED_GLASS_PANE.pick(y < 10 ? DyeColor.LIGHT_BLUE : DyeColor.BLUE));
				else s.put(x, y, z, corner ? y % 3 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS : y % 5 == 0 ? Blocks.CHISELED_STONE_BRICKS : stone(x, y, z));
			}
			if (Math.abs(x) < half && z > z0 && z < z1) for (int y : new int[] {5, 10, stone}) s.put(x, y, z, Blocks.SPRUCE_PLANKS);
		}
		// Two ladders: one to the ringers' floor, one to the bell.
		for (int y = NAVE; y <= 10; y++) s.put(-2, y, mid + 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
		for (int y = 11; y <= stone; y++) s.put(1, y, z0 + 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
		// Shingles where the stone ends, under the timber.
		for (int x = -half; x <= half; x++) for (int z = z0; z <= z1 + 1; z++) {
			if (Math.abs(x) < half && z <= z1) continue;
			s.put(x, stone + 1, z, shingle(x, stone + 1, z, z > z1 ? Direction.NORTH : x < 0 ? Direction.EAST : Direction.WEST));
		}
		for (int x = -2; x <= 2; x++) for (int z = z0; z <= z1; z++) {
			boolean corner = Math.abs(x) == 2 && (z == z0 || z == z1);
			if (Math.abs(x) < 2 && z > z0 && z < z1) continue;
			for (int y = stone + 1; y < eaves; y++) {
				if (corner) s.put(x, y, z, POST);
				else if (y == stone + 1) s.put(x, y, z, Blocks.SPRUCE_PLANKS);
				else if (y == stone + 2) s.put(x, y, z, Blocks.SPRUCE_FENCE);
				else if (y == eaves - 1) s.put(x, y, z, Scenery.along(Blocks.STRIPPED_SPRUCE_LOG, Math.abs(x) == 2 ? Direction.Axis.Z : Direction.Axis.X));
				else if (y == eaves - 2 && (Math.abs(x) == 1 || z == mid - 1 || z == mid + 1)) s.put(x, y, z, Scenery.stepsUpsideDown(Blocks.SPRUCE_STAIRS, Math.abs(x) == 1 ? x < 0 ? Direction.WEST : Direction.EAST : z < mid ? Direction.NORTH : Direction.SOUTH));
			}
		}
		for (int x = -1; x <= 1; x++) s.put(x, BELL.getY() + 1, mid, Scenery.along(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
		bell(BELL);
		// What the keeper pulls, from the porch.
		for (int y = 3; y <= BELL.getY(); y++) s.put(1, y, mid, Blocks.IRON_CHAIN);
		// Steeper and steeper, its corners cut before each step in.
		int[][] rows = {{3, 1}, {2, 0}, {2, 1}, {2, 2}, {1, 0}, {1, 0}, {1, 1}, {1, 2}, {1, 3}, {0, 0}, {0, 0}, {0, 0}};
		for (int i = 0; i < rows.length; i++) for (int wide = rows[i][0], x = -wide; x <= wide; x++) for (int z = -wide; z <= wide; z++) {
			boolean corner = wide > 0 && Math.abs(x) == wide && Math.abs(z) == wide;
			if (Math.max(Math.abs(x), Math.abs(z)) != wide || corner && rows[i][1] > 1) continue;
			Direction in = Math.abs(x) >= Math.abs(z) ? x < 0 ? Direction.EAST : Direction.WEST : z < 0 ? Direction.SOUTH : Direction.NORTH;
			boolean steps = wide > 0 && (rows[i][1] == 1 && (wide == 3 || corner) || i + 1 < rows.length && rows[i + 1][0] < wide && wide < 3);
			s.put(x, eaves + i, mid + z, steps ? shingle(x, eaves + i, mid + z, in) : Blocks.DARK_OAK_PLANKS.defaultBlockState());
		}
		int top = eaves + rows.length;
		s.put(0, top, mid, Blocks.DARK_OAK_FENCE);
		s.put(0, top + 1, mid, Blocks.LIGHTNING_ROD.waxed().oxidized());
	}

	private void bell(BlockPos at) {
		s.put(at.getX(), at.getY(), at.getZ(), Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING).setValue(BellBlock.FACING, Direction.NORTH));
	}

	/** It fell towards the east, and its top lies there. */
	private void fallenTower() {
		int half = 3, z0 = FRONT + 1, z1 = TOWER, whole = 17;
		stone(-half - 1, -2, z0, half + 1, -1, z1 + 1);
		for (int x = -half; x <= half; x++) for (int z = z0; z <= z1; z++) {
			boolean wall = Math.abs(x) == half || z == z1 || z == z0 && false, corner = Math.abs(x) == half && (z == z0 || z == z1);
			s.put(x, 0, z, wall ? stone(x, 0, z) : floor(x, z));
			double left = whole - Math.max(0, (x + 2.5 - (z - z0) * 0.45) * 2.1) - grain.at(x, 101, z) * 1.6 - grain.patch(x, z, 2) * 1.5;
			int top = Math.min(whole, Math.max(5, (int) Math.round(left)));
			s.air(x, NAVE, z, x, whole, z);
			for (int y = NAVE; y <= top; y++) {
				if (!wall) continue;
				boolean belfry = y >= 12 && y <= 14 && !corner && (Math.abs(x) <= 1 || z == z0 + 2 || z == z0 + 3 && Math.abs(x) == half);
				boolean slit = y >= 7 && y <= 8 && (x == 0 || z == z0 + 2 && Math.abs(x) == half);
				if (belfry || slit) continue;
				s.put(x, y, z, y % 5 == 0 && !corner ? Blocks.CHISELED_STONE_BRICKS : stone(x, y, z));
			}
			if (wall && top < whole && top > 5 && s.get(x, top, z) != null && !s.get(x, top, z).isAir() && grain.at(x, 102, z) < 0.5) s.put(x, top + 1, z, Blocks.COBBLESTONE_SLAB);
			// Floors of the bell ringer, as far as walls carry them.
			if (!wall && left > 13) s.put(x, 10, z, Blocks.SPRUCE_PLANKS);
			if (!wall) s.put(x, 5, z, grain.at(x, 103, z) < kind.worn ? Blocks.AIR : Blocks.SPRUCE_PLANKS);
		}
		// The bell still hangs from what is left of its beam, in the corner that stands.
		s.put(-2, 15, z0 + 2, Scenery.along(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
		s.put(-1, 15, z0 + 2, Scenery.along(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
		s.put(-3, 15, z0 + 2, stone(-3, 15, z0 + 2));
		bell(LOW_BELL);
		for (int y = NAVE; y <= 9; y++) s.put(-2, y, z0 + 3, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
		s.put(-2, 5, z0 + 3, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
		s.put(-2, 10, z0 + 3, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
		// Its stones, and its roof that slid off in one piece.
		Sketch.disc(6, z1 - 1, 3.6, (x, z) -> {
			if (x <= half) return;
			double away = Math.hypot(x - 5, z - z1 + 1);
			int high = (int) Math.round(3.4 - away * 0.85 + grain.at(x, 104, z));
			for (int y = 0; y < high; y++) s.rest(x, y, z, stone(x, y, z));
			if (high > 0 && grain.at(x, 105, z) < 0.4) s.rest(x, high, z, grain.at(x, 106, z) < 0.5 ? Blocks.COBBLESTONE_SLAB : Blocks.STONE_BRICK_SLAB);
		});
		cap(11, z1 + 2);
		for (int i = 0; i < 9; i++) {
			int x = 5 + (int) (grain.at(i, 108) * 9), z = 6 + (int) (grain.at(i, 109) * 13);
			if (s.resting(x, 0, z) == null && x > AISLE + 1) s.rest(x, 0, z, grain.at(i, 110) < 0.5 ? Blocks.COBBLESTONE : Blocks.STONE_BRICK_SLAB);
		}
	}

	/** The pointed roof of the tower, where it came to rest: askew, one side in the ground. */
	private void cap(int x0, int z0) {
		int base = s.feet(x0, z0) - 1;
		for (int i = 0; i <= 3; i++) for (int x = -3 + i; x <= 3 - i; x++) for (int z = -3 + i; z <= 3 - i; z++) {
			int px = x0 + x + i / 2, pz = z0 + z, y = base + i * 2 + (x > 1 ? -1 : 0);
			boolean skin = Math.max(Math.abs(x), Math.abs(z)) == 3 - i;
			if (!skin || i == 0 && x < -1 && z < 1 || i == 1 && x == -2 && z < 0) continue;
			Direction in = Math.abs(x) >= Math.abs(z) ? x < 0 ? Direction.EAST : Direction.WEST : z < 0 ? Direction.SOUTH : Direction.NORTH;
			s.put(px, y, pz, Blocks.DARK_OAK_PLANKS);
			s.put(px, y + 1, pz, i == 3 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : shingle(px, y + 1, pz, in));
		}
		s.put(x0 + 2, base + 8, z0, Blocks.DARK_OAK_FENCE);
		s.put(x0 + 1, base + 8, z0, Blocks.DARK_OAK_FENCE);
	}

	private static BlockState hanging() {
		return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
	}

	private void inside() {
		for (int z = -1; z <= 5; z += 2) for (int side = -1; side <= 1; side += 2) {
			if (grain.at(z, 111, side) < kind.worn) continue;
			for (int x = 1; x <= 2; x++) s.put(side * x, NAVE, z, Scenery.steps(Blocks.SPRUCE_STAIRS, Direction.SOUTH));
		}
		for (int z = -3; z <= 7; z++) if (grain.at(0, 112, z) > kind.worn) s.put(0, NAVE, z, Blocks.CARPET.pick(DyeColor.RED));
		// The gallery, over the door: a rail, the register of the parish, the pipes of an organ.
		for (int x = -HIGH + 1; x < HIGH; x++) for (int z = 5; z < FRONT; z++) {
			s.put(x, 5, z, z == 5 ? Scenery.along(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X) : Blocks.SPRUCE_PLANKS.defaultBlockState());
			if (z == 5) s.put(x, 6, z, Blocks.SPRUCE_FENCE);
		}
		for (int y = NAVE; y <= 5; y++) s.put(2, y, 7, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
		for (int x = -2; x <= 0; x++) for (int y = 6; y <= 8 - Math.abs(x + 1); y++) s.put(x, y, 7, y == 6 ? Blocks.NOTE_BLOCK : Blocks.LIGHTNING_ROD.waxed().exposed());
		s.put(-2, 6, 6, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.EAST).setValue(LecternBlock.HAS_BOOK, true));
		s.then(-2, 6, 6, Touches.book("parish", "Tønsberg", 4));
		// Lamps from the beams.
		for (int z : new int[] {0, 3}) {
			int beam = Math.floorMod(z - FRONT, 3) == 1 ? z : z == 0 ? -1 + 0 : z;
			s.put(0, 9, beam, Blocks.IRON_CHAIN);
			s.put(0, 8, beam, Blocks.IRON_CHAIN);
			s.put(0, 7, beam, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
		// And in the aisles, seen from outside through the windows. Fewer burn when nobody looks after them.
		for (int side = -1; side <= 1; side += 2) for (int z = -2; z <= 6; z += 4) {
			if (kind != Kind.KEPT && grain.at(side, 114, z) < 0.4) continue;
			for (int y = 6; y >= 3; y--) if (!s.get(side * 5, y, z).isAir()) {
				if (y > 3) s.put(side * 5, y - 1, z, hanging());
				break;
			}
		}
		s.put(0, 4, TOWER - 2, hanging());
		// The tomb of the last guardian, candles around it, and an altar that nobody uses.
		for (int z = -8; z <= -6; z++) {
			s.put(0, CHOIR, z, Blocks.CHISELED_STONE_BRICKS);
			s.put(0, CHOIR + 1, z, z == -8 ? Scenery.steps(Blocks.SMOOTH_QUARTZ_STAIRS, Direction.NORTH) : Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
			for (int side = -1; side <= 1; side += 2) s.put(side, CHOIR, z, z == -7 ? Blocks.STONE_BRICK_SLAB.defaultBlockState() : candles(1 + (int) (grain.at(side, 113, z) * 4), kind != Kind.OVERGROWN));
		}
		s.put(-2, CHOIR, -9, candles(4, true));
		s.put(2, CHOIR, -9, candles(3, true));
		for (int x = -1; x <= 1; x++) s.put(x, CHOIR, -9, x == 0 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE);
		s.put(-3, CHOIR, -9, Blocks.COBWEB);
		// Light comes up through it from below: nobody lit a lamp there.
		for (int x = -1; x <= 1; x++) {
			s.air(x, -1, -5, x, 0, -5);
			s.put(x, 1, -5, Blocks.COPPER_GRATE.waxed().oxidized());
		}
	}

	// ------------------------------------------------------------------------------------------------ under it

	private Block deep(int x, int y, int z) {
		double roll = grain.at(x, y, z);
		return grain.patch(x + y, z - y, 3) > 0.62 ? roll < 0.5 ? Blocks.MOSSY_STONE_BRICKS : Blocks.MOSSY_COBBLESTONE : roll < 0.2 ? Blocks.CRACKED_STONE_BRICKS : roll < 0.4 ? Blocks.TUFF_BRICKS : Blocks.STONE_BRICKS;
	}

	private void crypt(BlockState tesseract, IntFunction<BlockState> fresco) {
		int half = 5, z0 = FRESCO + 1, z1 = -1, top = CRYPT + 4;
		for (int x = -half - 1; x <= half + 1; x++) for (int z = z0 - 3; z <= z1 + 1; z++) for (int y = CRYPT - 1; y <= top + 1; y++) {
			boolean in = Math.abs(x) <= half && z >= z0 && z <= z1 && y >= CRYPT && y <= top;
			if (y == top + 1 && s.get(x, y, z) != null) continue;
			s.put(x, y, z, in ? Blocks.AIR : y == CRYPT - 1 && Math.abs(x) <= half ? crossing(x, z) : deep(x, y, z));
		}
		// Pillars, and vaults that spring from them.
		for (int x = -3; x <= 3; x += 6) for (int z = -6; z <= -2; z += 4) {
			for (int y = CRYPT; y <= top; y++) s.put(x, y, z, y == CRYPT || y == top ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState());
			for (Direction way : Direction.Plane.HORIZONTAL) s.put(x + way.getStepX(), top, z + way.getStepZ(), Scenery.stepsUpsideDown(Blocks.STONE_BRICK_STAIRS, way.getOpposite()));
		}
		for (int z = z0; z <= z1; z++) for (int side = -1; side <= 1; side += 2) if (s.get(side * half, top, z).isAir()) s.put(side * half, top, z, Scenery.stepsUpsideDown(Blocks.STONE_BRICK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST));
		// Those who kept it before, in the walls.
		for (int side = -1; side <= 1; side += 2) for (int z = -7; z <= -2; z += 3) {
			if (side < 0 && z > -3) continue;
			for (int i = 0; i < 2; i++) {
				s.put(side * (half + 1), CRYPT + 1, z + i, Blocks.AIR);
				s.put(side * (half + 1), CRYPT, z + i, Blocks.POLISHED_ANDESITE);
				s.put(side * (half + 2), CRYPT + 1, z + i, deep(side * (half + 2), CRYPT + 1, z + i));
			}
			s.put(side * (half + 1), CRYPT + 1, z, Blocks.SKELETON_SKULL.defaultBlockState().setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, side < 0 ? 12 : 4));
			s.put(side * (half + 1), CRYPT + 1, z + 1, Blocks.BONE_BLOCK.defaultBlockState());
			s.put(side * half, CRYPT, z + 1, candles(1 + (int) (grain.at(side, 121, z) * 3), true));
		}
		for (int x = -4; x <= 4; x += 8) s.put(x, CRYPT, z0, Blocks.SOUL_LANTERN);
		s.put(4, CRYPT, z1, Blocks.COBWEB);
		// The wall. What it hides is right behind its middle.
		for (int x = -3; x <= 3; x++) for (int y = CRYPT; y <= top; y++) {
			boolean painted = Math.abs(x) <= 2 && y < top;
			s.put(x, y, FRESCO, painted ? fresco.apply((y - CRYPT) * 5 + x + 2) : Math.abs(x) == 3 ? Blocks.CHISELED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE_BRICKS.defaultBlockState());
		}
		// What nobody can carry away: how it opens.
		s.put(4, CRYPT + 2, z0, Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
		s.then(4, CRYPT + 2, z0, Touches.sign("serpent", DyeColor.LIGHT_BLUE, true));
		BlockPos at = tesseract();
		s.put(0, at.getY(), at.getZ(), tesseract);
		s.put(0, at.getY() + 1, at.getZ(), Blocks.AIR);
		s.put(0, at.getY() - 1, at.getZ(), Blocks.CHISELED_DEEPSLATE);
		// The stair, along the west aisle.
		for (int i = 0; i <= 6; i++) {
			int z = 6 - i, y = -i;
			for (int x = -AISLE; x <= -3; x++) {
				boolean step = x == -5 || x == -4;
				for (int up = y - 1; up <= Math.min(-1, y + 4); up++) if (!step || up == y - 1 || up == y + 4) if (!(z == z1 + 1 && up >= CRYPT && step)) s.put(x, up, z, deep(x, up, z));
				if (!step) continue;
				s.air(x, y + 1, z, x, Math.min(y + 3, i < 4 ? 3 : -1), z);
				s.put(x, y, z, Scenery.steps(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH));
			}
			if (i < 4) s.put(-3, NAVE, z, s.get(-3, NAVE, z) == null || s.get(-3, NAVE, z).isAir() ? Blocks.STONE_BRICK_WALL.defaultBlockState() : s.get(-3, NAVE, z));
		}
		for (int x = -5; x <= -4; x++) s.put(x, NAVE, 2, Blocks.STONE_BRICK_WALL);
	}

	private Block crossing(int x, int z) {
		return Math.abs(x) <= 1 ? (x + z & 1) == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.POLISHED_ANDESITE : deep(x, 0, z);
	}

	// ------------------------------------------------------------------------------------------------ what happened since

	/** Through the east wall, straight to the choir. */
	private void breach() {
		for (int z = -2; z <= 4; z++) for (int y = NAVE; y <= 5; y++) {
			if (Math.hypot(z - 1, (y - 1) * 0.9) < 3.1 + grain.at(6, y, z) * 0.9) {
				s.put(AISLE, y, z, Blocks.AIR);
				if (s.get(AISLE + 1, y, z) != null) s.put(AISLE + 1, y, z, Blocks.AIR);
			}
		}
		for (int i = 0; i < 26; i++) {
			int x = 4 + (int) (grain.at(i, 131) * 9), z = -3 + (int) (grain.at(i, 132) * 9);
			BlockState stone = (grain.at(i, 133) < 0.5 ? stone(x, 0, z) : Blocks.COBBLESTONE_SLAB).defaultBlockState();
			if (x > AISLE + 1) s.rest(x, 0, z, stone);
			else if (x < AISLE && s.get(x, NAVE, z).isAir()) s.put(x, NAVE, z, stone);
		}
		// The tracks of what they came with.
		for (int x = AISLE + 2; x < 30; x++) for (int side = -1; side <= 1; side += 2) for (int j = 0; j < 2; j++) {
			int z = 1 + side * 2 + (side > 0 ? j : -j) + (int) Math.round(Math.pow((x - 8) / 9.0, 2));
			if (grain.at(x, 134, z) < 1.15 - x * 0.03) {
				s.soil(x, z, grain.at(x, 135, z) < 0.6 ? Blocks.COARSE_DIRT : Blocks.PACKED_MUD, Blocks.DIRT);
				for (int y = 0; y < 2; y++) s.rest(x, y, z, Blocks.AIR);
			}
		}
	}

	private void overgrown() {
		for (int x = -AISLE + 1; x < AISLE; x++) for (int z = BACK + 1; z < FRONT; z++) {
			BlockState there = s.get(x, NAVE, z), floor = s.get(x, 0, z);
			if (there == null || !there.isAir() || floor == null || !floor.isSolidRender()) continue;
			double moss = grain.patch(x, z, 3) + (hole(x, z) ? 0.35 : 0);
			if (moss > 0.62) s.put(x, 0, z, Blocks.MOSS_BLOCK);
			if (moss > 0.7) s.put(x, NAVE, z, grain.at(x, 141, z) < 0.5 ? Blocks.MOSS_CARPET : grain.at(x, 142, z) < 0.5 ? Blocks.FERN : Blocks.SHORT_GRASS);
		}
		// Ivy on the walls that see little sun.
		for (int z = BACK; z <= TOWER; z++) for (int y = 0; y <= 9; y++) {
			int x = z <= FRONT ? -AISLE - 1 : -4;
			BlockState there = s.get(x, y, z);
			if (there != null && !there.isAir() || grain.patch(z, y * 0.6, 2.5) < 0.55 || s.get(x + 1, y, z) == null || !s.get(x + 1, y, z).isSolidRender()) continue;
			s.put(x, y, z, Blocks.VINE.defaultBlockState().setValue(net.minecraft.world.level.block.VineBlock.EAST, true));
		}
	}
}
