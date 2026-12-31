package com.mcumod.client.render.energy;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.cortex.voxy.client.core.IVoxyRenderSystemHolder;
import me.cortex.voxy.client.core.VoxyRenderSystem;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.WorldSection;
import me.cortex.voxy.common.world.other.Mapper;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@link FarVeil} for Voxy: it makes its shapes, off the main thread, from pieces of 32 cubes a side read from its store; here is what it is
 * given to read instead. Only loaded along with it.
 */
public final class VoxyVeil {

	/** Cubes along a side of a piece. */
	private static final int SIDE = 32;
	private static final int TRIES = 3;
	private static boolean known;

	/** What a mixin adds to the engine of a world. */
	public interface Engine {
		State mcu$veil();
	}

	/** What a mixin adds to what makes the shapes. */
	public interface Shapes {
	}

	/**
	 * One land, in the words of one world.
	 *
	 * @param blocks what Voxy calls the {@link FarLand#states} of it
	 * @param biome  what it calls the biome there
	 */
	private record Veil(FarLand land, int[] blocks, int biome) {
	}

	/** Of one world, for as long as Voxy keeps it. */
	public static final class State {
		/** Read by the threads that make shapes. */
		private volatile List<Veil> now = List.of();
		private volatile boolean busy;
		/** What was asked for last, null if it is to be done again. */
		private List<FarVeil.Told> domes = List.of(), hidden = List.of();
		private int failed;
		/** Kept for the domes that are there: one walks in and out. By one thread at a time. */
		private final Map<FarVeil.Told, Veil> made = new HashMap<>();
	}

	private VoxyVeil() {
	}

	/** That this Voxy is made as the one this was written for: said before anything is changed, not found out half-way. */
	private static void know() {
		if (known) return;
		try {
			Class<?> shapes = Class.forName("me.cortex.voxy.client.core.rendering.building.RenderDataFactory", false, VoxyVeil.class.getClassLoader());
			shapes.getDeclaredMethod("generateMesh", WorldSection.class);
			shapes.getDeclaredMethod("acquireNeighborData", WorldSection.class, int.class);
			WorldSection.class.getDeclaredMethod("_unsafeGetRawDataArray");
			if (!Shapes.class.isAssignableFrom(shapes) || !Engine.class.isAssignableFrom(WorldEngine.class)) throw new IllegalStateException("Its classes are not made as they were");
			known = true;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	static void follow(List<FarVeil.Told> domes, List<FarVeil.Told> hidden, int top) {
		know();
		VoxyRenderSystem drawn = IVoxyRenderSystemHolder.getNullable();
		if (drawn == null) return;
		WorldEngine engine = drawn.getEngine();
		State state = ((Engine) (Object) engine).mcu$veil();
		if (state.busy || hidden.equals(state.hidden) && domes.equals(state.domes)) return;
		state.domes = domes;
		state.hidden = hidden;
		state.busy = true;
		engine.acquireRef(); // it is not closed meanwhile
		Util.backgroundExecutor().execute(() -> {
			try {
				change(engine, state, domes, hidden, top);
				state.failed = 0;
			} catch (RuntimeException | LinkageError problem) {
				// Once is nothing: what draws the land may have been closed meanwhile, for another one that knows nothing yet.
				state.now = List.of();
				state.hidden = null;
				if (++state.failed == TRIES) FarVeil.giveUp(problem);
			} finally {
				state.busy = false;
				engine.releaseRef();
			}
		});
	}

	private static void change(WorldEngine engine, State state, List<FarVeil.Told> domes, List<FarVeil.Told> hidden, int top) {
		state.made.keySet().retainAll(domes);
		for (FarVeil.Told dome : domes) if (!state.made.containsKey(dome)) state.made.put(dome, make(engine, dome.land().get()));
		List<Veil> next = new ArrayList<>(), before = state.now;
		for (FarVeil.Told dome : hidden) next.add(state.made.get(dome));
		state.now = List.copyOf(next);
		LongOpenHashSet again = new LongOpenHashSet();
		for (Veil veil : next) if (!before.contains(veil)) pieces(veil.land, top, again);
		for (Veil veil : before) if (!next.contains(veil)) pieces(veil.land, top, again);
		again.forEach(at -> {
			WorldSection piece = engine.acquireIfExists(at);
			if (piece == null) return;
			// Nothing in it changed that is to be saved: only its shape is made again.
			engine.markDirty(piece, WorldEngine.UPDATE_TYPE_BLOCK_BIT | WorldEngine.UPDATE_TYPE_DONT_SAVE, 0);
			piece.release();
		});
	}

	private static Veil make(WorldEngine engine, FarLand land) {
		int[] blocks = new int[land.states().size()];
		for (int i = 0; i < blocks.length; i++) blocks[i] = engine.getMapper().getIdForBlockState(land.states().get(i));
		return new Veil(land, blocks, biome(engine, land));
	}

	/** Of the middle of the place: above the ground there may be nothing that says it. */
	private static int biome(WorldEngine engine, FarLand land) {
		int level = FarLand.LEVELS - 1, x = land.minX() + land.wide() / 2 >> level, z = land.minZ() + land.wide() / 2 >> level, y = land.minY() >> level;
		WorldSection piece = engine.acquireIfExists(level, Math.floorDiv(x, SIDE), Math.floorDiv(y, SIDE), Math.floorDiv(z, SIDE));
		if (piece == null) return 0;
		long there = piece._unsafeGetRawDataArray()[WorldSection.getIndex(x & SIDE - 1, y & SIDE - 1, z & SIDE - 1)];
		piece.release();
		return Mapper.getBiomeId(there);
	}

	/** All the pieces, of every size, in which something is seen otherwise, and those that touch them. */
	private static void pieces(FarLand land, int top, LongOpenHashSet all) {
		for (int level = 0; level < FarLand.LEVELS; level++) {
			int beside = 1 << level, side = 5 + level;
			for (int x = land.minX() - beside >> side; x <= land.minX() + land.wide() + beside - 1 >> side; x++)
				for (int z = land.minZ() - beside >> side; z <= land.minZ() + land.wide() + beside - 1 >> side; z++)
					for (int y = land.minY() - beside >> side; y <= land.maxY(top) + beside >> side; y++) all.add(WorldEngine.getWorldSectionId(level, x, y, z));
		}
	}

	/** What Voxy is given to read of a piece: {@code real}, or a copy of it in which the places that are hidden are not there. From any thread. */
	public static long[] seen(WorldEngine engine, WorldSection piece, long[] real) {
		if (!FarVeil.isThere() || !((Object) engine instanceof Engine veiled)) return real;
		try {
			long[] seen = real;
			for (Veil veil : veiled.mcu$veil().now) if (veil.land.reaches(piece.lvl, SIDE, piece.x, piece.y, piece.z)) seen = over(veil, engine.getMapper(), piece, real, seen);
			return seen;
		} catch (RuntimeException | LinkageError problem) {
			FarVeil.giveUp(problem);
			return real;
		}
	}

	private static long[] over(Veil veil, Mapper names, WorldSection piece, long[] real, long[] seen) {
		int bx = piece.x * SIDE, by = piece.y * SIDE, bz = piece.z * SIDE;
		for (int z = 0; z < SIDE; z++) for (int x = 0; x < SIDE; x++) {
			int biome = -1;
			for (int y = 0; y < SIDE; y++) {
				char cube = veil.land.at(piece.lvl, bx + x, by + y, bz + z);
				if (cube == FarLand.REAL) continue;
				if (biome < 0) {
					biome = biome(real, x, z, veil.biome);
					if (biome < 0) break;
				}
				int at = WorldSection.getIndex(x, y, z), block = veil.blocks[FarLand.state(cube)];
				if (block == 0 && !Mapper.isAir(real[at]) && veil.land.isEdge(piece.lvl, bx + x, by + y, bz + z) && isTree(names.getBlockStateFromBlockId(Mapper.getBlockId(real[at])))) continue;
				if (seen == real) seen = real.clone();
				seen[at] = Mapper.composeMappingId((byte) FarLand.light(cube), block, biome);
			}
		}
		return seen;
	}

	/** Of a column of a piece, -1 if nobody was ever there: nothing is made up in the middle of nowhere. */
	private static int biome(long[] real, int x, int z, int otherwise) {
		long any = 0;
		for (int y = SIDE - 1; y >= 0; y--) {
			long there = real[WorldSection.getIndex(x, y, z)];
			if (!Mapper.isAir(there)) return Mapper.getBiomeId(there);
			any |= there;
		}
		return any == 0 ? -1 : otherwise;
	}

	private static boolean isTree(BlockState state) {
		return state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES);
	}
}
