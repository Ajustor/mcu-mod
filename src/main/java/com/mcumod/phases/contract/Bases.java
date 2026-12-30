package com.mcumod.phases.contract;

import com.mcumod.McuMod;
import com.mcumod.core.world.LaidStructure;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;

/** The bases there are, for the contracts that take place in one: those somebody knows of first, then the nearest the game can tell of. None is made. */
final class Bases {

	/** How far one that is known may be; the game itself looks that many of its regions around, some 1300 blocks. */
	private static final double KNOWN = 2000;
	private static final int SEARCH = 6;
	/** Looked for in vain: not again until that far from there. */
	private static final double AGAIN = 800;
	/** Chunks around the place in which its radio is looked for: some follow their land, further than whoever heard of them long ago was told. */
	private static final int AROUND = 4;

	/** The radios of all that is loaded. */
	private static final Map<ServerLevel, Set<BlockPos>> RADIOS = new WeakHashMap<>();
	private static final Map<String, List<BlockPos>> IN_VAIN = new HashMap<>();

	private Bases() {
	}

	static void register() {
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof TransmitterBlockEntity) RADIOS.computeIfAbsent(level, l -> new HashSet<>()).add(entity.getBlockPos().immutable());
		});
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof TransmitterBlockEntity && RADIOS.get(level) instanceof Set<BlockPos> all) all.remove(entity.getBlockPos());
		});
	}

	static void clear() {
		RADIOS.clear();
		IN_VAIN.clear();
	}

	/** What stands at such a place; null for one that has no radio. */
	static Post post(Contract contract) {
		for (Post post : Post.values()) if ((post == Post.SHIELD_OUTPOST || post.isHydra()) && post.structure().equals(contract.where())) return post;
		return null;
	}

	/** Those one could go to without looking for any, the nearest first. */
	private static List<BlockPos> known(ServerLevel level, Vec3 from, String structure) {
		List<BlockPos> all = new ArrayList<>();
		for (BlockPos radio : RADIOS.getOrDefault(level, Set.of())) {
			LevelChunk chunk = level.getChunkSource().getChunkNow(radio.getX() >> 4, radio.getZ() >> 4);
			if (chunk != null && chunk.getBlockEntity(radio) instanceof TransmitterBlockEntity one && one.post().structure().equals(structure)) all.add(one.origin());
		}
		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
			StoryProgress.Place place = Stories.progress(player).places().get(structure);
			if (place != null && place.world().equals(level.dimension().identifier().toString())) all.add(new BlockPos(place.x(), (int) from.y, place.z()));
		}
		return all.stream().filter(at -> Sites.flat(at, from.x, from.z) <= KNOWN && level.getWorldBorder().isWithinBounds(at) && !Sites.isBusy(level, at.getX(), at.getZ()))
				.sorted(Comparator.comparingDouble(at -> Sites.flat(at, from.x, from.z))).toList();
	}

	private static boolean isInVain(Vec3 from, String structure) {
		return IN_VAIN.getOrDefault(structure, List.of()).stream().anyMatch(at -> Sites.flat(at, from.x, from.z) < AGAIN);
	}

	/** Unless there is none as far as anybody knows. */
	static boolean mayBe(ServerLevel level, Vec3 from, String structure) {
		return !isInVain(from, structure) || !known(level, from, structure).isEmpty();
	}

	/** Where one is, or nearly: see {@link #radio}. Null if there is none around. */
	static BlockPos find(ServerLevel level, Vec3 from, String structure) {
		List<BlockPos> known = known(level, from, structure);
		if (!known.isEmpty()) return known.getFirst();
		if (isInVain(from, structure)) return null;
		Identifier id = Identifier.tryParse(structure);
		Optional<Holder.Reference<Structure>> wanted = id == null ? Optional.empty() : level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(id);
		BlockPos at = null;
		if (wanted.isPresent()) {
			long start = System.nanoTime();
			var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(wanted.get()), BlockPos.containing(from), SEARCH, false);
			McuMod.LOGGER.info("Contract: {} {} in {} ms", structure, found == null ? "not found" : "is at " + found.getFirst().toShortString(), (System.nanoTime() - start) / 1_000_000);
			// Where it stands, or the middle of its chunk for those that never leave it.
			if (found != null) at = wanted.get().value() instanceof LaidStructure ? found.getFirst().atY((int) from.y) : new BlockPos((found.getFirst().getX() & ~15) + 8, (int) from.y, (found.getFirst().getZ() & ~15) + 8);
		}
		if (at == null) IN_VAIN.computeIfAbsent(structure, s -> new ArrayList<>()).add(BlockPos.containing(from));
		return at;
	}

	/** The radio of the base that is thought to be there, if the land is; null if there is none. */
	static TransmitterBlockEntity radio(ServerLevel level, BlockPos around, Post post) {
		TransmitterBlockEntity best = null;
		for (int x = -AROUND; x <= AROUND; x++) for (int z = -AROUND; z <= AROUND; z++) {
			LevelChunk chunk = level.getChunkSource().getChunkNow((around.getX() >> 4) + x, (around.getZ() >> 4) + z);
			if (chunk == null) continue;
			for (BlockEntity one : chunk.getBlockEntities().values()) {
				if (!(one instanceof TransmitterBlockEntity radio) || radio.post() != post) continue;
				if (best == null || flat(radio, around) < flat(best, around)) best = radio;
			}
		}
		return best;
	}

	private static double flat(TransmitterBlockEntity radio, BlockPos around) {
		return Sites.flat(radio.getBlockPos(), around.getX() + 0.5, around.getZ() + 0.5);
	}
}
