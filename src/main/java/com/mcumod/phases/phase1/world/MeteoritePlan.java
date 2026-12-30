package com.mcumod.phases.phase1.world;

import com.mcumod.core.world.Grain;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.Scenery;
import com.mcumod.core.world.Sketch;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.RailShape;

/**
 * Where a piece of vibranium came down, long ago: the furrow it ploughed, wider and deeper to the end, the earth it pushed in front, and
 * the rock itself, nose down and split in two. What is inside it runs away through the ground in veins that thin out. Everything burnt, and
 * everything grew again, some of it otherwise.
 *
 * <p>One walks into the split from the furrow, and down to the heart. From the other side a miner dug his way to it, and left.
 *
 * <p>The furrow comes from the north-west; the split runs from north to south; the gallery is in the east.
 */
final class MeteoritePlan {

	enum Kind {
		/** Two halves that lean apart. */
		RIVEN(4.8, 4, 0.45, 9, 0.5),
		/** The biggest: one half lost its top, and the ground has not healed yet. */
		SHATTERED(5.2, 4, 0.6, 12, 0.22),
		/** The smallest and the oldest: moss on it, trees around, a split one has to look for. */
		OVERGROWN(4.3, 3, 0.3, 6, 0.85);

		/** Half of the rock, how far its halves are from one another and from upright, and how much grew again since. */
		final double radius, apart, lean, old;
		/** How deep it lies. */
		final int deep;

		Kind(double radius, int deep, double apart, double lean, double old) {
			this.radius = radius;
			this.deep = deep;
			this.apart = apart;
			this.lean = Math.toRadians(lean);
			this.old = old;
		}
	}

	/** Between the two blocks one walks on in the split; its middle from north to south; that of the heart. */
	private static final double SPLIT = 3.5;
	private static final int MIDDLE = 3, HEART = 6;
	/** The drift of the miner: its middle, and the first of the two blocks of its stair. */
	private static final int DRIFT = HEART, STAIR = 17;
	/** How many beasts it draws. */
	static final int BEASTS = 3;

	private static final List<Block> STONES = List.of(Blocks.TUFF, Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE, Blocks.SMOOTH_BASALT);

	private final Sketch s;
	private final Kind kind;
	/** What one came for, and the light that runs in the stone. */
	private final Block ore, vein;
	private final Grain grain;
	private final boolean bare;
	/** Where feet are in the heart and in the gallery. */
	private final int floor;
	private final double[][] facets = new double[20][];
	private final Set<BlockPos> dug = new HashSet<>();
	/** Where a vein comes to the day: nothing grows on it. */
	private final Set<BlockPos> seeps = new HashSet<>();

	private MeteoritePlan(Sketch s, Kind kind, Block ore, Block vein) {
		this.s = s;
		this.kind = kind;
		this.ore = ore;
		this.vein = vein;
		this.grain = s.grain.of(3);
		this.bare = s.ground.cover() == Ground.Cover.SAND || s.ground.cover() == Ground.Cover.RED_SAND;
		this.floor = floor(kind);
		for (int i = 0; i < facets.length; i++) {
			double up = 1 - (i + 0.5) * 2 / facets.length, flat = Math.sqrt(1 - up * up), turn = i * 2.39996 + grain.at(i, 1) * 0.5;
			facets[i] = new double[] {Math.cos(turn) * flat, up, Math.sin(turn) * flat, kind.radius * (0.84 + grain.at(i, 2) * 0.2)};
		}
	}

	static Kind kind(Sketch s) {
		return Kind.values()[(int) (s.grain.at(5, 5, 5) * Kind.values().length)];
	}

	static int floor(Kind kind) {
		return -kind.deep - 5;
	}

	/** @return where something may take root right beside the rock, the best places first */
	static List<BlockPos> draw(Sketch s, Kind kind, Block ore, Block vein) {
		MeteoritePlan plan = new MeteoritePlan(s, kind, ore, vein);
		plan.land();
		plan.veins();
		plan.rock();
		plan.heart();
		plan.gallery();
		plan.walls();
		plan.debris();
		plan.trees();
		List<BlockPos> beside = plan.beside();
		plan.growth(new HashSet<>(beside));
		// The last ones are for those that come and lie down there.
		for (BlockPos spot : beside.subList(Math.max(0, beside.size() - BEASTS), beside.size())) s.thenResting(spot.getX(), 0, spot.getZ(), MeteoriteLife::beast);
		return beside.subList(0, Math.max(0, beside.size() - BEASTS));
	}

	// ------------------------------------------------------------------------------------------------ the land

	/** Where the furrow is at that moment of the fall, from 0 to 1. */
	private static double[] fall(double t) {
		double a = (1 - t) * (1 - t), b = 2 * t * (1 - t), c = t * t;
		return new double[] {-31 * a - 5 * b + SPLIT * c, -30 * a - 21 * b - 2 * c};
	}

	private static final int SIDE = Sketch.REACH * 2 + 1;
	/** They all fell the same way: worked out once, for this was most of the time it takes to draw one. */
	private static final double[][] NEAREST = new double[SIDE * SIDE][];

	static {
		for (int i = 0; i < NEAREST.length; i++) NEAREST[i] = measured(i % SIDE - Sketch.REACH, i / SIDE - Sketch.REACH);
	}

	/** Which moment passes the nearest, and how far. */
	private static double[] nearest(int x, int z) {
		return Math.abs(x) > Sketch.REACH || Math.abs(z) > Sketch.REACH ? measured(x, z) : NEAREST[(z + Sketch.REACH) * SIDE + x + Sketch.REACH];
	}

	private static double[] measured(int x, int z) {
		double best = Double.MAX_VALUE, at = 0;
		for (int i = 0; i <= 90; i++) {
			double[] p = fall(i / 90.0);
			double far = Math.hypot(p[0] - x, p[1] - z);
			if (far < best) {
				best = far;
				at = i / 90.0;
			}
		}
		return new double[] {at, best};
	}

	private double furrow(double t) {
		return Mth.lerp(Math.pow(t, 1.3), 1.4, kind.radius + 0.6);
	}

	/** From 0, where it is all burnt, to 1, where nothing happened. */
	private double spared(int x, int z) {
		double[] near = nearest(x, z);
		return Math.min(Math.hypot(x - SPLIT, z - MIDDLE) / (kind.radius + 11), near[1] / (furrow(near[0]) + 4.5) * 0.8 + (1 - near[0]) * 0.35);
	}

	/** Green comes back by patches, from the edges, and last where it burnt the most. */
	private boolean green(int x, int z, double spared) {
		return grain.patch(x + 60, z, 4.5) * 0.75 + grain.at(x, 3, z) * 0.12 + spared * 0.28 > 1.02 - kind.old * 0.62;
	}

	private void land() {
		double r = kind.radius;
		List<Block> burnt = bare
				? List.of(Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.TUFF, s.ground.cover() == Ground.Cover.SAND ? Blocks.SANDSTONE : Blocks.TERRACOTTA)
				: List.of(Blocks.SMOOTH_BASALT, Blocks.TUFF, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.COARSE_DIRT);
		for (int x = -32; x <= 32; x++) for (int z = -32; z <= 32; z++) {
			double before = s.before(x, z), away = Math.hypot(x - SPLIT, z - MIDDLE), near[] = nearest(x, z), t = near[0], wide = furrow(t);
			double rough = (grain.patch(x, z, 3) - 0.5) * 0.9, wanted = before, weight = 0;
			// The earth it pushed: most of it in front, none where it came from.
			double front = Math.max(0, (z - MIDDLE) / Math.max(1, away)), high = (1.5 + 1.7 * front) * (1 - 0.3 * kind.old), edge = r + 5;
			if (away > edge && away < edge + 9) {
				double out = away - edge;
				wanted = before + high * Math.exp(-out * out / 14) + rough * Math.exp(-out / 4);
				weight = Mth.clamp((edge + 9 - away) / 4, 0, 1);
			}
			double start = Mth.clamp(t * 9, 0, 1);
			if (near[1] >= wide && near[1] < wide + 4.5 && t < 0.97) {
				double bank = Math.max(0, 1 - Math.abs(near[1] - wide - 1.6) / 2.6) * start * Mth.lerp(t, 0.9, 2.1 - 0.5 * kind.old);
				if (weight == 0 || before + bank + rough * start > wanted) {
					wanted = Math.max(wanted, before + bank + rough * start * 0.7);
					weight = Math.max(weight, Mth.clamp(bank * 3, 0, 1));
				}
			}
			boolean ploughed = near[1] < wide && t > 0;
			if (ploughed) {
				// Along the land at first, then down to where it stopped.
				double end = Math.pow(t, 2.2), deep = Mth.lerp(end, before - Mth.lerp(Math.pow(t, 0.8), 0.7, kind.deep), -kind.deep);
				double dug = Mth.lerp(Math.pow(near[1] / wide, 3), deep, Math.max(deep, before + 0.4 * start));
				wanted = away < edge && away > edge - 1 ? Math.min(wanted, dug) : dug;
				weight = Math.max(weight, start);
			}
			if (away <= edge) {
				double up = Math.pow(Mth.clamp((away - r + 0.5) / 5.5, 0, 1), 1.4), bowl = Mth.lerp(up, -kind.deep, before + high);
				wanted = ploughed ? Math.min(wanted, bowl) : bowl;
				weight = 1;
			}
			if (Math.abs(x - SPLIT) < 3 && z > MIDDLE - r - 4 && z < MIDDLE + r) {
				wanted = -kind.deep;
				weight = 1;
			}
			if (weight > 0) s.land(x, z, wanted, weight);
			if (away < r + 12 || near[1] < wide + 4) s.clear(x, z);
			double spared = spared(x, z);
			if (spared > 1) continue;
			boolean green = green(x, z, spared);
			if (green && !bare) {
				if (away < r + 5 || kind.old > 0.6 && grain.patch(x, z + 60, 3) > 0.6) s.soil(x, z, Blocks.MOSS_BLOCK, Blocks.DIRT);
				else if (weight > 0) s.soil(x, z, Blocks.GRASS_BLOCK, Blocks.DIRT);
			} else if (!green && spared + grain.at(x, 4, z) * 0.25 < 1) s.soil(x, z, Scenery.blend(grain, x, z, spared, burnt), bare ? Blocks.SMOOTH_BASALT : spared < 0.4 ? Blocks.TUFF : Blocks.COARSE_DIRT);
		}
	}

	/** What leaked from it, further and thinner, and most of all back along its way. */
	private void veins() {
		int arms = 7;
		for (int i = 0; i < arms; i++) {
			double way = (i + 0.2 + grain.at(i, 11) * 0.6) * Math.PI * 2 / arms;
			vein(SPLIT + Math.cos(way) * (kind.radius - 1), MIDDLE + Math.sin(way) * (kind.radius - 1), way, 10 + grain.at(i, 12) * 10, i * 100, 0);
		}
		for (int i = 0; i < 130; i++) {
			double t = 1 - i * 0.006, p[] = fall(t), bend = Math.sin(t * 21) * furrow(t) * 0.35;
			seep((int) Math.round(p[0] + bend), (int) Math.round(p[1] - bend * 0.4), 1 - t);
			if (grain.at(i, 13) < 0.05) vein(p[0] + bend, p[1], grain.at(i, 14) * 6.3, 5 + t * 5, 5000 + i, 1 - t);
		}
	}

	private void vein(double x, double z, double way, double length, int which, double from) {
		double turn = way;
		for (int i = 0; i < length; i++) {
			double far = Math.max(from, i / length);
			if (i % 3 == 0) turn = way + (grain.at(which + i, 15) - 0.5) * 1.5;
			for (int half = 0; half < 2; half++) {
				x += Math.cos(turn) * 0.5;
				z += Math.sin(turn) * 0.5;
				seep((int) Math.round(x), (int) Math.round(z), far);
			}
			if (i < length * 0.25 && from == 0) seep((int) Math.round(x + Math.sin(way)), (int) Math.round(z - Math.cos(way)), far);
			if (which < 1000 && i > 3 && grain.at(which + i, 16) < 0.2) vein(x, z, way + (grain.at(which + i, 17) < 0.5 ? -0.9 : 0.9), length * 0.45, which * 10 + 1000 + i, far + 0.2);
		}
	}

	private void seep(int x, int z, double far) {
		if (grain.at(x, 18, z) > 1.15 - far * 0.85) return;
		double roll = grain.at(x, 19, z);
		seeps.add(new BlockPos(x, 0, z));
		s.soil(x, z, roll < 0.6 - far * 0.25 ? vein : roll > 0.97 ? Blocks.CRYING_OBSIDIAN : roll > 0.85 ? Blocks.AMETHYST_BLOCK : Blocks.SMOOTH_BASALT, Blocks.TUFF);
	}

	// ------------------------------------------------------------------------------------------------ the rock

	/** How deep in the rock a point of its own is: across the split, up, along the split. Not above 0 inside. */
	private double body(double u, double v, double w) {
		double most = -100;
		for (double[] facet : facets) most = Math.max(most, u * facet[0] + v / 1.25 * facet[1] + w / 1.12 * facet[2] - facet[3]);
		return most + (grain.patch(u + w * 0.5 + 30, v + w * 0.7, 2.6) - 0.5) * 0.9;
	}

	/** In that half: how deep under its skin, how far behind the face of the split, then how high and how far along. Null outside. */
	private double[] half(int x, int y, int z, int side) {
		double nose = Math.toRadians(13), up = y - 2 + (side > 0 ? 1.1 : 0), along = z - MIDDLE;
		double v = up * Math.cos(nose) + along * Math.sin(nose), w = along * Math.cos(nose) - up * Math.sin(nose);
		double u = (x - SPLIT - side * kind.apart) * Math.cos(kind.lean) - side * (v + kind.radius) * Math.sin(kind.lean);
		double behind = side * u - 0.4 - (grain.patch(w + side * 9, v + 40, 3) - 0.3) * 0.9, skin = -body(u, v, w);
		if (skin <= 0 || behind <= 0) return null;
		// What it lost on that side lies next to it.
		if (kind == Kind.SHATTERED && side > 0 && v > 1.2 - u * 0.35 + (grain.patch(w, u + 70, 2) - 0.5)) return null;
		return new double[] {skin, behind, v, w};
	}

	private void rock() {
		int far = (int) Math.ceil(kind.radius * 1.2) + 4;
		for (int x = -far + 4; x <= far + 3; x++) for (int z = MIDDLE - far; z <= MIDDLE + far; z++) for (int y = -kind.deep - 2; y <= far + 1; y++) {
			for (int side = -1; side <= 1; side += 2) {
				double[] in = half(x, y, z, side);
				if (in == null || y < -kind.deep && Math.abs(x - SPLIT) < 3) continue;
				s.put(x, y, z, matter(in, x, y, z));
			}
		}
		// What one walks on is always open.
		for (int x = 3; x <= 4; x++) for (int z = MIDDLE - far; z < HEART; z++) for (int y = -kind.deep; y < -kind.deep + 4; y++) if (s.get(x, y, z) != null) s.put(x, y, z, Blocks.AIR);
		if (kind == Kind.SHATTERED) lost();
		grown(far);
	}

	private Block matter(double[] in, int x, int y, int z) {
		double skin = in[0], behind = in[1], v = in[2], w = in[3], roll = grain.at(x, y, z);
		// Cracks of light, on the faces of the split first, and a few that reach the outside.
		if (behind < 1.1) return Math.abs(grain.patch(w * 0.9 + 80, v + w * 0.4, 2.8) - 0.5) < 0.075 ? vein : roll < 0.4 ? Blocks.AMETHYST_BLOCK : roll < 0.46 ? Blocks.CRYING_OBSIDIAN : roll < 0.75 ? Blocks.SMOOTH_BASALT : Blocks.DEEPSLATE;
		if (skin < 1.1 && Math.abs(grain.patch(w + 20, v - w * 0.5 + x * 0.6, 4.5) - 0.5) < 0.045 - kind.old * 0.025) return roll < 0.75 ? vein : Blocks.AMETHYST_BLOCK;
		return stone(v + w * 0.35, w - v * 0.3, x, y, z);
	}

	/** Layers of another world, and what the fire made of its skin. */
	private Block stone(double across, double along, int x, int y, int z) {
		double layer = grain.patch(across * 1.5, along * 0.6 + 15, 2.4), roll = grain.at(x, y + 50, z);
		if (layer < 0.3) return roll < 0.75 ? Blocks.TUFF : Blocks.COBBLED_DEEPSLATE;
		if (layer < 0.5) return roll < 0.6 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE;
		if (layer < 0.72) return roll < 0.8 ? Blocks.SMOOTH_BASALT : Blocks.DEEPSLATE;
		return roll < 0.7 ? Blocks.BLACKSTONE : Blocks.SMOOTH_BASALT;
	}

	/** The top of the eastern half, on its side: one sees what it was made of. */
	private void lost() {
		int x0 = 14, z0 = MIDDLE - 5, base = s.feet(x0, z0);
		double k = kind.radius / 2.9;
		for (int x = x0 - 4; x <= x0 + 4; x++) for (int z = z0 - 4; z <= z0 + 4; z++) for (int y = -2; y <= 4; y++) {
			double u = x - x0 + y * 0.35, v = y - 0.6, w = z - z0;
			if (body(u * k, v * k, w * k) > 0 || u < -1.2) continue;
			boolean lit = Math.abs(grain.patch(w + 5, v + 90, 2.2) - 0.5) < 0.08;
			s.put(x, base + y, z, u < -0.2 ? lit ? vein : grain.at(x, y + 20, z) < 0.5 ? Blocks.AMETHYST_BLOCK : Blocks.SMOOTH_BASALT : stone(v + w * 0.4, w, x, y, z));
		}
	}

	/** Crystals in the split; moss, ivy and lichen where rain and time have been. */
	private void grown(int far) {
		for (int x = -far + 4; x <= far + 14; x++) for (int z = MIDDLE - far - 4; z <= MIDDLE + far; z++) for (int y = far + 5; y >= -kind.deep; y--) {
			if (solid(x, y, z)) {
				if (solid(x, y + 1, z) || Math.abs(x - SPLIT) < 1 || grain.patch(x + 11, z + 7, 3) < 1.08 - kind.old * 0.75) continue;
				if (!s.get(x, y, z).is(vein)) s.put(x, y, z, Blocks.MOSS_BLOCK);
				double roll = grain.at(x, y + 91, z);
				if (s.get(x, y + 1, z) == null && roll < 0.6) s.put(x, y + 1, z, roll < 0.25 ? Blocks.MOSS_CARPET : roll < 0.45 ? Blocks.SHORT_GRASS : roll < 0.52 ? Blocks.FERN : Blocks.ALLIUM);
				continue;
			}
			if (s.get(x, y, z) != null || (x == 3 || x == 4) && y < -kind.deep + 3) continue;
			double roll = grain.at(x, y + 90, z);
			for (Direction way : Direction.values()) {
				BlockState on = s.get(x + way.getStepX(), y + way.getStepY(), z + way.getStepZ());
				if (on == null || !on.isSolidRender()) continue;
				if (on.is(Blocks.AMETHYST_BLOCK) && roll < 0.13 && way != Direction.DOWN) {
					s.put(x, y, z, crystal(way.getOpposite(), roll < 0.05 ? 3 : 2));
					break;
				}
				if (way == Direction.UP && kind.old > 0.4 && roll < 0.1 + kind.old * 0.1 && s.get(x, y - 1, z) == null && !solid(x, y - 2, z) && y - 1 > s.feet(x, z)) {
					s.put(x, y, z, Blocks.CAVE_VINES_PLANT.defaultBlockState().setValue(CaveVines.BERRIES, roll < 0.08));
					s.put(x, y - 1, z, Blocks.CAVE_VINES.defaultBlockState().setValue(CaveVines.BERRIES, true));
					break;
				}
				if (way.getAxis().isHorizontal() && y >= s.feet(x, z) && grain.patch(x + z, y + 30, 2.5) > 1.05 - kind.old * 0.55) {
					s.put(x, y, z, (roll < 0.45 ? Blocks.GLOW_LICHEN : Blocks.VINE).defaultBlockState().setValue(MultifaceBlock.getFaceProperty(way), true));
					break;
				}
			}
		}
		if (kind == Kind.OVERGROWN) for (int y = far; y > 0; y--) if (solid(0, y, MIDDLE - 1)) {
			tree(0, y + 1, MIDDLE - 1, 3, 1);
			break;
		}
	}

	private static BlockState crystal(Direction out, int size) {
		return (size == 3 ? Blocks.AMETHYST_CLUSTER : Blocks.LARGE_AMETHYST_BUD).defaultBlockState().setValue(AmethystClusterBlock.FACING, out);
	}

	private boolean solid(int x, int y, int z) {
		BlockState there = s.get(x, y, z);
		return there != null && there.isSolidRender();
	}

	// ------------------------------------------------------------------------------------------------ under it

	private void dig(int x, int y, int z) {
		s.put(x, y, z, Blocks.AIR);
		dug.add(new BlockPos(x, y, z));
	}

	private void heart() {
		for (int x = -2; x <= 9; x++) for (int z = HEART - 5; z <= HEART + 5; z++) for (int y = floor; y <= floor + 4; y++) {
			double away = Math.pow((x - SPLIT) / 4.4, 2) + Math.pow((z - HEART) / 4.1, 2) + Math.pow((y - floor - 0.3) / 4.9, 2);
			if (away < 0.92 + (grain.patch(x + y * 0.6, z + 25 - y * 0.4, 2) - 0.5) * 0.45) dig(x, y, z);
		}
		// Down from the split, on what broke off it.
		for (int i = 0; i < 5; i++) for (int x = 3; x <= 4; x++) {
			int y = -kind.deep - 1 - i, z = MIDDLE - 3 + i;
			for (int up = y + 1; up < -kind.deep + (i < 4 ? 4 : 1); up++) dig(x, up, z);
			s.put(x, y, z, Scenery.steps(grain.at(x, y, 31) < 0.5 ? Blocks.COBBLED_DEEPSLATE_STAIRS : Blocks.TUFF_STAIRS, Direction.NORTH));
			dug.remove(new BlockPos(x, y, z));
			for (int down = y - 1; down >= floor - 1; down--) {
				s.put(x, down, z, Blocks.DEEPSLATE);
				dug.remove(new BlockPos(x, down, z));
			}
		}
		ore();
		// A thread of light on the floor, from the stair to the heart.
		for (int x = -2; x <= 9; x++) for (int z = HEART - 5; z <= HEART + 5; z++) if (dug.contains(new BlockPos(x, floor, z)) && s.get(x, floor - 1, z) == null) {
			boolean thread = Math.abs(x - SPLIT - Math.sin(z * 0.9) * 1.1) < 0.8;
			s.put(x, floor - 1, z, thread ? grain.at(x, 32, z) < 0.6 ? vein : Blocks.AMETHYST_BLOCK : grain.at(x, 33, z) < 0.5 ? Blocks.SMOOTH_BASALT : Blocks.DEEPSLATE);
		}
	}

	/** What holds the ore, from the floor to the roof, and the ore: no more of it than there ever was. */
	private void ore() {
		int z0 = HEART + 3;
		List<BlockPos> seen = new ArrayList<>();
		for (int x = 0; x <= 7; x++) for (int z = z0 - 3; z <= z0 + 2; z++) for (int y = floor - 1; y <= floor + 5; y++) {
			double waist = 1.3 + Math.pow(Math.abs(y - floor - 1.6) / 2.6, 2) * 0.9, away = Math.hypot(x - SPLIT, z - z0) + (grain.at(x, y, z) - 0.5) * 0.5;
			if (away > waist) continue;
			double roll = grain.at(x, y + 7, z);
			dug.remove(new BlockPos(x, y, z));
			s.put(x, y, z, roll < 0.42 ? vein : roll < 0.84 ? Blocks.AMETHYST_BLOCK : Blocks.CRYING_OBSIDIAN);
			if (z <= 9 && y >= floor && y <= floor + 3) seen.add(new BlockPos(x, y, z));
		}
		seen.removeIf(pos -> !dug.contains(pos.north()) && !dug.contains(pos.east()) && !dug.contains(pos.west()));
		seen.sort(Comparator.comparingDouble(pos -> grain.at(pos.getX(), pos.getY() + 60, pos.getZ()) + pos.getZ() * 0.2));
		int count = List.of(4, 5, 5, 6, 6).get((int) (grain.at(1, 34) * 5));
		for (BlockPos pos : seen.subList(0, Math.min(count, seen.size()))) s.put(pos.getX(), pos.getY(), pos.getZ(), ore);
		for (BlockPos pos : List.copyOf(dug)) {
			double roll = grain.at(pos.getX(), pos.getY() + 8, pos.getZ());
			if (roll > 0.2 || pos.getX() == 3 || pos.getX() == 4) continue;
			for (Direction way : Direction.values()) {
				BlockState on = s.get(pos.getX() + way.getStepX(), pos.getY() + way.getStepY(), pos.getZ() + way.getStepZ());
				if (on == null || !on.is(Blocks.AMETHYST_BLOCK)) continue;
				s.put(pos.getX(), pos.getY(), pos.getZ(), crystal(way.getOpposite(), roll < 0.1 ? 3 : 2));
				break;
			}
		}
	}

	private static final BlockState POST = Blocks.STRIPPED_OAK_LOG.defaultBlockState();

	/** Somebody looked for iron there, and found something else. */
	private void gallery() {
		int end = STAIR + 4, back = DRIFT + 5;
		for (int x = 7; x <= end; x++) for (int z = DRIFT - 1; z <= DRIFT + 1; z++) for (int y = floor; y <= floor + 2; y++) {
			if (x == end && grain.at(x, y, z) < 0.5) continue;
			if (s.get(x, y, z) == null || solid(x, y, z)) dig(x, y, z);
		}
		for (int x = 9; x <= 14; x++) for (int z = DRIFT + 2; z <= back; z++) for (int y = floor; y <= floor + 2; y++) if (z < back || x > 9 && x < 14 || y < floor + 2) dig(x, y, z);
		// Nothing of it shows where the land is lower than it should be.
		for (int x = 6; x <= end + 2; x++) for (int z = DRIFT - 3; z <= back + 2; z++) if (Math.hypot(x - SPLIT, z - MIDDLE) > kind.radius + 2 && s.feet(x, z) < floor + 6) s.land(x, z, floor + 6, 1);
		for (int x = 9; x <= end; x++) for (int z = DRIFT - 1; z <= back; z++) if (dug.contains(new BlockPos(x, floor, z))) {
			double roll = grain.at(x, 41, z);
			s.put(x, floor - 1, z, z > DRIFT + 1 ? roll < 0.7 ? Blocks.OAK_PLANKS : Blocks.COARSE_DIRT : roll < 0.4 ? Blocks.GRAVEL : roll < 0.7 ? Blocks.COARSE_DIRT : Blocks.TUFF);
		}
		for (int x = 8; x <= 16; x += 4) prop(x);
		for (int x = 9; x <= 18; x++) if (x == 15 || grain.at(x, 42) < 0.85) s.put(x, floor, DRIFT, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
		s.then(15, floor, DRIFT, MeteoriteLife::cart);
		stair();
		camp();
		// The end of it: what he broke his tools on.
		s.put(end - 1, floor, DRIFT - 1, Blocks.DAMAGED_ANVIL);
		s.put(end - 1, floor, DRIFT + 1, Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR));
		s.put(end - 2, floor + 2, DRIFT + 1, Blocks.COBWEB);
	}

	/** Two posts in the walls and a beam: what holds the roof. */
	private void prop(int x) {
		for (int y = floor; y <= floor + 2; y++) {
			s.put(x, y, DRIFT - 2, POST);
			s.put(x, y, DRIFT + 2, POST);
			dug.remove(new BlockPos(x, y, DRIFT + 2));
		}
		for (int z = DRIFT - 2; z <= DRIFT + 2; z++) s.put(x, floor + 3, z, Scenery.along(Blocks.STRIPPED_OAK_LOG, Direction.Axis.Z));
		for (int side = -1; side <= 1; side += 2) s.put(x, floor + 2, DRIFT + side, Scenery.stepsUpsideDown(Blocks.OAK_STAIRS, side < 0 ? Direction.NORTH : Direction.SOUTH));
	}

	/** Up to the day, however high it is there. */
	private void stair() {
		int covered = 0, top = DRIFT - 2;
		for (int i = 0; i < 26; i++) {
			int z = DRIFT - 2 - i, y = floor + i, land = Math.max(s.feet(STAIR, z), s.feet(STAIR + 1, z));
			if (y >= land) break;
			top = z;
			boolean open = y + 4 >= land;
			for (int x = STAIR; x <= STAIR + 1; x++) {
				s.put(x, y, z, Scenery.steps(Blocks.COBBLESTONE_STAIRS, Direction.NORTH));
				s.put(x, y - 1, z, Blocks.COBBLESTONE);
				for (int up = y + 1; up <= (open ? land + 1 : y + 3); up++) dig(x, up, z);
			}
			if (!open) covered = i;
			if (i > 0 && i % 3 == 0 && !open) frame(y + 1, z);
		}
		// The two sides of the cut are held with boards, and a frame says from afar that people made it.
		int mouth = DRIFT - 2 - covered, day = floor + DRIFT - 1 - top;
		frame(floor + covered + 1, mouth);
		for (int x = STAIR - 1; x <= STAIR + 2; x += 3) for (int z = mouth - 1; z >= top; z--) {
			int step = floor + DRIFT - 2 - z, rail = Math.max(s.feet(x, z), step + 1);
			for (int up = step - 1; up <= rail; up++) s.put(x, up, z, up == rail ? Blocks.OAK_FENCE : grain.at(x, up, z) < 0.7 ? Blocks.OAK_PLANKS : Blocks.COBBLESTONE);
		}
		for (int x = STAIR - 1; x <= STAIR + 2; x++) {
			s.land(x, top - 1, day, 1);
			s.land(x, top - 2, day, 0.7);
		}
		for (int up = 0; up < 3; up++) s.rest(STAIR + 2, up, top - 1, up == 2 ? Blocks.LANTERN : Blocks.OAK_FENCE);
		// All that he took out.
		Scenery.boulder(s, STAIR + 6, top + 2, 3, List.of(Blocks.GRAVEL, Blocks.TUFF, Blocks.COBBLESTONE, Blocks.COBBLED_DEEPSLATE, Blocks.GRAVEL));
		Scenery.boulder(s, STAIR + 7, top - 1, 1.8, List.of(Blocks.GRAVEL, Blocks.COBBLESTONE, Blocks.TUFF));
		s.rest(STAIR - 2, 0, top - 1, Blocks.BARREL);
		s.rest(STAIR - 3, 0, top - 1, Blocks.COMPOSTER);
		s.rest(STAIR - 2, 1, top - 1, Blocks.OAK_PRESSURE_PLATE);
		Scenery.path(s, new int[][] {{STAIR, top - 1}, {STAIR + 3, top - 5}, {30, top - 6}}, 1.2, List.of(Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.GRAVEL));
	}

	private void frame(int y, int z) {
		for (int x = STAIR - 1; x <= STAIR + 2; x++) {
			if (x < STAIR || x > STAIR + 1) for (int up = y - 2; up <= y + 2; up++) s.put(x, up, z, POST);
			s.put(x, y + 3, z, Scenery.along(Blocks.STRIPPED_OAK_LOG, Direction.Axis.X));
		}
	}

	/** He lived there. */
	private void camp() {
		int y = floor, back = DRIFT + 5;
		BlockState bed = Blocks.STRAW_BED.defaultBlockState().setValue(AbstractBedBlock.FACING, Direction.WEST);
		s.put(10, y, back, bed.setValue(AbstractBedBlock.PART, BedPart.FOOT));
		s.put(9, y, back, bed.setValue(AbstractBedBlock.PART, BedPart.HEAD));
		s.put(9, y, back - 2, Blocks.CRAFTING_TABLE);
		s.put(9, y + 1, back - 2, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3));
		s.put(12, y, back, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
		s.then(12, y, back, MeteoriteLife::chest);
		s.put(13, y, back, Blocks.BARREL);
		s.put(14, y, back, Blocks.BARREL);
		s.put(14, y + 1, back, Blocks.DECORATED_POT);
		s.put(14, y, back - 2, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.WEST).setValue(LecternBlock.HAS_BOOK, true));
		s.then(14, y, back - 2, MeteoriteLife::notebook);
		BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
		s.put(11, y + 2, back - 1, lantern);
		s.put(STAIR - 1, y + 2, DRIFT, lantern);
		s.put(11, y, back - 1, Blocks.CARPET.pick(DyeColor.BROWN));
		s.put(10, y, back - 1, Blocks.CARPET.pick(DyeColor.BROWN));
	}

	/** Caves may pass right behind: what was dug has walls of its own. */
	private void walls() {
		for (BlockPos pos : dug) for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
			int x = pos.getX() + i, y = pos.getY() + j, z = pos.getZ() + k;
			if (s.get(x, y, z) != null || y >= s.feet(x, z)) continue;
			double roll = grain.at(x, y + 30, z);
			if (Math.hypot(x - SPLIT, z - HEART) < 6.2) s.put(x, y, z, Math.abs(grain.patch(x + z * 0.7, y + 50 - z * 0.3, 2.6) - 0.5) < 0.06 ? vein : roll < 0.14 ? Blocks.AMETHYST_BLOCK : stone(y + x * 0.4, z, x, y, z));
			else s.put(x, y, z, roll < 0.5 ? Blocks.STONE : roll < 0.7 ? Blocks.TUFF : roll < 0.85 ? Blocks.COBBLESTONE : Blocks.ANDESITE);
		}
	}

	// ------------------------------------------------------------------------------------------------ around it

	/** Whether that is out of the furrow, of the rock and of the way to the gallery. */
	private boolean free(int x, int z, double margin) {
		double[] near = nearest(x, z);
		return near[1] > furrow(near[0]) + margin && Math.hypot(x - SPLIT, z - MIDDLE) > kind.radius + 3 + margin && !(x > STAIR - 5 - margin && z < DRIFT + margin && z > -26) && Math.max(Math.abs(x), Math.abs(z)) < 31 - margin;
	}

	private void debris() {
		// Splinters it left on its way, and all around where it stopped.
		for (int i = 0; i < 6; i++) {
			double t = 0.2 + i * 0.11, off = furrow(t) * (0.95 + grain.at(i, 52) * 0.5) * (grain.at(i, 51) < 0.5 ? -1 : 1), p[] = fall(t), q[] = fall(t + 0.01);
			double length = Math.hypot(q[0] - p[0], q[1] - p[1]);
			splinter((int) Math.round(p[0] - (q[1] - p[1]) / length * off), (int) Math.round(p[1] + (q[0] - p[0]) / length * off), 0.8 + t * 0.5, i);
		}
		for (int i = 0; i < 7; i++) {
			double way = grain.at(i, 53) * Math.PI * 2, away = kind.radius + 4 + grain.at(i, 54) * 9;
			int x = (int) Math.round(SPLIT + Math.cos(way) * away), z = (int) Math.round(MIDDLE + Math.sin(way) * away);
			if (free(x, z, 0)) splinter(x, z, 0.8 + grain.at(i, 55) * 0.8, 20 + i);
		}
		if (bare) for (int i = 0; i < 18; i++) {
			int x = grain.between(-28, 28, 200 + i), z = grain.between(-28, 28, 240 + i);
			if (free(x, z, 0) && s.resting(x, 0, z) == null) s.rest(x, 0, z, Blocks.DEAD_BUSH);
		}
	}

	private void splinter(int x, int z, double size, int which) {
		if (Math.abs(x) > 29 || Math.abs(z) > 29) return;
		Scenery.boulder(s, x, z, size, STONES);
		if (grain.at(which, 56) > 0.4) return;
		s.rest(x, 0, z, Blocks.AMETHYST_BLOCK);
		if (s.resting(x, 1, z) == null) s.rest(x, 1, z, crystal(Direction.UP, 2));
	}

	/** Those it threw down, still there under the moss, and those that grew since. */
	private void trees() {
		int[][] fallen = {{-9, 9, 3}, {-7, 17, 2}, {8, 18, 2}, {-22, -8, 3}, {-6, -29, 0}, {17, 16, 1}, {-17, 2, 3}, {-28, -13, 3}};
		for (int i = 0; i < fallen.length; i++) {
			int x = fallen[i][0], z = fallen[i][1];
			if (!free(x, z, 1) || bare && i % 3 != 0 || grain.at(i, 61) < 0.1) continue;
			Direction way = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST).get(fallen[i][2]);
			int length = 5 + (int) (grain.at(i, 62) * 4);
			if (!free(x + way.getStepX() * length, z + way.getStepZ() * length, 0.5)) continue;
			Scenery.fallenTree(s, x, z, way, length, s.ground.cover() == Ground.Cover.SNOW ? Blocks.SPRUCE_LOG : Blocks.ACACIA_LOG, Blocks.BASALT, 0.5 - kind.old * 0.4);
			for (int j = 0; j <= length && !bare; j++) {
				int px = x + way.getStepX() * j, pz = z + way.getStepZ() * j;
				if (s.resting(px, 0, pz) != null && s.resting(px, 1, pz) == null && grain.at(px, 63, pz) < kind.old) s.rest(px, 1, pz, Blocks.MOSS_CARPET);
			}
		}
		int[][] snags = {{-10, 5, 4}, {12, 14, 5}, {-13, -25, 4}, {2, 20, 3}, {-24, -4, 4}};
		for (int[] at : snags) if (free(at[0], at[1], 0) && s.resting(at[0], 0, at[1]) == null && grain.at(at[0], 64) > kind.old * 0.6) Scenery.snag(s, at[0], at[1], at[2], Blocks.BASALT, Blocks.ACACIA_LOG);
		if (bare) return;
		int[][] young = {{-12, 12}, {13, 20}, {-3, 22}, {-20, 9}, {22, 12}, {-29, -2}, {-3, -27}, {9, -22}, {-15, -4}, {24, 22}, {-9, 3}};
		for (int i = 0; i < young.length; i++) {
			int x = young[i][0] + grain.between(-2, 2, 300 + i), z = young[i][1] + grain.between(-2, 2, 320 + i);
			if (!free(x, z, 1.5) || s.resting(x, 0, z) != null || grain.at(i, 65) > 0.35 + kind.old * 0.6) continue;
			s.soil(x, z, Blocks.ROOTED_DIRT, Blocks.DIRT);
			tree(x, s.feet(x, z), z, 3 + (int) (grain.at(i, 66) * 3), i);
		}
	}

	/** Crooked, and flowering like no other: its roots found the metal. */
	private void tree(int x, int y, int z, int high, int which) {
		Direction lean = Direction.from2DDataValue((int) (grain.at(which, 67) * 4));
		// From under the ground: on a slope, where it is exactly is only known once the land is there.
		for (int i = -2; i < high; i++) {
			s.put(x, y + i, z, Blocks.OAK_LOG);
			if (i == high - 2) {
				x += lean.getStepX();
				z += lean.getStepZ();
				s.put(x, y + i, z, Blocks.OAK_LOG);
			}
		}
		int top = y + high;
		for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) for (int k = -1; k <= 1; k++) {
			double away = Math.hypot(i, j) + Math.abs(k) * 0.9;
			if (away > 2.3 + (grain.at(x + i, top + k, z + j) - 0.5) * 0.9 || i == 0 && j == 0 && k < 0) continue;
			if (s.get(x + i, top + k, z + j) == null) s.put(x + i, top + k, z + j, (grain.at(x + i, top + k + 9, z + j) < 0.55 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
		}
	}

	/** Good earth right beside the rock, in the shade of it: at most nine blocks from the middle. */
	private List<BlockPos> beside() {
		List<BlockPos> spots = new ArrayList<>(), apart = new ArrayList<>();
		for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
			double away = Math.hypot(x - SPLIT, z - MIDDLE);
			if (away < kind.radius + 0.5 || away > kind.radius + 3.5 || Math.abs(x - SPLIT) < 2 && z < MIDDLE) continue;
			int feet = s.feet(x, z);
			boolean open = s.resting(x, 0, z) == null;
			for (int y = feet - 1; y <= feet + 1; y++) open &= s.get(x, y, z) == null;
			// Nor in a hole under the rock.
			for (int y = feet + 2; y <= feet + 6; y++) open &= !solid(x, y, z);
			// Not on a ledge: one climbs there from the foot of the rock.
			for (int i = 1, low = feet; i <= 3 && away - i > kind.radius - 0.5; i++) {
				int next = s.feet((int) Math.round(x - (x - SPLIT) / away * i), (int) Math.round(z - (z - MIDDLE) / away * i));
				open &= low - next <= 1;
				low = next;
			}
			if (open) spots.add(new BlockPos(x, 0, z));
		}
		spots.sort(Comparator.comparingDouble(pos -> grain.at(pos.getX(), 71, pos.getZ())));
		for (BlockPos pos : spots) if (apart.size() < 4 + BEASTS && apart.stream().noneMatch(one -> one.distSqr(pos) < 5)) apart.add(pos);
		for (BlockPos pos : apart) for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
			if (i == 0 && j == 0 || grain.at(pos.getX() + i, 72, pos.getZ() + j) < 0.6) s.soil(pos.getX() + i, pos.getZ() + j, Blocks.MOSS_BLOCK, Blocks.DIRT);
		}
		return apart;
	}

	/** Flowers, and what glows at night by itself. */
	private void growth(Set<BlockPos> kept) {
		if (bare) return;
		boolean snow = s.ground.cover() == Ground.Cover.SNOW;
		for (int x = -30; x <= 30; x++) for (int z = -30; z <= 30; z++) {
			double spared = spared(x, z), roll = grain.at(x, 73, z);
			int feet = s.feet(x, z);
			if (roll > 0.34 || spared > 1.05 || !green(x, z, spared) || s.resting(x, 0, z) != null || s.get(x, feet, z) != null || s.get(x, feet - 1, z) != null) continue;
			if (kept.contains(new BlockPos(x, 0, z)) || x >= STAIR - 1 && x <= STAIR + 2 && z < DRIFT || seeps.contains(new BlockPos(x, 0, z))) continue;
			if (grain.patch(x, z + 90, 4) > 0.62 && roll < 0.2) {
				s.rest(x, 0, z, roll < 0.07 ? Blocks.FIREFLY_BUSH : Blocks.ALLIUM);
				if (roll < 0.13) s.rest(x, 1, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 7));
			} else if (!snow) s.rest(x, 0, z, roll < 0.27 ? Blocks.SHORT_GRASS : roll < 0.31 ? Blocks.FERN : Blocks.ALLIUM);
		}
	}
}
