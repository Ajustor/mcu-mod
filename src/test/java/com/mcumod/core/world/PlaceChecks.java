package com.mcumod.core.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** A place on an invented land, and what a test asks of it: where one can walk, and what hangs in the air. */
public record PlaceChecks(String name, Sketch sketch, PlacePictures world) {

	private static final int EDGE = 34, WIDE = EDGE * 2 + 1, DEEP = 17, TALL = 63;

	/** On four kinds of ground, each flat, sloping, and as steep as the place takes; one after the other, for a land is big. With what the drawing gave back. */
	public static <T> void onEveryLand(String name, Place place, Function<Sketch, T> draw, BiConsumer<PlaceChecks, T> look) {
		for (double slope : new double[] {0, 0.08, 0.16, 0.26, 0.38, 0.5}) for (int seed = 0; seed < 6; seed++) {
			Grain hills = new Grain(seed + 70);
			int middle = (int) Math.round((hills.patch(0, 0, 22) - 0.5) * 24 * slope);
			Ground.Heights land = (x, z) -> (int) Math.round(x * slope + (hills.patch(x, z, 22) - 0.5) * 24 * slope) - middle;
			Ground ground = Ground.measure(land, Ground.Cover.values()[seed % 4]);
			if (!place.suits(ground)) {
				if (slope < 0.2) throw new IllegalStateException(name + " refuses a slope of " + slope);
				continue;
			}
			Sketch s = new Sketch(ground, seed, Rotation.NONE, Mirror.NONE);
			T drawn = draw.apply(s);
			PlacePictures world = new PlacePictures(List.of());
			world.lay(s, land);
			look.accept(new PlaceChecks(name + ", slope " + slope + ", seed " + seed, s, world), drawn);
		}
	}

	public int count(Predicate<BlockState> what) {
		int seen = 0;
		for (int x = -EDGE; x <= EDGE; x++) for (int z = -EDGE; z <= EDGE; z++) for (int y = -DEEP; y < TALL - DEEP; y++) {
			BlockState state = world.at(x, y, z);
			if (state != null && what.test(state)) seen++;
		}
		return seen;
	}

	private double top(int x, int y, int z) {
		BlockState state = world.at(x, y, z);
		if (state == null || state.getBlock() instanceof DoorBlock) return 0;
		var shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
	}

	private boolean free(int x, int y, int z) {
		return top(x, y, z) < 0.2;
	}

	/** Feet in that block: on the one below, or on half a block. */
	private boolean stands(int x, int y, int z) {
		double here = top(x, y, z);
		return here <= 0.51 && free(x, y + 1, z) && (here >= 0.2 ? free(x, y + 2, z) : top(x, y - 1, z) == 1);
	}

	/** Somewhere at the edge of the drawing, away from everything. */
	public BlockPos outside() {
		for (int y = 40; y > -DEEP; y--) if (stands(0, y, 31)) return new BlockPos(0, y, 31);
		throw new IllegalStateException("no ground, " + name);
	}

	/** Everywhere one gets to from there, without a tool: one block up, three down. Not through what is shut. */
	public Set<BlockPos> walked(BlockPos from, Predicate<BlockPos> shut) {
		Set<BlockPos> been = new HashSet<>();
		ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(from));
		while (!next.isEmpty()) {
			BlockPos at = next.poll();
			if (!been.add(at)) continue;
			for (Direction way : Direction.Plane.HORIZONTAL) for (int up = 1; up >= -3; up--) {
				BlockPos to = at.relative(way).above(up);
				if (Math.abs(to.getX()) > EDGE || Math.abs(to.getZ()) > EDGE || shut.test(to) || !stands(to.getX(), to.getY(), to.getZ())) continue;
				if (up == 1 && !free(at.getX(), at.getY() + 2, at.getZ())) continue;
				boolean open = true;
				for (int y = to.getY() + 1; y <= at.getY() + 1; y++) open &= free(to.getX(), y, to.getZ());
				if (open) next.add(to);
			}
		}
		return been;
	}

	public static boolean near(Set<BlockPos> been, BlockPos at, int far) {
		return been.stream().anyMatch(pos -> pos.distManhattan(at) <= far);
	}

	private static int index(int x, int y, int z) {
		return ((y + DEEP) * WIDE + z + EDGE) * WIDE + x + EDGE;
	}

	/** What nothing holds, by a face or by an edge, neither the ground nor what is meant to float. */
	public List<String> hanging(Collection<BlockPos> floating, Predicate<BlockState> weightless) {
		boolean[] held = new boolean[WIDE * WIDE * TALL];
		int[] next = new int[held.length];
		int known = 0;
		for (int i = 0; i < WIDE * WIDE; i++) {
			held[i] = true;
			next[known++] = i;
		}
		for (BlockPos pos : floating) if (!held[index(pos.getX(), pos.getY(), pos.getZ())]) {
			held[index(pos.getX(), pos.getY(), pos.getZ())] = true;
			next[known++] = index(pos.getX(), pos.getY(), pos.getZ());
		}
		for (int done = 0; done < known; done++) {
			int x = next[done] % WIDE - EDGE, z = next[done] / WIDE % WIDE - EDGE, y = next[done] / (WIDE * WIDE) - DEEP;
			for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
				if (Math.abs(i) + Math.abs(j) + Math.abs(k) == 3 || Math.abs(x + i) > EDGE || Math.abs(z + j) > EDGE || y + k < -DEEP || y + k >= TALL - DEEP) continue;
				int to = index(x + i, y + k, z + j);
				BlockState state = world.at(x + i, y + k, z + j);
				if (held[to] || state == null || weightless.test(state)) continue;
				held[to] = true;
				next[known++] = to;
			}
		}
		List<String> hanging = new ArrayList<>();
		for (int x = -EDGE; x <= EDGE; x++) for (int z = -EDGE; z <= EDGE; z++) for (int y = -DEEP; y < TALL - DEEP; y++) {
			BlockState state = world.at(x, y, z);
			if (state != null && !state.is(Blocks.LIGHT) && !weightless.test(state) && !held[index(x, y, z)]) hanging.add(x + "," + y + "," + z + " " + state.getBlock().getDescriptionId().replace("block.minecraft.", ""));
		}
		return hanging;
	}
}
