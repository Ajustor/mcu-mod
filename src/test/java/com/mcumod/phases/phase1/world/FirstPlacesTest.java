package com.mcumod.phases.phase1.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.world.Grain;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.PlacePictures;
import com.mcumod.core.world.Sketch;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The crater and the church, on invented lands: whatever their kind, one can walk to what they hide, and nothing hangs in the air. */
class FirstPlacesTest {

	/** Not before the game is ready: blocks do not exist until then. */
	private static BlockState mark;

	@BeforeAll
	static void game() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		mark = Blocks.LODESTONE.defaultBlockState();
	}

	private record Laid(String name, Sketch sketch, PlacePictures world) {
	}

	private static List<Laid> all(boolean crater) {
		List<Laid> all = new ArrayList<>();
		for (int kind = 0; kind < 3; kind++) for (double slope : new double[] {0, 0.08, 0.14}) for (int seed = 0; seed < 4; seed++) {
			Grain hills = new Grain(seed + 70);
			Ground.Heights land = (x, z) -> (int) Math.round(x * slope + (hills.patch(x, z, 22) - 0.5) * 24 * slope) - (int) Math.round((hills.patch(0, 0, 22) - 0.5) * 24 * slope);
			Sketch s = new Sketch(Ground.measure(land, Ground.Cover.values()[seed]), seed, Rotation.NONE, Mirror.NONE);
			String name;
			if (crater) {
				CraterPlan.draw(s, CraterPlan.Kind.values()[kind], mark);
				name = CraterPlan.Kind.values()[kind].name();
			} else {
				ChapelPlan.draw(s, ChapelPlan.Kind.values()[kind], mark, part -> Blocks.CHISELED_DEEPSLATE.defaultBlockState());
				name = ChapelPlan.Kind.values()[kind].name();
			}
			PlacePictures world = new PlacePictures(List.of());
			world.lay(s, land);
			all.add(new Laid(name + ", slope " + slope + ", seed " + seed, s, world));
		}
		return all;
	}

	private static double top(Laid laid, int x, int y, int z) {
		BlockState state = laid.world.at(x, y, z);
		if (state == null || state.getBlock() instanceof DoorBlock) return 0;
		var shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
	}

	private static boolean free(Laid laid, int x, int y, int z) {
		return top(laid, x, y, z) < 0.2;
	}

	/** Feet in that block: on the one below, or on half a block. */
	private static boolean stands(Laid laid, int x, int y, int z) {
		double here = top(laid, x, y, z);
		return here <= 0.51 && free(laid, x, y + 1, z) && (here >= 0.2 ? free(laid, x, y + 2, z) : top(laid, x, y - 1, z) == 1);
	}

	/** Everywhere one gets to from outside, without a tool. */
	private static Set<BlockPos> walked(Laid laid) {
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
		}
		return been;
	}

	private static void each(List<Laid> all, BiConsumer<Laid, Set<BlockPos>> look) {
		for (Laid laid : all) look.accept(laid, walked(laid));
	}

	private static boolean near(Set<BlockPos> been, BlockPos at, int far) {
		return been.stream().anyMatch(pos -> pos.distManhattan(at) <= far);
	}

	@Test
	void oneWalksToTheHammer() {
		each(all(true), (laid, been) -> {
			int seen = 0;
			for (int y = -20; y < 10; y++) if (laid.world.at(0, y, 0) == mark) {
				seen++;
				assertTrue(near(been, new BlockPos(0, y, 0), 2), "the hammer, " + laid.name);
			}
			assertEquals(1, seen, "one hammer, " + laid.name);
			assertTrue(near(been, new BlockPos(18, laid.sketch.feet(18, 18), 18), 2), "the tent, " + laid.name);
			assertTrue(near(been, new BlockPos(-20, laid.sketch.feet(-20, 17), 17), 2), "the post, " + laid.name);
		});
	}

	@Test
	void oneWalksToTheWallThatHidesTheTesseract() {
		each(all(false), (laid, been) -> {
			BlockPos hidden = ChapelPlan.tesseract();
			assertEquals(mark, laid.world.at(hidden.getX(), hidden.getY(), hidden.getZ()), laid.name);
			assertTrue(Math.abs(hidden.getX()) <= 9 && Math.abs(hidden.getZ()) <= 9, "where the missions look for it");
			assertTrue(near(been, new BlockPos(0, -6, -7), 1), "the wall of the crypt, " + laid.name + ", got to " + been.stream().filter(pos -> pos.getY() < 1 && Math.abs(pos.getX()) < 6 && Math.abs(pos.getZ()) < 9).toList());
			assertTrue(near(been, new BlockPos(0, 2, 2), 2), "the nave, " + laid.name);
			assertTrue(been.stream().noneMatch(pos -> pos.distManhattan(hidden) <= 1), "but not to what is behind it, " + laid.name);
		});
	}

	private static final int EDGE = 34, WIDE = EDGE * 2 + 1, DEEP = 12, TALL = 58;

	private static int index(int x, int y, int z) {
		return ((y + DEEP) * WIDE + z + EDGE) * WIDE + x + EDGE;
	}

	@Test
	void nothingHangsInTheAir() {
		List<String> all = new ArrayList<>();
		for (boolean crater : new boolean[] {true, false}) for (Laid laid : all(crater)) {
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
					if (held[to] || laid.world.at(x + i, y + k, z + j) == null) continue;
					held[to] = true;
					next[known++] = to;
				}
			}
			List<String> hanging = new ArrayList<>();
			for (int x = -EDGE; x <= EDGE; x++) for (int z = -EDGE; z <= EDGE; z++) for (int y = -DEEP; y < TALL - DEEP; y++) {
				BlockState state = laid.world.at(x, y, z);
				if (state != null && !state.is(Blocks.LIGHT) && !held[index(x, y, z)]) hanging.add(x + "," + y + "," + z + " " + state.getBlock().getDescriptionId().replace("block.minecraft.", ""));
			}
			if (!hanging.isEmpty()) all.add((crater ? "crater " : "church ") + laid.name + ": " + hanging);
		}
		assertTrue(all.isEmpty(), String.join("\n", all));
	}
}
