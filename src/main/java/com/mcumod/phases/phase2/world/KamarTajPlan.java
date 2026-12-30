package com.mcumod.phases.phase2.world;

import com.mcumod.core.world.Grain;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Scenery;
import com.mcumod.core.world.Sketch;
import com.mcumod.core.world.Touches;
import com.mcumod.phases.phase2.entity.Apprentice;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.village.McuVillagers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * A Sanctum of Kamar-Taj, on terraces cut in the side of its mountain: a stair and a gate to the south, a court where one trains, and over
 * it a temple of several storeys whose last window is the seal. The court is the middle: what the missions send there needs the room.
 *
 * <p>In the temple, from the ground up: the library, the chamber of the master, the relics. Under it, what is not shown to visitors.
 */
final class KamarTajPlan {

	enum Kind {
		/** Brick, dark timber and green copper, three storeys. */
		TEMPLE,
		/** White walls under a red band, flat roofs, and a golden one over the relics. */
		MONASTERY,
		/** Two storeys of wood under slate, deep in their garden; the master sleeps beside it. */
		RETREAT
	}

	/** Where feet are on the terrace of the temple, and on each floor. */
	private static final int TERRACE = 4, SECOND = 12, THIRD = 19, CELLAR = -2;
	/** Half of the court and of the terrace, the edges of both. */
	private static final int WIDE = 14, FRONT = 15, STEP = -10, BACK = -31;
	/** The middle of the temple. */
	private static final int HEART = -20;
	private static final int[][] TRAINING = {{-9, 2}, {-9, 7}, {9, 5}};

	private final Sketch s;
	private final Kind kind;
	private final Grain grain;
	private final Block post, roofSlab, trim, timber;
	private final List<Block> wall;
	/** Where feet are in the garden and by the pavilion. */
	private final int garden, lookout;

	private KamarTajPlan(Sketch s, Kind kind) {
		this.s = s;
		this.kind = kind;
		this.grain = s.grain.of(5);
		post = kind == Kind.TEMPLE ? Blocks.STRIPPED_DARK_OAK_LOG : kind == Kind.MONASTERY ? Blocks.DARK_OAK_LOG : Blocks.STRIPPED_MANGROVE_LOG;
		timber = kind == Kind.RETREAT ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS;
		roofSlab = switch (kind) {
			case TEMPLE -> Blocks.CUT_COPPER_SLAB.waxed().weathered();
			case MONASTERY -> Blocks.CUT_COPPER_SLAB.waxed().unaffected();
			case RETREAT -> Blocks.DEEPSLATE_TILE_SLAB;
		};
		trim = kind == Kind.MONASTERY ? Blocks.RED_NETHER_BRICKS : kind == Kind.TEMPLE ? Blocks.CUT_COPPER.waxed().weathered() : Blocks.DEEPSLATE_TILES;
		wall = switch (kind) {
			case TEMPLE -> List.of(Blocks.BRICKS, Blocks.BRICKS, Blocks.BRICKS, Blocks.GRANITE);
			case MONASTERY -> List.of(Blocks.CALCITE, Blocks.CALCITE, Blocks.CALCITE, Blocks.DIORITE);
			case RETREAT -> List.of(Blocks.MUD_BRICKS, Blocks.MUD_BRICKS, Blocks.PACKED_MUD);
		};
		garden = Mth.clamp((int) Math.round(s.before(-22, 3)), -3, 3);
		lookout = Mth.clamp((int) Math.round(s.before(20, 3)), -3, 3);
	}

	static Kind kind(Sketch s) {
		return Kind.values()[(int) (s.grain.at(4, 4, 4) * Kind.values().length)];
	}

	/** @param desk where the master works */
	static void draw(Sketch s, Kind kind, BlockState desk) {
		KamarTajPlan plan = new KamarTajPlan(s, kind);
		plan.terraces();
		plan.court();
		plan.approach();
		plan.gate();
		plan.garden();
		plan.lookout();
		plan.temple();
		plan.library(desk);
		plan.cellar();
		if (kind != Kind.RETREAT) plan.chambers();
		plan.relics();
		plan.life();
	}

	/** Where feet are among the relics, and half of the walls around them. */
	private int relicFloor() {
		return kind == Kind.RETREAT ? SECOND : THIRD;
	}

	private int crown() {
		return kind == Kind.RETREAT ? 6 : 4;
	}

	private void life() {
		s.then(2, TERRACE, HEART - 2, (level, pos, turn) -> McuVillagers.settle(level, pos, McuVillagers.MYSTIC_MASTER));
		for (int i = 0; i < (kind == Kind.RETREAT ? 2 : 3); i++) {
			int which = i, way = TRAINING[i][0] < 0 ? 1 : -1, x = TRAINING[i][0] + way * 3, z = TRAINING[i][1];
			s.then(x, 0, z, (level, pos, turn) -> {
				BlockPos middle = pos.subtract(s.turned(x, 0, z));
				Touches.somebody(l -> new Apprentice(Phase2Entities.APPRENTICE, l), one -> one.trains(which, pos, middle.offset(s.turned(TRAINING[which][0], 1, z)), middle.offset(s.turned(which * 2 - 2, TERRACE, HEART + 5))))
						.apply(level, pos, turn);
			});
		}
	}

	// ------------------------------------------------------------------------------------------------ matter

	private static final List<Block> STONE = List.of(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS),
			MOSSY = List.of(Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_STONE_BRICKS);

	private Block stone(int x, int y, int z) {
		boolean moss = s.ground.cover() != Ground.Cover.SNOW && grain.patch(x + y * 0.7, z + y * 0.7, 3.5) > (kind == Kind.RETREAT ? 0.55 : 0.74);
		return grain.pick(moss ? MOSSY : STONE, x, y, z);
	}

	private void pillar(int x, int y0, int y1, int z, Block log) {
		for (int y = y0; y <= y1; y++) s.put(x, y, z, Scenery.along(log, Direction.Axis.Y));
	}

	private static BlockState hanging() {
		return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
	}

	private static BlockState candles(Block candle, int many) {
		return candle.defaultBlockState().setValue(CandleBlock.CANDLES, many).setValue(CandleBlock.LIT, true);
	}

	// ------------------------------------------------------------------------------------------------ the mountain

	/** Whether that is on one of the terraces. */
	private static boolean cut(int x, int z) {
		return Math.abs(x) <= WIDE && z >= BACK && z <= FRONT || x >= -28 && x < 0 && z >= -7 && z <= 13 || x <= 27 && x > 0 && z >= -5 && z <= 10;
	}

	/** A wall that holds the terrace, or the mountain over it: down to the land there was, and up to it where nobody dug on the other side. */
	private void edge(int x, int z, int floor, int parapet) {
		boolean mountain = !cut(x - 1, z) || !cut(x + 1, z) || !cut(x, z - 1) || !cut(x, z + 1);
		int before = (int) Math.round(s.before(x, z)), low = Math.min(floor, before) - 4, high = Math.max(floor + parapet, mountain && before > floor + 1 ? Math.min(before + 1, floor + 14) : floor);
		for (int y = low; y < high; y++) s.put(x, y, z, stone(x, y, z));
		// Not in the middle of the wall of a higher one.
		if (high == floor + parapet && s.get(x, high, z) == null) s.put(x, high, z, Blocks.STONE_BRICK_SLAB);
	}

	/** What holds the wall itself, where it is tall. */
	private void buttress(int x, int z, int floor, Direction in) {
		int before = (int) Math.round(s.before(x, z)), top = floor - 2;
		if (Math.abs(x) > Sketch.REACH || Math.abs(z) > Sketch.REACH || top - before < 2) return;
		for (int y = before - 3; y < top; y++) s.put(x, y, z, stone(x, y, z));
		s.put(x, top, z, Scenery.steps(Blocks.STONE_BRICK_STAIRS, in));
	}

	/** A flat piece of it with its walls all around. */
	private void terrace(int x0, int z0, int x1, int z1, int floor, int parapet) {
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
			s.land(x, z, floor, 1);
			s.clear(x, z);
			if (x != x0 && x != x1 && z != z0 && z != z1) continue;
			edge(x, z, floor, parapet);
			if (Math.floorMod(x + z, 5) != 0) continue;
			if (x == x0) buttress(x - 1, z, floor, Direction.EAST);
			if (x == x1) buttress(x + 1, z, floor, Direction.WEST);
			if (z == z0) buttress(x, z - 1, floor, Direction.SOUTH);
			if (z == z1) buttress(x, z + 1, floor, Direction.NORTH);
		}
	}

	private void terraces() {
		terrace(-WIDE, STEP, WIDE, FRONT, 0, 1);
		terrace(-WIDE, BACK, WIDE, STEP, TERRACE, 0);
		terrace(-28, -7, -WIDE, 13, garden, 1);
		terrace(WIDE, -5, 27, 10, lookout, 1);
		// Down to the garden, and to the pavilion.
		opening(-WIDE, 3, -1, garden);
		opening(WIDE, 3, 1, lookout);
	}

	/** Through the wall of the court, then as many steps as it takes. */
	private void opening(int x, int z0, int out, int floor) {
		int steps = Math.abs(floor), way = Integer.signum(floor);
		for (int z = z0 - 1; z <= z0 + 1; z++) {
			for (int y = 0; y < 4; y++) s.put(x, y, z, Blocks.AIR);
			s.put(x, -1, z, Blocks.POLISHED_ANDESITE);
			for (int i = 1; i <= steps; i++) {
				int px = x + out * i, y = way > 0 ? i - 1 : -i;
				for (int low = -5; low < y; low++) s.put(px, low, z, stone(px, low, z));
				s.put(px, y, z, Scenery.steps(Blocks.STONE_BRICK_STAIRS, (way > 0) == (out > 0) ? Direction.EAST : Direction.WEST));
				s.air(px, y + 1, z, px, y + 3, z);
			}
		}
		for (int z = z0 - 2; z <= z0 + 2; z += 4) {
			pillar(x, 0, 3, z, post);
			s.put(x, 4, z, Blocks.STONE_BRICK_SLAB);
		}
		s.fill(x, 4, z0 - 1, x, 4, z0 + 1, Scenery.along(post, Direction.Axis.Z));
		for (int z = z0 - 3; z <= z0 + 3; z++) s.put(x, 5, z, roofSlab);
		s.put(x, 3, z0, hanging());
	}

	/** The long stair from the land below, or above, to the gate. */
	private void approach() {
		int h = 0;
		for (int z = FRONT + 1; z <= Sketch.REACH; z++) {
			int wanted = (int) Math.round(s.before(0, Math.min(z + 1, Sketch.REACH))), next = z < FRONT + 3 ? 0 : h + Integer.signum(wanted - h);
			boolean lamp = Math.floorMod(z - FRONT, 5) == 3;
			for (int x = -2; x <= 2; x++) {
				s.land(x, z, Math.min(h, next), 1);
				s.soil(x, z, grain.pick(List.of(Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.STONE), x, 31, z), Blocks.STONE);
				if (next != h) s.put(x, Math.min(h, next), z, Scenery.steps(Blocks.STONE_BRICK_STAIRS, next > h ? Direction.SOUTH : Direction.NORTH));
			}
			for (int x = -3; x <= 3; x += 6) {
				s.land(x, z, Math.min(h, next), 1);
				edge(x, z, Math.max(h, next), lamp ? 1 : 0);
				if (!lamp) continue;
				int top = Math.max(h, next) + 1;
				s.put(x, top, z, Blocks.STONE_BRICK_WALL);
				s.put(x, top + 1, z, Blocks.LANTERN);
			}
			h = next;
		}
	}

	private void gate() {
		int z = FRONT;
		for (int x = -2; x <= 2; x++) for (int y = -1; y < 5; y++) s.put(x, y, z, y < 0 ? Blocks.POLISHED_ANDESITE : Blocks.AIR);
		for (int side = -1; side <= 1; side += 2) {
			for (int x : new int[] {3, 6}) {
				for (int dz = 0; dz >= -1; dz--) {
					s.put(side * x, 0, z + dz, Blocks.CHISELED_STONE_BRICKS);
					pillar(side * x, 1, x == 3 ? 6 : 4, z + dz, post);
				}
			}
			// Between the pillars, a wall with a round seal of its own.
			for (int x = 4; x <= 5; x++) for (int y = 0; y <= 4; y++) s.put(side * x, y, z, y == 0 ? stone(x, y, z) : y == 4 ? trim : grain.pick(wall, x, y, z));
			s.put(side * 2, 4, z, Scenery.stepsUpsideDown(Blocks.DARK_OAK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST));
			for (int x = 4; x <= 8; x++) for (int dz = -2; dz <= 1; dz++) s.put(side * x, x == 8 ? 6 : 5, z + dz, roofSlab);
			s.put(side * 7, 4, z, Blocks.IRON_CHAIN);
			s.put(side * 7, 3, z, hanging());
		}
		for (int x = -3; x <= 3; x++) for (int dz = 0; dz >= -1; dz--) {
			s.put(x, 5, z + dz, Scenery.along(post, Direction.Axis.X));
			if (Math.abs(x) < 3) s.put(x, 6, z + dz, dz == 0 && x == 0 ? Blocks.GOLD_BLOCK : trim);
		}
		hip(0, z - 0.5, 4, 1.5, 7, 2, 9);
		s.put(0, 4, z, hanging());
		// At its foot, what one is told on arriving.
		s.put(3, 2, z + 1, Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
		s.then(3, 2, z + 1, Touches.sign("kamar_taj", DyeColor.ORANGE, true));
	}

	/**
	 * A roof with four slopes, half a block up for each one in, its corners raised.
	 *
	 * @param halfX half of the walls under it, from the middle to their outer face
	 * @param y     the lowest row, at the edge
	 * @param out   how far it goes beyond the walls
	 * @param rows  how many rings of it are drawn
	 */
	private void hip(double cx, double cz, double halfX, double halfZ, int y, int out, int rows) {
		double rx = halfX + out, rz = halfZ + out;
		for (int x = (int) Math.ceil(cx - rx); x <= cx + rx; x++) for (int z = (int) Math.ceil(cz - rz); z <= cz + rz; z++) {
			int inX = (int) Math.round(rx - Math.abs(x - cx)), inZ = (int) Math.round(rz - Math.abs(z - cz)), in = Math.min(inX, inZ), corner = Math.max(inX, inZ);
			if (in >= rows) continue;
			int half = in + (corner <= 1 && in <= 1 ? 2 : corner == 2 && in <= 1 ? 1 : 0);
			s.put(x, y + Math.floorDiv(half, 2), z, half % 2 == 0 ? roofSlab.defaultBlockState() : Scenery.upper(roofSlab));
			// The ends of the rafters.
			if (in == 1 && corner > 2 && Math.floorMod(x + z, 2) == 0) s.put(x, y - 1, z, Scenery.upper(Blocks.DARK_OAK_SLAB));
		}
	}

	// ------------------------------------------------------------------------------------------------ outside

	private void court() {
		Block ring = Blocks.CUT_COPPER.waxed().weathered();
		for (int x = -WIDE + 1; x < WIDE; x++) for (int z = STEP + 1; z < FRONT; z++) {
			double d = Math.hypot(x, z - 3);
			double angle = Math.atan2(z - 3, x);
			boolean line = d < 5 && (Math.abs(x) == Math.abs(z - 3) || Math.abs(d - 2.5) < 0.5);
			Block tile = Math.abs(d - 6) < 0.5 || Math.abs(d - 5) < 0.4 && Math.floorMod((int) Math.round(angle / Math.PI * 8), 2) == 0 ? ring
					: d < 0.5 ? Blocks.GOLD_BLOCK : line ? Blocks.DYED_TERRACOTTA.pick(DyeColor.ORANGE) : d < 6 ? Blocks.SMOOTH_STONE
					: Math.floorMod(x, 4) == 0 || Math.floorMod(z, 4) == 0 ? Blocks.POLISHED_ANDESITE : grain.pick(List.of(Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.STONE, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS), x, 33, z);
			s.soil(x, z, tile, Blocks.STONE);
			s.put(x, 0, z, Blocks.AIR);
		}
		// Up to the temple.
		for (int i = 0; i < TERRACE; i++) {
			int z = STEP + TERRACE - i;
			for (int x = -4; x <= 4; x++) {
				boolean side = Math.abs(x) == 4;
				for (int y = 0; y < i || side && y <= i; y++) s.put(x, y, z, stone(x, y, z));
				if (!side) s.put(x, i, z, Scenery.steps(Blocks.STONE_BRICK_STAIRS, Direction.NORTH));
				else s.put(x, i + 1, z, Blocks.STONE_BRICK_WALL);
			}
		}
		for (int x = -3; x <= 3; x++) {
			s.air(x, TERRACE, STEP, x, TERRACE + 2, STEP);
			s.put(x, TERRACE - 1, STEP, Blocks.POLISHED_ANDESITE);
		}
		for (int side = -1; side <= 1; side += 2) {
			// Two fires at the foot of the stair.
			s.put(side * 6, 0, -7, Blocks.CHISELED_STONE_BRICKS);
			s.put(side * 6, 1, -7, Blocks.CUT_COPPER.waxed().weathered());
			s.put(side * 6, 2, -7, Blocks.CAMPFIRE);
			for (int z : new int[] {-3, 13}) {
				pillar(side * 12, 0, 5, z, post);
				s.put(side * 12, 6, z, Blocks.DARK_OAK_SLAB);
			}
			flags(side * 12, 5, -3, 13);
		}
		for (int[] at : TRAINING) dummy(at[0], at[1]);
		// Staves and shields, against the wall.
		for (int z = 9; z <= 11; z++) s.put(13, 0, z, z == 10 ? Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP) : Blocks.DARK_OAK_FENCE.defaultBlockState());
		s.then(13, 0, 10, Touches.loot("kamar_taj"));
		for (int z = 9; z <= 11; z += 2) s.put(13, 1, z, Blocks.LIGHTNING_ROD.waxed().unaffected());
	}

	/** A post with arms, a target for a chest. */
	private void dummy(int x, int z) {
		pillar(x, 0, 0, z, Blocks.STRIPPED_SPRUCE_LOG);
		s.put(x, 1, z, Blocks.TARGET);
		s.put(x, 2, z, Blocks.HAY_BLOCK);
		for (int side = -1; side <= 1; side += 2) s.put(x, 1, z + side, Blocks.SPRUCE_FENCE);
	}

	/** Five colours in the wind, on a line towards the south. */
	private void flags(int x, int y, int z0, int z1) {
		DyeColor[] colours = {DyeColor.BLUE, DyeColor.WHITE, DyeColor.RED, DyeColor.GREEN, DyeColor.YELLOW};
		for (int z = z0 + 1; z < z1; z++) {
			s.put(x, y, z, Scenery.along(Blocks.IRON_CHAIN, Direction.Axis.Z));
			if (Math.floorMod(z, 2) == 0) s.put(x, y - 1, z, Blocks.STAINED_GLASS_PANE.pick(colours[Math.floorMod(z / 2, 5)]));
		}
	}

	private void garden() {
		boolean snow = s.ground.cover() == Ground.Cover.SNOW;
		int g = garden;
		for (int x = -27; x < -WIDE; x++) for (int z = -6; z < 13; z++) {
			double pond = Math.hypot((x + 22) / 1.25, z + 1) + (grain.patch(x, z, 3) - 0.5);
			if (pond < 3.2) {
				s.put(x, g - 1, z, Blocks.WATER);
				s.put(x, g - 2, z, pond < 2 ? Blocks.WATER : Blocks.CLAY);
				s.put(x, g - 3, z, Blocks.CLAY);
				if (pond < 2.4 && grain.at(x, 41, z) < 0.22) s.put(x, g, z, Blocks.LILY_PAD);
				continue;
			}
			if (pond < 4) {
				s.soil(x, z, grain.at(x, 42, z) < 0.5 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE, Blocks.STONE);
				continue;
			}
			boolean walk = Math.abs(z - 3 - (x + WIDE) * 0.12) < 1.1 && x > -25;
			s.soil(x, z, walk ? grain.pick(List.of(Blocks.GRAVEL, Blocks.GRAVEL, Blocks.ANDESITE), x, 43, z) : snow ? Blocks.SNOW_BLOCK : grain.patch(x, z, 4) > 0.5 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK, Blocks.DIRT);
			if (walk) continue;
			double roll = grain.at(x, 44, z);
			if (!snow && roll < 0.3) s.rest(x, 0, z, roll < 0.1 ? Blocks.MOSS_CARPET : roll < 0.16 ? Blocks.FERN : roll < 0.2 ? Blocks.AZALEA : Blocks.PINK_PETALS);
		}
		cherry(-24, g, 9);
		if (kind == Kind.RETREAT) cherry(-17, g, -4);
		// Bamboo that never grows any further: only its fence is one.
		for (int[] at : new int[][] {{-27, -5}, {-26, -6}, {-25, -5}, {-27, -3}, {-16, 11}, {-17, 12}, {-15, 12}}) {
			int high = 4 + (int) (grain.at(at[0], 45, at[1]) * 3);
			for (int y = 0; y < high; y++) s.put(at[0], g + y, at[1], y < high - 1 ? Blocks.BAMBOO_FENCE.defaultBlockState() : leaves(Blocks.JUNGLE_LEAVES));
		}
		stoneLantern(-18, g, 7);
		stoneLantern(-26, g, 2);
		// Somewhere to sit and look at the water.
		for (int x = -23; x <= -21; x++) s.put(x, g, 5, Scenery.steps(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH));
	}

	private static BlockState leaves(Block block) {
		return block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	}

	private void stoneLantern(int x, int y, int z) {
		s.put(x, y, z, Blocks.STONE_BRICK_WALL);
		s.put(x, y + 1, z, Blocks.CHISELED_STONE_BRICKS);
		s.put(x, y + 2, z, Blocks.LANTERN);
		for (Direction way : Direction.Plane.HORIZONTAL) s.put(x + way.getStepX(), y + 1, z + way.getStepZ(), Blocks.STONE_BRICK_SLAB.defaultBlockState());
	}

	/** Leaning over the garden, always in flower. */
	private void cherry(int x, int y, int z) {
		BlockState wood = Blocks.CHERRY_WOOD.defaultBlockState();
		int px = x, pz = z;
		for (int i = -1; i < 6; i++) {
			s.put(px, y + i, pz, wood);
			if (i == 2 || i == 4) s.put(++px, y + i, pz, wood);
		}
		for (int[] tuft : new int[][] {{px, y + 6, pz, 3}, {px + 2, y + 5, pz - 2, 2}, {px - 2, y + 5, pz + 2, 2}, {px - 2, y + 6, pz - 2, 2}}) {
			for (int dx = -tuft[3]; dx <= tuft[3]; dx++) for (int dy = -1; dy <= 2; dy++) for (int dz = -tuft[3]; dz <= tuft[3]; dz++) {
				int at = tuft[0] + dx, up = tuft[1] + dy, to = tuft[2] + dz;
				if (Math.hypot(Math.hypot(dx, dz), dy * 1.5) > tuft[3] + 0.3 - grain.at(at, up, to) * 0.7 || s.get(at, up, to) != null || at >= -WIDE) continue;
				s.put(at, up, to, leaves(Blocks.CHERRY_LEAVES));
			}
		}
	}

	/** Over the valley: a bell and a view, or the room of the master of the small house. */
	private void lookout() {
		int f = lookout, cx = 21, cz = 3;
		boolean room = kind == Kind.RETREAT;
		for (int x = cx - 3; x <= cx + 3; x++) for (int z = cz - 3; z <= cz + 3; z++) {
			boolean wallX = Math.abs(x - cx) == 3, wallZ = Math.abs(z - cz) == 3, corner = wallX && wallZ, door = x == cx - 3 && Math.abs(z - cz) <= 1;
			s.put(x, f - 1, z, timber);
			s.air(x, f, z, x, f + 5, z);
			if (corner) pillar(x, f, f + 4, z, post);
			else if (room && (wallX || wallZ) && !(x == cx - 3 && z == cz)) for (int y = f; y <= f + 3; y++) {
				boolean pane = y >= f + 1 && y <= f + 2 && (wallX ? z == cz : x == cx);
				s.put(x, y, z, pane ? Blocks.GLASS_PANE : y == f ? grain.pick(wall, x, y, z) : timber);
			} else if ((wallX || wallZ) && !door && !room) s.put(x, f, z, Blocks.DARK_OAK_FENCE);
			if (wallX || wallZ) s.put(x, f + 4, z, corner ? post.defaultBlockState() : Scenery.along(post, wallX ? Direction.Axis.Z : Direction.Axis.X));
		}
		hip(cx, cz, 3, 3, f + 4, 2, 6);
		s.put(cx, f + 7, cz, trim);
		s.put(cx, f + 8, cz, Blocks.LIGHTNING_ROD.waxed().unaffected());
		if (room) {
			chamber(cx, f, cz);
			return;
		}
		s.fill(cx - 2, f + 4, cz, cx + 2, f + 4, cz, Scenery.along(post, Direction.Axis.X));
		s.put(cx, f + 3, cz, Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.CEILING));
		for (int[] at : new int[][] {{1, -1}, {1, 1}, {-1, -1}, {-1, 1}}) s.put(cx + at[0], f, cz + at[1], Blocks.CARPET.pick(DyeColor.RED));
	}

	/** Where the master sleeps when the temple has no room for it. */
	private void chamber(int cx, int f, int cz) {
		bed(cx + 2, f, cz - 1, Direction.NORTH, DyeColor.ORANGE);
		s.put(cx + 2, f, cz + 2, Blocks.BOOKSHELF);
		s.put(cx + 1, f, cz + 2, Blocks.CARTOGRAPHY_TABLE);
		s.put(cx - 1, f, cz + 2, Blocks.DECORATED_POT);
		s.put(cx, f, cz, Blocks.CARPET.pick(DyeColor.RED));
		s.put(cx, f + 4, cz, Scenery.along(post, Direction.Axis.X));
		for (int x : new int[] {-2, -1, 1, 2}) s.put(cx + x, f + 4, cz, Scenery.along(post, Direction.Axis.X));
		s.put(cx, f + 3, cz, hanging());
	}

	private void bed(int x, int y, int z, Direction head, DyeColor colour) {
		BlockState foot = Blocks.BED.pick(colour).defaultBlockState().setValue(BedBlock.FACING, head);
		s.put(x, y, z, foot);
		s.put(x + head.getStepX(), y, z + head.getStepZ(), foot.setValue(BedBlock.PART, BedPart.HEAD));
	}

	// ------------------------------------------------------------------------------------------------ the temple

	private void temple() {
		for (int x = -WIDE + 1; x < WIDE; x++) for (int z = BACK + 1; z < STEP; z++) s.soil(x, z, Math.floorMod(x, 5) == 0 || Math.floorMod(z, 5) == 0 ? Blocks.POLISHED_ANDESITE : grain.pick(List.of(Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.STONE_BRICKS), x, 34, z), Blocks.STONE);
		boolean flat = kind == Kind.MONASTERY;
		storey(9, 8, TERRACE, flat ? 7 : 6);
		if (flat) flatRoof(9, 8, SECOND - 1);
		else hip(0, HEART, 9, 8, TERRACE + 4, 3, 7);
		int top = relicFloor();
		if (kind != Kind.RETREAT) {
			storey(6, 6, SECOND, 6);
			if (flat) flatRoof(6, 6, THIRD - 1);
			else hip(0, HEART, 6, 6, SECOND + 4, 3, 6);
		}
		int half = crown(), peak = top + 7 + (half + 4) / 2;
		storey(half, half, top, 9);
		hip(0, HEART, half, half, top + 7, 3, 12);
		for (int y = peak; y <= peak + 3; y++) s.put(0, y, HEART, y < peak + 2 ? Blocks.GOLD_BLOCK.defaultBlockState() : Blocks.LIGHTNING_ROD.waxed().unaffected().defaultBlockState());
		seal(top, half);
		// The way in, wide open, under a porch.
		for (int x = -1; x <= 1; x++) for (int y = TERRACE; y < TERRACE + 3; y++) s.put(x, y, HEART + 8, Blocks.AIR);
		s.fill(-2, TERRACE + 3, HEART + 8, 2, TERRACE + 3, HEART + 8, Scenery.along(post, Direction.Axis.X));
		for (int side = -1; side <= 1; side += 2) {
			pillar(side * 2, TERRACE, TERRACE + 2, HEART + 8, post);
			s.put(side * 3, TERRACE, STEP - 1, Blocks.CHISELED_STONE_BRICKS);
			s.put(side * 3, TERRACE + 1, STEP - 1, Blocks.DECORATED_POT);
			for (int x : new int[] {7, 11}) for (int z : new int[] {STEP - 1, BACK + 2}) if (x == 11) stoneLantern(side * x, TERRACE, z);
			// Lanterns under the corners of the first roof.
			if (!flat) for (int z : new int[] {HEART - 10, HEART + 10}) s.put(side * 11, TERRACE + 3, z, hanging());
			if (!flat) for (int z : new int[] {HEART - 10, HEART + 10}) s.put(side * 11, TERRACE + 4, z, Scenery.upper(roofSlab));
		}
	}

	/** Four walls with their posts and their windows, the floor under them. */
	private void storey(int halfX, int halfZ, int floor, int high) {
		for (int x = -halfX; x <= halfX; x++) for (int dz = -halfZ; dz <= halfZ; dz++) {
			int z = HEART + dz;
			boolean endX = Math.abs(x) == halfX, endZ = Math.abs(dz) == halfZ;
			s.put(x, floor - 1, z, endX || endZ ? trim.defaultBlockState() : Scenery.along(Math.floorMod(x, 4) == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Z));
			s.air(x, floor, z, x, floor + high - 1, z);
			if (!endX && !endZ) continue;
			int along = endX ? dz : x, end = endX ? halfZ : halfX;
			boolean stands = Math.abs(along) == end || Math.floorMod(end - Math.abs(along), 4) == 3 && Math.abs(along) > 1;
			boolean window = !stands && Math.floorMod(end - Math.abs(along), 4) == 1;
			for (int y = 0; y < high; y++) {
				BlockState block = stands ? Scenery.along(post, Direction.Axis.Y) : y == high - 1 ? kind == Kind.MONASTERY ? trim.defaultBlockState() : Scenery.along(post, endX ? Direction.Axis.Z : Direction.Axis.X)
						: window && (y == 1 || y == 2) ? Blocks.STAINED_GLASS_PANE.pick(DyeColor.ORANGE).defaultBlockState() : y == 0 && floor == TERRACE ? stone(x, y, z).defaultBlockState()
						: kind == Kind.RETREAT && y > 0 ? timber.defaultBlockState() : grain.pick(wall, x, floor + y, z).defaultBlockState();
				s.put(x, floor + y, z, block);
			}
		}
	}

	/** One walks on it; a red band and a low wall go all around. */
	private void flatRoof(int halfX, int halfZ, int y) {
		for (int x = -halfX - 1; x <= halfX + 1; x++) for (int dz = -halfZ - 1; dz <= halfZ + 1; dz++) {
			int z = HEART + dz;
			boolean edge = Math.abs(x) == halfX + 1 || Math.abs(dz) == halfZ + 1;
			if (edge) {
				s.put(x, y - 1, z, Scenery.upper(Blocks.DARK_OAK_SLAB));
				s.put(x, y, z, trim);
				s.put(x, y + 1, z, Math.floorMod(x + dz, 3) == 0 ? trim : Blocks.CALCITE);
				if (Math.abs(x) == halfX + 1 && Math.abs(dz) == halfZ + 1) s.put(x, y + 2, z, Blocks.GOLD_BLOCK);
			} else if (s.get(x, y, z) == null || Math.abs(x) == halfX || Math.abs(dz) == halfZ) s.put(x, y, z, Blocks.SMOOTH_STONE);
			else if (s.get(x, y, z).isAir()) s.put(x, y, z, Blocks.SMOOTH_STONE);
		}
	}

	/** The window of the worlds: a circle, and four bent lines that cut it. Lit from behind, it is seen from the valley. */
	private void seal(int floor, int half) {
		int z = HEART + half;
		String[] lines = {
				".FFFFF.",
				"FFogoFF",
				"FogogoF",
				"FggGggF",
				"FogogoF",
				"FFogoFF",
				".FFFFF."};
		for (int row = 0; row < 7; row++) for (int i = 0; i < 7; i++) {
			char c = lines[row].charAt(i);
			if (c == '.') continue;
			s.put(i - 3, floor + 6 - row, z, switch (c) {
				case 'F' -> trim;
				case 'G' -> Blocks.GOLD_BLOCK;
				case 'g' -> Blocks.STAINED_GLASS.pick(DyeColor.YELLOW);
				default -> Blocks.STAINED_GLASS.pick(DyeColor.ORANGE);
			});
		}
		for (int side = -1; side <= 1; side += 2) {
			s.put(side * 3, floor + 7, z - 1, hanging());
			s.put(side * 3, floor + 8, z - 1, trim);
		}
	}

	// ------------------------------------------------------------------------------------------------ inside

	/** Steps of wood, solid under them, and the hole they go through above. */
	private void stairs(int x0, int z0, int dx, int dz, int wide, int floor, int steps, Direction up) {
		for (int i = 0; i < steps; i++) for (int w = 0; w < wide; w++) {
			int x = x0 + dx * i + (dx == 0 ? w : 0), z = z0 + dz * i + (dz == 0 ? w : 0);
			for (int y = floor; y < floor + i; y++) s.put(x, y, z, timber);
			s.put(x, floor + i, z, Scenery.steps(Blocks.DARK_OAK_STAIRS, up));
			s.air(x, floor + i + 1, z, x, floor + i + 3, z);
		}
	}

	private void library(BlockState desk) {
		int f = TERRACE, over = SECOND - 1;
		for (int side = -1; side <= 1; side += 2) for (int z : new int[] {HEART - 6, HEART + 6, HEART + 2, HEART - 2}) if (side < 0 || Math.abs(z - HEART) == 6) pillar(side * 6, f, over - 1, z, post);
		// A ceiling where the next storey does not go.
		for (int x = -8; x <= 8; x++) for (int dz = -7; dz <= 7; dz++) if (s.get(x, over, HEART + dz) == null || s.get(x, over, HEART + dz).isAir()) {
			boolean under = Math.abs(x) <= 6 && Math.abs(dz) <= 6;
			if (under) s.put(x, over, HEART + dz, timber);
		}
		// Shelves along the west and the north, taller than one can reach.
		for (int z = HEART - 4; z <= HEART + 5; z++) for (int y = f; y <= f + 4; y++) if (Math.floorMod(z - HEART, 4) != 3 || y != f + 2 && y != f + 1) shelf(-8, y, z, Direction.EAST);
		for (int x = -8; x <= -3; x++) for (int y = f; y <= f + 4; y++) shelf(x, y, HEART - 5, Direction.SOUTH);
		pillar(-2, f, f + 5, HEART - 5, post);
		for (int x = 4; x <= 7; x++) for (int y = f; y <= f + 2; y++) shelf(x, y, HEART - 7, Direction.SOUTH);
		// Behind the last of them, a floor that sounds hollow.
		s.put(-8, f - 1, HEART - 7, Blocks.DARK_OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP).setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
		s.put(-6, f, HEART - 7, Blocks.DECORATED_POT);
		s.put(-7, f, HEART - 6, Blocks.COBWEB);
		// Where the master receives, under a lamp.
		for (int x = -2; x <= 2; x++) for (int z = HEART - 1; z <= HEART + 6; z++) s.put(x, f, z, Blocks.CARPET.pick(Math.abs(x) == 2 ? DyeColor.ORANGE : DyeColor.RED));
		s.put(3, f, HEART - 3, desk);
		s.put(-3, f, HEART - 3, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.SOUTH).setValue(LecternBlock.HAS_BOOK, true));
		s.then(-3, f, HEART - 3, Touches.book("kamar_taj", "Wong", 5));
		lamp(0, over - 1, HEART + 2, 3);
		lamp(0, over - 1, HEART - 3, 2);
		for (int[] at : new int[][] {{-5, 0}, {-5, 4}}) {
			s.put(at[0], f, HEART + at[1], Scenery.upper(Blocks.DARK_OAK_SLAB));
			s.put(at[0], f + 1, HEART + at[1], candles(Blocks.CANDLE, 3));
			s.put(at[0] + 1, f, HEART + at[1], Scenery.steps(Blocks.DARK_OAK_STAIRS, Direction.EAST));
		}
		for (int z : new int[] {HEART + 4, HEART - 2}) {
			s.put(8, f, z, Blocks.CHISELED_STONE_BRICKS);
			s.put(8, f + 1, z, z > HEART ? Blocks.DECORATED_POT.defaultBlockState() : candles(Blocks.DYED_CANDLE.pick(DyeColor.ORANGE), 4));
		}
		// Up along the east wall.
		stairs(4, HEART + 5, 0, -1, 2, f, SECOND - f, Direction.NORTH);
		s.air(4, over, HEART - 1, 5, over, HEART + 2);
		for (int i = 3; i < SECOND - f; i++) for (int y = f; y < f + i - 1; y++) shelf(4, y, HEART + 5 - i, Direction.WEST);
	}

	private void lamp(int x, int y, int z, int down) {
		for (int i = 0; i < down; i++) s.put(x, y - i, z, Blocks.IRON_CHAIN);
		s.put(x, y - down, z, hanging());
	}

	private void shelf(int x, int y, int z, Direction out) {
		double roll = grain.at(x, y + 50, z);
		if (roll < 0.86) s.put(x, y, z, Blocks.BOOKSHELF);
		else s.put(x, y, z, Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, out));
	}

	/** The books one does not lend. */
	private void cellar() {
		int f = CELLAR, z0 = HEART - 8, z1 = HEART, x0 = -9, x1 = -2;
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = f - 1; y <= TERRACE - 2; y++) {
			boolean side = x == x0 || x == x1 || z == z0 || z == z1 || y == f - 1 || y == TERRACE - 2;
			s.put(x, y, z, !side ? Blocks.AIR : y == f - 1 ? Blocks.DEEPSLATE_TILES : grain.at(x, y, z) < 0.3 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS);
		}
		for (int y = f; y <= TERRACE - 2; y++) s.put(-8, y, HEART - 7, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
		// Held by chains, one apart from the others.
		for (int z = HEART - 5; z <= HEART - 1; z += 2) {
			s.put(-8, f, z, Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
			s.put(-8, f + 1, z, Blocks.IRON_CHAIN);
			s.put(-8, f + 2, z, Blocks.IRON_CHAIN);
			s.put(-8, f + 3, z, Blocks.IRON_CHAIN);
		}
		s.put(-5, f, HEART - 4, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.NORTH).setValue(LecternBlock.HAS_BOOK, true));
		s.then(-5, f, HEART - 4, Touches.book("cagliostro", "Cagliostro", 3));
		for (int[] at : new int[][] {{-3, -7}, {-3, -1}, {-6, -1}}) {
			s.put(at[0], f, HEART + at[1], Blocks.POLISHED_DEEPSLATE);
			s.put(at[0], f + 1, HEART + at[1], candles(Blocks.DYED_CANDLE.pick(DyeColor.PURPLE), 3));
		}
		// Where the Eye used to be.
		s.put(-3, f, HEART - 4, Blocks.CHISELED_DEEPSLATE);
		s.put(-3, f + 1, HEART - 4, Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE);
	}

	private void chambers() {
		int f = SECOND;
		// The master to the west, those who learn to the south-east; the stair comes out in between.
		for (int z = HEART - 1; z <= HEART + 5; z++) if (z != HEART + 1) for (int y = f; y <= f + 5; y++) s.put(0, y, z, y == f + 5 ? Scenery.along(post, Direction.Axis.Z) : timber.defaultBlockState());
		for (int y = f + 2; y <= f + 5; y++) s.put(0, y, HEART + 1, timber);
		bed(-4, f, HEART + 4, Direction.SOUTH, DyeColor.ORANGE);
		s.put(-5, f, HEART + 5, Blocks.BOOKSHELF);
		s.put(-5, f + 1, HEART + 5, candles(Blocks.CANDLE, 2));
		s.put(-5, f, HEART, Blocks.CARTOGRAPHY_TABLE);
		s.put(-5, f, HEART + 1, Blocks.BREWING_STAND);
		for (int x = -3; x <= -2; x++) for (int z = HEART + 1; z <= HEART + 2; z++) s.put(x, f, z, Blocks.CARPET.pick(DyeColor.RED));
		lamp(-3, f + 5, HEART + 2, 1);
		for (int x = 2; x <= 4; x += 2) bed(x, f, HEART + 4, Direction.SOUTH, DyeColor.BROWN);
		s.put(1, f, HEART + 5, Blocks.CRAFTING_TABLE);
		s.put(3, f, HEART + 5, Blocks.BOOKSHELF);
		lamp(3, f + 5, HEART + 3, 1);
		lamp(-4, f + 5, HEART - 5, 1);
		lamp(5, f + 5, HEART - 5, 1);
		stairs(-3, HEART - 3, 1, 0, 2, f, THIRD - f, Direction.EAST);
		s.air(0, THIRD - 1, HEART - 3, 2, THIRD - 1, HEART - 2);
	}

	private void relics() {
		int f = relicFloor();
		// Nobody falls down the stairs.
		for (int z = HEART - 1; z <= HEART + 2; z++) s.put(3, SECOND, z, Blocks.DARK_OAK_FENCE);
		for (int x = 4; x <= 5; x++) s.put(x, SECOND, HEART + 3, Blocks.DARK_OAK_FENCE);
		if (kind != Kind.RETREAT) for (int x = -1; x <= 2; x++) s.put(x, f, HEART - 1, Blocks.DARK_OAK_FENCE);
		s.put(0, f, HEART, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
		s.then(0, f, HEART, Touches.loot("sanctum"));
		for (int x = -1; x <= 1; x++) for (int z = HEART + 1; z <= HEART + 2; z++) s.put(x, f, z, Blocks.CARPET.pick(DyeColor.RED));
		BlockState[] shown = {Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP), Blocks.DECORATED_POT.defaultBlockState(), Blocks.SOUL_LANTERN.defaultBlockState(), Blocks.BREWING_STAND.defaultBlockState()};
		int[][] stands = {{-3, 1}, {kind == Kind.RETREAT ? 2 : 3, 1}, {-3, -1}, {-3, 3}};
		for (int i = 0; i < stands.length; i++) {
			s.put(stands[i][0], f, HEART + stands[i][1], i == 3 ? Blocks.CHISELED_COPPER.waxed().weathered() : Blocks.CHISELED_QUARTZ_BLOCK);
			s.put(stands[i][0], f + 1, HEART + stands[i][1], shown[i]);
		}
	}
}
