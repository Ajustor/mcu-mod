package com.mcumod.phases.phase1.world;

import com.mcumod.core.world.Grain;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Scenery;
import com.mcumod.core.world.Sketch;
import com.mcumod.core.world.Touches;
import com.mcumod.phases.story.entity.ShieldAgent;
import com.mcumod.phases.story.entity.StoryEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Where Mjolnir came down: a bowl dug by its fall, the furrow of its last blocks, trees thrown outwards, lightning turned to glass in the
 * ground. Around it, the camp S.H.I.E.L.D. put up in one night: a fence, lamps, white tunnels that cross above the hammer, a tent for the
 * instruments and a post for the agents.
 *
 * <p>The gate is in the south, the furrow comes from the north-east.
 */
final class CraterPlan {

	/** How the camp was left. */
	enum Kind {
		/** Four tunnels, everything in place. */
		CAMP(15, 7),
		/** A smaller hole, and only two tunnels yet. */
		SITE(13, 6),
		/** A bigger one, after a night of storm: one tunnel is down. */
		STORM(16, 8);

		final int radius, deep;

		Kind(int radius, int deep) {
			this.radius = radius;
			this.deep = deep;
		}
	}

	/** Half of the fence, half of what hangs above the hammer, and where a tunnel ends. */
	private static final int FENCE = 26, HUB = 5, END = 20;
	/** Where feet are in the tunnels. */
	private static final int DECK = 2;

	private static final Block WHITE = Blocks.CONCRETE.pick(DyeColor.WHITE), PALE = Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY), GREY = Blocks.CONCRETE.pick(DyeColor.GRAY),
			BLACK = Blocks.CONCRETE.pick(DyeColor.BLACK), NAVY = Blocks.CONCRETE.pick(DyeColor.BLUE), YELLOW = Blocks.CONCRETE.pick(DyeColor.YELLOW),
			SHEET = Blocks.STAINED_GLASS.pick(DyeColor.WHITE), CLOTH = Blocks.WOOL.pick(DyeColor.WHITE);
	private static final List<Block> STONES = List.of(Blocks.TUFF, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF, Blocks.SMOOTH_BASALT);

	private final Sketch s;
	private final Kind kind;
	private final Grain grain;
	private final double angle0;
	/** How far the furrow goes. Shorter, and no fence, where only what is close can be drawn. */
	private final int furrow;
	private final boolean whole;

	private CraterPlan(Sketch s, Kind kind) {
		this.s = s;
		this.kind = kind;
		this.grain = s.grain.of(1);
		this.angle0 = grain.at(5, 5) * 40;
		this.whole = s.within() > FENCE;
		this.furrow = whole ? 40 : 27;
	}

	static Kind kind(Sketch s) {
		return Kind.values()[(int) (s.grain.at(3, 3, 3) * Kind.values().length)];
	}

	static void draw(Sketch s, Kind kind, BlockState hammer) {
		CraterPlan plan = new CraterPlan(s, kind);
		plan.bowl();
		plan.lightning();
		plan.thrown();
		plan.road();
		if (plan.whole) plan.fence();
		plan.lamps();
		plan.tent();
		plan.post();
		plan.car();
		plan.tunnels();
		plan.hub();
		plan.rock(hammer);
		plan.guards();
	}

	// ------------------------------------------------------------------------------------------------ the land

	/** Not quite a circle. */
	private double edge(double x, double z) {
		double a = Math.atan2(z, x);
		return kind.radius * (0.93 + 0.14 * grain.patch(Math.cos(a) * 2 + angle0, Math.sin(a) * 2 + angle0, 1));
	}

	/** Along the furrow, from the hammer, and away from its middle. */
	private static double along(double x, double z) {
		return (x - z) * Math.sqrt(0.5);
	}

	private static double across(double x, double z) {
		return Math.abs(x + z) * Math.sqrt(0.5);
	}

	private double furrow(double along) {
		return Math.max(1.6, 4 - Math.max(0, along - 8) * 0.08);
	}

	/** Where feet are there once it has fallen, and how much of it is its doing. */
	private double[] fall(int x, int z) {
		double before = s.before(x, z), away = Math.hypot(x, z), edge = edge(x, z), wanted, weight;
		if (away <= edge) {
			double t = Math.max(0, away - 2.4) / (edge - 2.4), up = Math.pow(t, 1.3);
			wanted = Mth.lerp(up, -kind.deep, before + 1.7);
			weight = 1;
		} else {
			double out = away - edge;
			wanted = before + 1.9 * Math.exp(-out / 2.4) + (grain.patch(x, z, 3) - 0.5) * 0.9 * Math.exp(-out / 5);
			weight = Mth.clamp(1 - (out - 3) / 5, 0, 1);
		}
		double along = along(x, z), across = across(x, z), wide = furrow(along);
		if (along > 1.5 && along < furrow && across < wide + 3.2) {
			double floor = Mth.lerp(Math.pow((along - 1.5) / (furrow - 1.5), 0.75), -kind.deep, before);
			if (across <= wide + 1) {
				double dug = floor + Math.pow(across / (wide + 1), 3) * 2.2;
				if (dug < wanted || away > edge) {
					wanted = Math.min(dug, before + 1);
					weight = Mth.clamp((furrow - along) / 6, 0, 1);
				}
			} else if (away > edge) {
				double bank = (1 - Math.abs(across - wide - 2) / 1.6) * Mth.clamp((furrow - 2 - along) / 14, 0, 1);
				wanted = Math.max(wanted, before + 1.6 * bank);
				weight = Math.max(weight, Mth.clamp(bank * 2, 0, 1));
			}
		}
		return new double[] {wanted, weight};
	}

	private void bowl() {
		boolean sand = s.ground.cover() == Ground.Cover.SAND || s.ground.cover() == Ground.Cover.RED_SAND;
		List<Block> burnt = sand
				? List.of(Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.SMOOTH_BASALT, Blocks.TUFF, s.ground.cover() == Ground.Cover.SAND ? Blocks.SANDSTONE : Blocks.TERRACOTTA)
				: List.of(Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.SMOOTH_BASALT, Blocks.TUFF, Blocks.COARSE_DIRT, Blocks.DIRT);
		Sketch.disc(0, 0, 40, (x, z) -> {
			double[] fall = fall(x, z);
			if (fall[1] > 0) s.land(x, z, fall[0], fall[1]);
			double away = Math.hypot(x, z), edge = edge(x, z), a = Math.atan2(z, x);
			// What was thrown out leaves dark rays, further than the rim.
			double ray = Math.pow(grain.patch(a * 9 + 90, 3, 1), 3) * 0.5;
			double heat = away / (edge + 5) - (away > edge * 0.7 ? ray : 0);
			double along = along(x, z), across = across(x, z), wide = furrow(along);
			if (along > 0 && along < furrow && across < wide + 2) heat = Math.min(heat, 0.2 + along / 55 + across / (wide + 2) * 0.35);
			if (heat < 1) s.soil(x, z, Scenery.blend(grain, x, z, heat, burnt), sand ? Blocks.SMOOTH_BASALT : heat < 0.5 ? Blocks.TUFF : Blocks.COARSE_DIRT);
			// Nothing grows near it any more.
			if (away < edge + 6) s.clear(x, z);
		});
	}

	/** Where lightning ran, the ground is glass, and some of it never went out. */
	private void lightning() {
		int arms = 7;
		for (int i = 0; i < arms; i++) strike(0, 0, (i + grain.at(i, 21) * 0.7) * Math.PI * 2 / arms, kind.radius + 1 + grain.at(i, 22) * 9, i * 100);
	}

	private void strike(double x, double z, double way, double length, int which) {
		double turn = way;
		for (int i = 0; i < length; i++) {
			if (i % 3 == 0) turn = way + (grain.at(which + i, 23) - 0.5) * 1.5;
			for (int half = 0; half < 2; half++) {
				x += Math.cos(turn) * 0.5;
				z += Math.sin(turn) * 0.5;
				glass((int) Math.round(x), (int) Math.round(z));
			}
			if (which < 1000 && i > 3 && grain.at(which + i, 24) < 0.16) strike(x, z, way + (grain.at(which + i, 25) < 0.5 ? -0.8 : 0.8), length * 0.4, which * 10 + 1000 + i);
		}
	}

	private void glass(int x, int z) {
		double away = Math.hypot(x, z);
		if (away < 1.5) return;
		boolean lit = grain.at(x, 26, z) < 0.42 - away * 0.015;
		s.soil(x, z, Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE), Blocks.SMOOTH_BASALT);
		// Not over the head of whoever walks in a tunnel dug there.
		boolean dug = Math.min(Math.abs(x), Math.abs(z)) <= 2 && s.feet(x, z) > DECK + 1;
		if (!dug) s.rest(x, -2, z, lit ? Blocks.SEA_LANTERN : Blocks.PACKED_ICE);
	}

	/** Trees and stones, all of them outwards. */
	private void thrown() {
		boolean bare = s.ground.cover() == Ground.Cover.SAND || s.ground.cover() == Ground.Cover.RED_SAND;
		Block log = s.ground.cover() == Ground.Cover.SNOW ? Blocks.SPRUCE_LOG : bare ? Blocks.ACACIA_LOG : Blocks.OAK_LOG;
		int[][] trees = {{-9, -19, 0}, {-19, -8, 3}, {-19, 8, 3}, {5, -20, 0}, {21, -5, 1}, {20, 8, 1}, {-17, -17, 0}};
		for (int i = 0; i < trees.length; i++) {
			if (bare && i % 3 != 0 || grain.at(i, 31) < 0.12) continue;
			Direction way = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST).get(trees[i][2]);
			Scenery.fallenTree(s, trees[i][0], trees[i][1], way, 5 + (int) (grain.at(i, 32) * 4), log, Blocks.BASALT, 0.6);
		}
		int[][] snags = {{-15, -13, 5}, {13, -23, 4}, {-24, 4, 4}, {24, -12, 5}, {-6, -23, 3}, {-21, -20, 4}};
		for (int i = 0; i < snags.length; i++) if (!bare || i == 1) Scenery.snag(s, snags[i][0], snags[i][1], snags[i][2], Blocks.BASALT, log);
		for (int i = 0; i < 11; i++) {
			double a = grain.at(i, 34) * Math.PI * 2, away = kind.radius + 2.5 + grain.at(i, 35) * 11;
			int x = (int) Math.round(Math.cos(a) * away), z = (int) Math.round(Math.sin(a) * away);
			if (taken(x, z)) continue;
			Scenery.boulder(s, x, z, i < 4 ? 1.9 : 1.1, STONES);
		}
		if (bare) for (int i = 0; i < 14; i++) {
			double a = grain.at(i, 36) * Math.PI * 2, away = kind.radius + 5 + grain.at(i, 37) * 12;
			int x = (int) Math.round(Math.cos(a) * away), z = (int) Math.round(Math.sin(a) * away);
			if (!taken(x, z)) s.rest(x, 0, z, Blocks.DEAD_BUSH);
		}
	}

	/** Where the camp needs the room. */
	private boolean taken(int x, int z) {
		return Math.abs(x) < 5 || Math.abs(z) < 5 || x > 4 && z > 11 || x < -13 && z > 10 || Math.max(Math.abs(x), Math.abs(z)) > (whole ? FENCE : s.within()) - 2;
	}

	// ------------------------------------------------------------------------------------------------ the camp

	/** Two ruts to the gate, and what boots made of the ground behind it. */
	private void road() {
		for (int z = END + 2; z <= 32; z++) for (int x = -3; x <= 3; x++) {
			double bend = z > FENCE ? Math.pow((z - FENCE) / 10.0, 2) * 3 : 0;
			int px = (int) Math.round(x + bend);
			boolean rut = Math.abs(x) == 2 || Math.abs(x) == 1 && grain.at(px, 41, z) < 0.3;
			if (rut ? grain.at(px, 42, z) < 1.1 - (z - FENCE) * 0.06 : grain.at(px, 42, z) < (z < FENCE ? 0.75 : 0.35)) s.soil(px, z, rut ? Blocks.PACKED_MUD : Blocks.GRAVEL, Blocks.DIRT);
			s.clear(px, z);
		}
	}

	private void fence() {
		for (int side = 0; side < 4; side++) for (int i = -FENCE; i < FENCE; i++) {
			int x = side == 0 ? i : side == 1 ? FENCE : side == 2 ? -i : -FENCE, z = side == 0 ? -FENCE : side == 1 ? i : side == 2 ? FENCE : -i;
			boolean gate = z == FENCE && Math.abs(x) <= 3;
			// The furrow went right through that corner.
			if (gate || along(x, z) > 12 && across(x, z) < 4.5) continue;
			boolean post = Math.floorMod(i + FENCE, 13) % 6 == 0 && Math.floorMod(i + FENCE, 13) < 12 || z == FENCE && Math.abs(x) == 4;
			for (int y = 0; y < 3; y++) s.rest(x, y, z, post ? Blocks.POLISHED_DEEPSLATE_WALL : Blocks.IRON_BARS);
			if (post && z == FENCE && Math.abs(x) == 4) s.rest(x, 3, z, Blocks.LANTERN);
		}
		for (int side = -1; side <= 1; side += 2) {
			// What bars the way to cars, and lets people through.
			for (int i = 2; i <= 4; i++) s.rest(side * i, 0, FENCE + 2 + (i & 1), Blocks.CONCRETE_SLAB.pick((i & 1) == 0 ? DyeColor.YELLOW : DyeColor.BLACK));
		}
	}

	private void lamps() {
		int[][] masts = whole ? new int[][] {{-22, -14}, {14, -21}, {23, 6}, {-23, 7}} : new int[][] {{-21, -13}, {13, -20}, {21, 6}, {-21, 6}};
		for (int[] at : masts) mast(at[0], at[1]);
	}

	/** Taller than the tunnels, and turned towards the hammer. */
	private void mast(int x, int z) {
		boolean east = Math.abs(x) > Math.abs(z);
		int in = east ? -Integer.signum(x) : -Integer.signum(z);
		int base = s.feet(x, z);
		for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) s.land(x + i, z + j, base, 1);
		for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) if (i == 0 || j == 0) s.rest(x + i, 0, z + j, i == 0 && j == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE_SLAB);
		for (int y = base; y <= base + 9; y++) s.put(x, y, z, y < base + 3 ? Blocks.POLISHED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE_WALL);
		// The lamps are held from behind, by plates no thicker than they need to be.
		Direction back = east ? in < 0 ? Direction.EAST : Direction.WEST : in < 0 ? Direction.SOUTH : Direction.NORTH;
		BlockState plate = Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, back).setValue(TrapDoorBlock.OPEN, true);
		for (int i = -1; i <= 1; i++) for (int y = base + 8; y <= base + 9; y++) {
			int px = east ? x : x + i, pz = east ? z + i : z;
			if (i != 0) s.put(px, y, pz, plate);
			s.put(px + (east ? in : 0), y, pz + (east ? 0 : in), Blocks.SEA_LANTERN);
			if (y == base + 9) s.put(px + (east ? in : 0), y + 1, pz + (east ? 0 : in), Blocks.POLISHED_DEEPSLATE_SLAB);
		}
		// What the lamps throw on the ground, further than the light of a block goes.
		for (int away = 5; away <= 11; away += 6) for (int side = -4; side <= 4; side += 8) beam(east ? x + in * away : x + side, east ? z + side : z + in * away);
	}

	/** The land there is lit: nothing to see but the light. */
	private void beam(int x, int z) {
		if (Math.max(Math.abs(x), Math.abs(z)) < FENCE && s.resting(x, 2, z) == null && s.get(x, s.feet(x, z) + 2, z) == null) s.rest(x, 2, z, Blocks.LIGHT);
	}

	/** Flat, at the height the land has there, and back to the land around it. */
	private int pad(int x0, int z0, int x1, int z1, Block floor) {
		int[] heights = new int[(x1 - x0 + 1) * (z1 - z0 + 1)];
		int n = 0;
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) heights[n++] = (int) Math.round(s.before(x, z));
		java.util.Arrays.sort(heights);
		int level = heights[heights.length / 2];
		for (int x = x0 - 4; x <= x1 + 4; x++) for (int z = z0 - 4; z <= z1 + 4; z++) {
			int out = Math.max(Math.max(x0 - x, x - x1), Math.max(z0 - z, z - z1));
			if (Math.hypot(x, z) > kind.radius + 1.5 || out <= 0) s.land(x, z, level, out <= 1 ? 1 : 1 - (out - 1) / 4.0);
			if (out <= 0) {
				if (floor != null) s.soil(x, z, floor, Blocks.DIRT);
				s.clear(x, z);
			}
		}
		return level;
	}

	/** Where they measure what they do not understand. Its door looks at the hammer. */
	private void tent() {
		int x0 = 15, x1 = 21, z0 = 14, z1 = 21, y = pad(x0, z0, x1, z1, Blocks.SMOOTH_STONE), mid = (x0 + x1) / 2;
		s.air(x0, y, z0, x1, y + 5, z1);
		for (int z = z0; z <= z1; z++) {
			boolean frame = z == z0 || z == z1 || z == z0 + 4;
			for (int side = -1; side <= 1; side += 2) {
				Direction in = side < 0 ? Direction.EAST : Direction.WEST;
				s.put(mid + side * 3, y, z, CLOTH);
				s.put(mid + side * 3, y + 1, z, frame ? CLOTH : SHEET);
				s.put(mid + side * 4, y + 2, z, Scenery.steps(Blocks.WOOL_STAIRS.pick(DyeColor.WHITE), in));
				s.put(mid + side * 3, y + 2, z, Scenery.stepsUpsideDown(Blocks.WOOL_STAIRS.pick(DyeColor.WHITE), in.getOpposite()));
				s.put(mid + side * 3, y + 3, z, Scenery.steps(Blocks.WOOL_STAIRS.pick(frame ? DyeColor.LIGHT_GRAY : DyeColor.WHITE), in));
				s.put(mid + side * 2, y + 3, z, Scenery.stepsUpsideDown(Blocks.WOOL_STAIRS.pick(DyeColor.WHITE), in.getOpposite()));
				s.put(mid + side * 2, y + 4, z, Scenery.steps(Blocks.WOOL_STAIRS.pick(frame ? DyeColor.LIGHT_GRAY : DyeColor.WHITE), in));
				s.put(mid + side, y + 4, z, CLOTH);
				s.put(mid + side, y + 5, z, Blocks.WOOL_SLAB.pick(frame ? DyeColor.LIGHT_GRAY : DyeColor.WHITE));
			}
			s.put(mid, y + 5, z, frame ? Blocks.WOOL.pick(DyeColor.LIGHT_GRAY) : CLOTH);
			if (z == z1) for (int x = mid - 2; x <= mid + 2; x++) for (int up = 0; up <= (Math.abs(x - mid) == 2 ? 2 : 3); up++) s.put(x, y + up, z, CLOTH);
		}
		for (int side = -1; side <= 1; side += 2) for (int up = 0; up < 3; up++) s.put(mid + side * 2, y + up, z0, CLOTH);
		s.put(mid, y + 4, z0 + 1, lantern());
		s.put(mid, y + 4, z1 - 2, lantern());
		// Tables along both sides, and the instruments.
		for (int z = z0 + 2; z < z1; z++) for (int side = -1; side <= 1; side += 2) if (side > 0 || z > z0 + 3) s.put(mid + side * 2, y, z, Scenery.upper(Blocks.SMOOTH_STONE_SLAB));
		s.put(mid + 2, y + 1, z0 + 2, Blocks.BREWING_STAND);
		s.put(mid + 2, y + 1, z0 + 4, Blocks.DAYLIGHT_DETECTOR);
		s.put(mid + 2, y + 1, z0 + 5, Blocks.LIGHTNING_ROD.waxed().unaffected());
		s.put(mid + 2, y, z0 + 3, Blocks.LODESTONE);
		s.put(mid + 2, y, z1 - 1, Blocks.CARTOGRAPHY_TABLE);
		s.put(mid - 2, y, z0 + 4, Blocks.LOOM);
		s.put(mid - 2, y + 1, z0 + 5, Blocks.COMPARATOR);
		s.put(mid - 2, y + 1, z0 + 6, Blocks.DECORATED_POT);
		s.put(mid, y, z1 - 1, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.NORTH).setValue(LecternBlock.HAS_BOOK, true));
		s.then(mid, y, z1 - 1, Touches.book("camp_log", "P. Coulson", 5));
		s.put(mid + 1, y, z1 - 1, screen());
		s.put(mid - 1, y, z1 - 1, screen());
		s.put(mid - 2, y, z1 - 1, Blocks.BARREL);
		s.then(mid - 2, y, z1 - 1, Touches.loot("shield_camp"));
	}

	private static BlockState lantern() {
		return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
	}

	private static BlockState screen() {
		return Blocks.OBSERVER.defaultBlockState().setValue(net.minecraft.world.level.block.ObserverBlock.FACING, Direction.NORTH);
	}

	/** They let everybody in. Fewer of them where the camp has just begun, or has had enough. */
	private void guards() {
		guard(3, 0, whole ? FENCE - 2 : END + 2, true, 3);
		guard(4, DECK, 0, false, 3);
		if (kind != Kind.STORM) guard(18, 0, 16, true, 3);
		if (kind != Kind.SITE) guard(-20, 0, 15, true, 4);
	}

	private void guard(int x, int y, int z, boolean resting, int radius) {
		Sketch.Touch touch = Touches.somebody(level -> new ShieldAgent(StoryEntities.SHIELD_AGENT, level), agent -> agent.guards(agent.blockPosition(), radius));
		if (resting) s.thenResting(x, y, z, touch);
		else s.then(x, y, z, touch);
	}

	private static final String[] EAGLE = {"#.....#", "###.###", ".#####.", "..###..", "...#..."};

	/** A container of theirs, its eagle towards the road. */
	private void post() {
		int x0 = -23, x1 = -16, z0 = 13, z1 = 21, y = pad(x0, z0, x1, z1, Blocks.SMOOTH_STONE);
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int up = -1; up <= 5; up++) {
			boolean wall = x == x0 || x == x1 || z == z0 || z == z1, corner = (x == x0 || x == x1) && (z == z0 || z == z1);
			s.put(x, y + up, z, up == -1 || up == 5 ? GREY : corner ? GREY : !wall ? Blocks.AIR : WHITE);
		}
		for (int row = 0; row < 5; row++) for (int i = 0; i < 7; i++) s.put(x1, y + 4 - row, z0 + 1 + i, EAGLE[row].charAt(i) == '#' ? NAVY : WHITE);
		// The door, in the side that looks north, and narrow windows.
		s.air(x0 + 3, y, z0, x0 + 4, y + 2, z0);
		for (int z = z0 + 2; z <= z1 - 2; z++) if ((z - z0) % 4 != 0) s.put(x0, y + 2, z, SHEET);
		for (int x = x0 + 1; x < x1; x += 5) s.put(x, y + 5, z0 + 4, Blocks.SEA_LANTERN);
		s.put(x0 + 3, y + 5, z1 - 2, Blocks.SEA_LANTERN);
		for (int x = x0; x <= x1; x += x1 - x0) for (int z = z0; z <= z1; z++) s.put(x, y + 6, z, Blocks.POLISHED_DEEPSLATE_SLAB);
		// Camp beds, lockers, the table where they plan.
		for (int z = z0 + 2; z <= z1 - 2; z += 2) {
			s.put(x0 + 1, y, z, Scenery.steps(Blocks.WOOL_STAIRS.pick(DyeColor.GRAY), Direction.WEST));
			s.put(x0 + 2, y, z, Blocks.WOOL_SLAB.pick(DyeColor.GRAY));
		}
		BlockState locker = Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.WEST).setValue(TrapDoorBlock.OPEN, true);
		for (int z = z1 - 3; z < z1; z++) for (int up = 0; up < 2; up++) {
			s.put(x1 - 1, y + up, z, GREY);
			s.put(x1 - 2, y + up, z, locker);
		}
		s.put(x0 + 3, y, z1 - 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		s.then(x0 + 3, y, z1 - 1, Touches.loot("shield_camp"));
		s.put(x1 - 1, y, z0 + 2, Blocks.CARTOGRAPHY_TABLE);
		s.put(x1 - 1, y, z0 + 3, Blocks.SMITHING_TABLE);
		s.put(x0 + 4, y, z1 - 1, Blocks.CRAFTING_TABLE);
		s.put(x0 + 5, y, z1 - 1, Blocks.FURNACE.defaultBlockState());
		// The aerial.
		for (int up = 6; up <= 10; up++) s.put(x0 + 1, y + up, z1 - 1, up == 10 ? Blocks.LIGHTNING_ROD.waxed().unaffected() : Blocks.IRON_BARS);
	}

	/** One of their black cars, by the gate. */
	private void car() {
		int x0 = 7, z0 = 17, y = pad(x0, z0, x0 + 2, z0 + 5, null);
		for (int z = z0; z <= z0 + 5; z++) for (int x = x0; x <= x0 + 2; x++) {
			boolean side = x != x0 + 1, wheel = side && (z == z0 + 1 || z == z0 + 4), end = z == z0 || z == z0 + 5;
			s.put(x, y, z, wheel ? Blocks.COAL_BLOCK.defaultBlockState() : end && side ? (z == z0 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.REDSTONE_BLOCK).defaultBlockState() : BLACK.defaultBlockState());
			if (z == z0) s.put(x, y + 1, z, Blocks.CONCRETE_SLAB.pick(DyeColor.BLACK));
			else if (z == z0 + 1) s.put(x, y + 1, z, Scenery.steps(Blocks.CONCRETE_STAIRS.pick(DyeColor.BLACK), Direction.SOUTH));
			else s.put(x, y + 1, z, side && z == z0 + 4 || end ? BLACK : Blocks.STAINED_GLASS.pick(DyeColor.GRAY));
			if (z > z0 + 1) s.put(x, y + 2, z, Blocks.CONCRETE_SLAB.pick(DyeColor.BLACK));
		}
	}

	// ------------------------------------------------------------------------------------------------ the tunnels

	/** One arm: a is how far from the hammer, b across it. */
	private record Arm(Sketch s, Direction out) {
		int x(int a, int b) {
			return out.getStepX() * a + out.getClockWise().getStepX() * b;
		}

		int z(int a, int b) {
			return out.getStepZ() * a + out.getClockWise().getStepZ() * b;
		}

		void put(int a, int y, int b, BlockState state) {
			s.put(x(a, b), y, z(a, b), state);
		}

		void put(int a, int y, int b, Block block) {
			put(a, y, b, block.defaultBlockState());
		}

		BlockState get(int a, int y, int b) {
			return s.get(x(a, b), y, z(a, b));
		}

		/** The way one goes to the middle of the tunnel, from that side of it. */
		Direction in(int b) {
			return b < 0 ? out.getClockWise() : out.getCounterClockWise();
		}
	}

	private boolean has(Direction out) {
		return kind != Kind.SITE || out == Direction.SOUTH || out == Direction.WEST;
	}

	private void tunnels() {
		for (Direction out : List.of(Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST)) if (has(out)) tunnel(new Arm(s, out), kind == Kind.STORM && out == Direction.EAST);
	}

	private void tunnel(Arm arm, boolean down) {
		for (int a = HUB + 1; a <= END; a++) {
			boolean rib = (a - HUB) % 4 == 0 || a == END;
			// The storm took the middle of that one: its floor still holds in places.
			double torn = down ? 1.3 - Math.abs(a - 11.5) / 5 : 0;
			for (int b = -2; b <= 2; b++) {
				boolean side = Math.abs(b) == 2;
				if (grain.at(arm.x(a, b), 51, arm.z(a, b)) > torn - 0.35) arm.put(a, DECK - 1, b, side ? GREY : rib ? PALE : Blocks.SMOOTH_STONE);
				for (int y = DECK; y <= DECK + 3; y++) {
					boolean roof = y == DECK + 3;
					if (!side && !roof) {
						arm.put(a, y, b, Blocks.AIR);
						continue;
					}
					// What held it went first.
					BlockState held = side ? arm.get(a, y - 1, b) : arm.get(a, y, b - 1);
					if (torn > 0 && (held == null || held.isAir()) || grain.at(arm.x(a, b), 52 + y, arm.z(a, b)) < torn) continue;
					if (roof && side) arm.put(a, y, b, Scenery.steps(Blocks.CONCRETE_STAIRS.pick(rib ? DyeColor.LIGHT_GRAY : DyeColor.WHITE), arm.in(b)));
					else if (roof) arm.put(a, y, b, b == 0 && (a - HUB) % 4 == 2 ? Blocks.SEA_LANTERN : rib ? PALE : WHITE);
					else arm.put(a, y, b, rib ? PALE : y == DECK ? WHITE : SHEET);
				}
				// On legs above the bowl.
				if (side && rib) for (int y = DECK - 2; y >= s.feet(arm.x(a, b), arm.z(a, b)); y--) arm.put(a, y, b, Blocks.POLISHED_DEEPSLATE_WALL);
			}
			if (down && torn > 0.4) for (int b = -3; b <= 3; b++) if (grain.at(arm.x(a, b), 61, arm.z(a, b)) < 0.3) s.rest(arm.x(a, b), 0, arm.z(a, b), grain.pick(List.of(WHITE, PALE, Blocks.CONCRETE_SLAB.pick(DyeColor.WHITE), Blocks.IRON_BARS), arm.x(a, b), 62, arm.z(a, b)));
		}
		// Up or down to the land, whatever its height, without a step too high.
		double land = 0;
		for (int b = -1; b <= 1; b++) land += s.before(arm.x(END + 5, b), arm.z(END + 5, b)) / 3;
		int run = Math.min(Math.min(FENCE, s.within()) - END - 1, (int) Math.ceil(Math.abs(DECK - land) * 1.5) + 1);
		for (int a = END + 1; a <= END + run; a++) for (int b = -3; b <= 3; b++) {
			if (arm.out == Direction.SOUTH || a < FENCE - 1) {
				double feet = Mth.lerp((a - END) / (run + 1.0), DECK, land);
				s.land(arm.x(a, b), arm.z(a, b), feet, Math.abs(b) <= 2 ? 1 : 0.5);
				if (Math.abs(b) <= 1) s.soil(arm.x(a, b), arm.z(a, b), grain.at(a, 63, b) < 0.6 ? Blocks.GRAVEL : Blocks.PACKED_MUD, Blocks.DIRT);
			}
		}
	}

	/** Around the hammer, open to the sky it waits for, with stairs that go down to it. */
	private void hub() {
		for (int x = -HUB; x <= HUB; x++) for (int z = -HUB; z <= HUB; z++) {
			int out = Math.max(Math.abs(x), Math.abs(z)), corner = Math.min(Math.abs(x), Math.abs(z));
			if (out <= 2) continue;
			boolean pillar = out == HUB && (corner == HUB || corner == 2), door = out == HUB && corner <= 1 && has(side(x, z));
			// Four lamps under its edge look down at the hammer.
			s.put(x, DECK - 1, z, out == HUB ? GREY : out == 3 && corner == 0 ? Blocks.SEA_LANTERN : out == 3 ? PALE : Blocks.SMOOTH_STONE);
			for (int y = DECK; y <= DECK + 4; y++) {
				if (y == DECK + 4) {
					if (out > 3) s.put(x, y, z, out == HUB ? Scenery.steps(Blocks.CONCRETE_STAIRS.pick(DyeColor.WHITE), side(x, z).getOpposite()) : (x + z) % 3 == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : WHITE.defaultBlockState());
					else s.put(x, y, z, Scenery.steps(Blocks.CONCRETE_STAIRS.pick(DyeColor.LIGHT_GRAY), side(x, z)));
				} else if (out == HUB) s.put(x, y, z, pillar ? PALE : door && y < DECK + 3 ? Blocks.AIR : y == DECK || y == DECK + 3 ? WHITE : SHEET);
				else s.put(x, y, z, out == 3 && corner == 3 ? PALE : out == 3 && y == DECK && !(x == -2 && z == -3) ? Blocks.IRON_BARS : Blocks.AIR);
			}
			if (pillar && corner == HUB) for (int y = DECK - 2; y >= s.feet(x, z); y--) s.put(x, y, z, Blocks.POLISHED_DEEPSLATE_WALL);
		}
		// Down along the four sides of the opening, from its north-west corner.
		int[][] ring = {{-2, -2}, {-1, -2}, {0, -2}, {1, -2}, {2, -2}, {2, -1}, {2, 0}, {2, 1}, {2, 2}, {1, 2}, {0, 2}, {-1, 2}, {-2, 2}, {-2, 1}, {-2, 0}, {-2, -1}};
		for (int i = 0, y = DECK - 1; y >= -kind.deep; i++) {
			int[] at = ring[i % ring.length], next = ring[(i + 1) % ring.length];
			boolean landing = Math.abs(at[0]) == 2 && Math.abs(at[1]) == 2;
			if (landing) {
				int ox = Integer.signum(at[0]), oz = Integer.signum(at[1]);
				s.put(at[0], y, at[1], PALE);
				// Held from above: nothing stands between the hammer and whoever comes down.
				if (y < DECK - 1 && y >= s.feet(at[0], at[1])) {
					for (int[] more : new int[][] {{1, 0}, {0, 1}, {1, 1}}) s.put(at[0] + ox * more[0], y, at[1] + oz * more[1], PALE);
					for (int up = y + 1; up < DECK - 1; up++) s.put(at[0] + ox, up, at[1] + oz, Blocks.IRON_CHAIN);
				}
				continue;
			}
			s.put(at[0], y, at[1], Scenery.steps(Blocks.CONCRETE_STAIRS.pick(DyeColor.LIGHT_GRAY), Direction.getApproximateNearest(at[0] - next[0], 0, at[1] - next[1])));
			y--;
		}
	}

	private static Direction side(int x, int z) {
		return Math.abs(x) > Math.abs(z) ? x > 0 ? Direction.EAST : Direction.WEST : z > 0 ? Direction.SOUTH : Direction.NORTH;
	}

	/** It took the rock with it, and stands a little above the floor. */
	private void rock(BlockState hammer) {
		int y = -kind.deep;
		s.put(0, y - 1, 0, Blocks.BLACKSTONE);
		s.put(0, y, 0, Blocks.COBBLED_DEEPSLATE);
		s.put(0, y + 1, 0, hammer);
		s.put(0, y + 3, 0, Blocks.LIGHT);
		for (Direction way : Direction.Plane.HORIZONTAL) if (way != Direction.SOUTH) s.put(way.getStepX(), y, way.getStepZ(), Scenery.steps(Blocks.COBBLED_DEEPSLATE_STAIRS, way.getOpposite()));
		s.put(0, y, 1, Blocks.COBBLED_DEEPSLATE_SLAB);
	}

	/** Where the hammer is, from the middle. */
	static BlockPos hammer(Kind kind) {
		return new BlockPos(0, 1 - kind.deep, 0);
	}
}
