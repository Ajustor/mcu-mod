package com.mcumod.core.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Places drawn on invented lands, and whoever walks there. */
public final class Walks {

	private Walks() {
	}

	/** One of them, as it would be there. */
	public record Laid(String name, Sketch sketch, PlacePictures world) {
	}

	/** On flat land, on gentle and on steeper slopes, under each cover. */
	public static List<Laid> all(String name, double[] slopes, Consumer<Sketch> drawn) {
		List<Laid> all = new ArrayList<>();
		for (double slope : slopes) for (int seed = 0; seed < 4; seed++) {
			Grain hills = new Grain(seed + 70);
			Ground.Heights land = (x, z) -> (int) Math.round(x * slope + (hills.patch(x, z, 22) - 0.5) * 24 * Math.abs(slope)) - (int) Math.round((hills.patch(0, 0, 22) - 0.5) * 24 * Math.abs(slope));
			Sketch s = new Sketch(Ground.measure(land, Ground.Cover.values()[seed]), seed, Rotation.NONE, Mirror.NONE);
			drawn.accept(s);
			PlacePictures world = new PlacePictures(List.of());
			world.lay(s, land);
			all.add(new Laid(name + ", slope " + slope + ", seed " + seed, s, world));
		}
		return all;
	}

	/** Slow to find. */
	private static final Map<String, List<Ground>> LANDS = new HashMap<>();

	/** Those of a real world accepted for it, the steepest first. */
	static List<Ground> lands(LandSurvey.Asked asked, int many, long seed) {
		return LANDS.computeIfAbsent(asked.name() + seed + " " + many, key -> {
			LandSurvey survey = new LandSurvey(seed);
			return survey.ask(asked, many).spots().stream().map(spot -> survey.ground(spot, asked.place().wet())).sorted(Comparator.comparingInt((Ground land) -> -land.mended().spread(24))).toList();
		});
	}

	/** On the steepest lands of real worlds that were accepted for it. */
	public static List<Laid> real(String name, LandSurvey.Asked asked, int many, int steepest, Consumer<Sketch> drawn) {
		List<Laid> all = new ArrayList<>();
		for (long seed : LandSurvey.SEEDS) {
			List<Ground> lands = lands(asked, many, seed);
			for (int i = 0; i < Math.min(steepest, lands.size()); i++) {
				Ground raw = lands.get(i), land = raw.mended();
				Sketch s = new Sketch(land, seed + i, Rotation.values()[i % 4], i % 2 == 0 ? Mirror.NONE : Mirror.FRONT_BACK);
				drawn.accept(s);
				// Seen as it is drawn: from the south, and never mirrored.
				Sketch there = new Sketch(raw, seed + i, s.turn(), i % 2 == 0 ? Mirror.NONE : Mirror.FRONT_BACK);
				Ground seen = Ground.measure((x, z) -> (int) Math.round(s.before(x, z)), land.cover());
				Sketch straight = new Sketch(seen, seed + i, Rotation.NONE, Mirror.NONE);
				drawn.accept(straight);
				PlacePictures world = new PlacePictures(List.of());
				world.lay(straight, (x, z) -> (int) Math.round(there.before(x, z)));
				all.add(new Laid(name + ", world " + seed + ", " + land.spread(14) + " and " + land.spread(24) + " high", straight, world));
			}
		}
		return all;
	}

	private static double top(Laid laid, int x, int y, int z) {
		BlockState state = laid.world.at(x, y, z);
		if (state == null || state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof LadderBlock) return 0;
		var shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
	}

	private static boolean free(Laid laid, int x, int y, int z) {
		return top(laid, x, y, z) < 0.2;
	}

	/** Feet in that block: on the one below, or on half a block. */
	private static boolean stands(Laid laid, int x, int y, int z) {
		if (water(laid, x, y, z)) return free(laid, x, y + 1, z);
		double here = top(laid, x, y, z);
		return here <= 0.51 && free(laid, x, y + 1, z) && (here >= 0.2 ? free(laid, x, y + 2, z) : top(laid, x, y - 1, z) == 1);
	}

	private static boolean water(Laid laid, int x, int y, int z) {
		BlockState there = laid.world.at(x, y, z);
		return there != null && there.is(Blocks.WATER);
	}

	private static boolean ladder(Laid laid, BlockPos at) {
		return laid.world.at(at.getX(), at.getY(), at.getZ()) instanceof BlockState state && state.getBlock() instanceof LadderBlock;
	}

	/** Everywhere one gets to from outside, on foot or swimming, without a tool. */
	public static Set<BlockPos> walked(Laid laid) {
		Set<BlockPos> been = new HashSet<>();
		ArrayDeque<BlockPos> next = new ArrayDeque<>();
		for (int y = 30; y > -25; y--) if (stands(laid, 0, y, 31)) {
			next.add(new BlockPos(0, y, 31));
			break;
		}
		while (!next.isEmpty()) {
			BlockPos at = next.poll();
			if (!been.add(at)) continue;
			for (Direction way : Direction.Plane.HORIZONTAL) for (int up = 1; up >= -3; up--) {
				BlockPos to = at.relative(way).above(up);
				if (Math.abs(to.getX()) > 34 || Math.abs(to.getZ()) > 34 || !stands(laid, to.getX(), to.getY(), to.getZ())) continue;
				if (up == 1 && !free(laid, at.getX(), at.getY() + 2, at.getZ())) continue;
				boolean open = true;
				for (int y = to.getY() + 1; y <= at.getY() + 1; y++) open &= free(laid, to.getX(), y, to.getZ());
				if (open) next.add(to);
			}
			for (Direction way : Direction.Plane.HORIZONTAL) {
				BlockPos to = at.relative(way);
				if ((ladder(laid, to) || ladder(laid, to.below()) || ladder(laid, to.below(2))) && free(laid, to.getX(), to.getY(), to.getZ()) && free(laid, to.getX(), to.getY() + 1, to.getZ())) next.add(to);
			}
			if (water(laid, at.getX(), at.getY(), at.getZ()) && stands(laid, at.getX(), at.getY() + 1, at.getZ())) next.add(at.above());
			for (int up = -1; up <= 1; up += 2) {
				BlockPos to = at.above(up);
				if (ladder(laid, to) || up < 0 && ladder(laid, to.below()) || ladder(laid, at)) if (free(laid, to.getX(), to.getY(), to.getZ()) && free(laid, to.getX(), to.getY() + 1, to.getZ())) next.add(to);
			}
		}
		return been;
	}

	public static void each(List<Laid> all, BiConsumer<Laid, Set<BlockPos>> look) {
		for (Laid laid : all) look.accept(laid, walked(laid));
	}

	public static boolean near(Set<BlockPos> been, BlockPos at, int far) {
		return been.stream().anyMatch(pos -> pos.distManhattan(at) <= far);
	}

	private static final int EDGE = 34, WIDE = EDGE * 2 + 1, DEEP = 12, TALL = 58;

	private static int index(int x, int y, int z) {
		return ((y + DEEP) * WIDE + z + EDGE) * WIDE + x + EDGE;
	}

	/** What touches nothing that stands on the ground, by a face or by an edge. */
	public static List<String> hanging(Laid laid) {
		boolean[] held = new boolean[WIDE * WIDE * TALL];
		int[] next = new int[held.length];
		int known = 0;
		for (int i = 0; i < WIDE * WIDE; i++) {
			held[i] = true;
			next[known++] = i;
		}
		for (int done = 0; done < known; done++) {
			int x = next[done] % WIDE - EDGE, z = next[done] / WIDE % WIDE - EDGE, y = next[done] / (WIDE * WIDE) - DEEP;
			// By a face or by an edge, as steps that turn around a pole.
			for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
				if (Math.abs(i) + Math.abs(j) + Math.abs(k) == 3 || Math.abs(x + i) > EDGE || Math.abs(z + j) > EDGE || y + k < -DEEP || y + k >= TALL - DEEP) continue;
				int to = index(x + i, y + k, z + j);
				if (held[to] || laid.world.at(x + i, y + k, z + j) == null || laid.world.at(x + i, y + k, z + j).is(Blocks.WATER)) continue;
				held[to] = true;
				next[known++] = to;
			}
		}
		List<String> hanging = new ArrayList<>();
		for (int x = -EDGE; x <= EDGE; x++) for (int z = -EDGE; z <= EDGE; z++) for (int y = -DEEP; y < TALL - DEEP; y++) {
			BlockState state = laid.world.at(x, y, z);
			if (state != null && !state.is(Blocks.LIGHT) && !state.is(Blocks.WATER) && !state.is(Blocks.LILY_PAD) && !held[index(x, y, z)]) hanging.add(x + "," + y + "," + z + " " + state.getBlock().getDescriptionId().replace("block.minecraft.", ""));
		}
		return hanging;
	}
}
