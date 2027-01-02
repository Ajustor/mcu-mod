package com.mcumod.phases.phase2.world;

import com.mcumod.phases.multiverse.Universes;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;

/**
 * Makes the Mirror Dimension out of the real world: each chunk is what stands at the same place there, the first time
 * someone comes near. From then on it is saved and lives its own life like any other chunk, and is never copied again.
 */
public final class MirrorGenerator extends FlatLevelSource {

	public static final MapCodec<MirrorGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(FlatLevelSource::settings)).apply(i, MirrorGenerator::new));

	private MirrorGenerator(FlatLevelGeneratorSettings settings) {
		super(settings);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structures,
			BiomeManager biomes, WorldGenRegion region, Set<Holder<Biome>> possible) {
		return reflect(Universes.get(region.getLevel(), Level.OVERWORLD), chunk);
	}

	/** Nobody, whatever the biome: see {@link MirrorLife}. */
	@Override
	public WeightedList<MobSpawnSettings.SpawnerData> getMobsAt(Level level, StructureManager structures, MobCategory category, BlockPos pos) {
		return WeightedList.of();
	}

	/** The real chunk may have to be generated first: nothing here waits for it, the game carries on meanwhile. */
	private static CompletableFuture<ChunkAccess> reflect(ServerLevel real, ChunkAccess chunk) {
		ChunkPos pos = chunk.getPos();
		Executor main = real.getChunkSource().mainThreadProcessor;
		return CompletableFuture.supplyAsync(() -> {
			real.getChunkSource().addTicketWithRadius(TicketType.PORTAL, pos, 0);
			return real.getChunkSource().getChunkFuture(pos.x(), pos.z(), ChunkStatus.FULL, true);
		}, main).thenCompose(future -> future).thenComposeAsync(result -> {
			if (!(result.orElse(null) instanceof LevelChunk from)) return reflect(real, chunk); // unloaded on the way
			copy(from, chunk);
			return CompletableFuture.completedFuture(chunk);
		}, main);
	}

	private static void copy(LevelChunk from, ChunkAccess to) {
		for (int y = to.getMinSectionY(); y <= to.getMaxSectionY(); y++) {
			int source = from.getSectionIndexFromSectionY(y);
			if (source < 0 || source >= from.getSectionsCount()) continue;
			LevelChunkSection section = from.getSection(source).copy();
			// Mods that keep counts of their own (Lithium) fill them here only; without them the first plant to grow crashes.
			section.recalcBlockCounts();
			to.getSections()[to.getSectionIndexFromSectionY(y)] = section;
		}
		// Chests and signs exist, but empty and blank: "DUMMY" is how the game's own generation asks for a new one.
		for (BlockPos at : from.getBlockEntitiesPos()) {
			if (!from.getBlockState(at).hasBlockEntity()) continue;
			CompoundTag blank = new CompoundTag();
			blank.putInt("x", at.getX());
			blank.putInt("y", at.getY());
			blank.putInt("z", at.getZ());
			blank.putString("id", "DUMMY");
			to.setBlockEntityNbt(blank);
		}
		Heightmap.primeHeightmaps(to, EnumSet.allOf(Heightmap.Types.class));
	}
}
