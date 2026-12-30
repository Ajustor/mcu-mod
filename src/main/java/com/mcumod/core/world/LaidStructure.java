package com.mcumod.core.world;

import com.mcumod.McuMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.lang.ref.SoftReference;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A {@link Place} as the game knows it: wider than what one chunk may write to, so every chunk draws its own part, and whichever comes
 * first changes nothing. The land is looked at before anything is announced, from the seed alone ({@link Site}): a place that would fit
 * nowhere around is refused, one that was announced is always drawn. It comes after what grows, which it can then make room in.
 */
public final class LaidStructure extends Structure {

	public static final MapCodec<LaidStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i),
			Identifier.CODEC.fieldOf("feature").forGetter(s -> s.feature),
			// Those of its set, so that two of them never touch once they have moved. Without them, nothing holds it back.
			Codec.INT.optionalFieldOf("spacing", 0).forGetter(s -> s.spacing), Codec.INT.optionalFieldOf("separation", 0).forGetter(s -> s.separation)).apply(i, LaidStructure::new));

	private static final StructureType<LaidStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, McuMod.id("laid"), () -> CODEC);
	private static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, McuMod.id("laid"), (StructurePieceType.ContextlessType) Piece::new);

	/** What may be drawn above and under the middle. */
	private static final int ABOVE = 40, UNDER = 24;

	private final Identifier feature;
	private final int spacing, separation;

	private LaidStructure(StructureSettings settings, Identifier feature, int spacing, int separation) {
		super(settings);
		this.feature = feature;
		this.spacing = spacing;
		this.separation = separation;
	}

	/** Forces class loading, thus registration. */
	public static void bootstrap() {
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		// Costs little, and most places are elsewhere.
		if (!context.couldValidBiomeExistOnTopOfChunkCenter()) return Optional.empty();
		if (!(context.registryAccess().lookupOrThrow(Registries.FEATURE).getValue(ResourceKey.create(Registries.FEATURE, feature)) instanceof Place place)) return Optional.empty();
		Site.Land around = new Around(context);
		Site.Spot spot = Site.find(place, around, Site.Room.of(context.chunkPos(), spacing, separation), context.seed(), context.chunkPos().getMiddleBlockX(), context.chunkPos().getMiddleBlockZ());
		if (spot == null) return Optional.empty();
		int x = spot.x(), z = spot.z(), about = spot.base();
		if (about + ABOVE + 4 > context.heightAccessor().getMaxY() || about - UNDER - 4 < context.heightAccessor().getMinY()) return Optional.empty();
		// The land is only measured as a whole once the place is really made.
		return Optional.of(new GenerationStub(new BlockPos(x, about, z), builder -> {
			Ground.Cover cover = Place.cover(context.biomeResolver().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(about), QuartPos.fromBlock(z)));
			Ground land = Ground.measure((dx, dz) -> place.wet() ? around.floor(x + dx, z + dz) : around.top(x + dx, z + dz), cover).mended();
			int base = place.wet() ? Math.max(land.level(12), around.sea()) : land.level(12);
			builder.addPiece(new Piece(feature, new BlockPos(x, base, z), land, Place.seed(context.seed(), x, z)));
		}));
	}

	/** The land as the generator will make it. */
	private static final class Around implements Site.Land {

		/** What it calls depth is 1 every so many blocks, and 0 a little under the ground. */
		private static final double DEPTH = 128, UNDERGROUND = 2.2;

		private final GenerationContext context;
		private final DensityFunction depth;

		Around(GenerationContext context) {
			this.context = context;
			this.depth = context.chunkGenerator() instanceof NoiseBasedChunkGenerator noise ? noise.generatorSettings().value().noiseRouter().depth() : null;
		}

		@Override
		public int top(int x, int z) {
			return height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
		}

		@Override
		public int floor(int x, int z) {
			return height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG);
		}

		@Override
		public double about(int x, int z) {
			return depth == null ? top(x, z) : context.randomState().sampleBlockValueUncached(depth, x, 0, z) * DEPTH + UNDERGROUND;
		}

		@Override
		public boolean belongs(int x, int y, int z) {
			var biome = context.biomeResolver().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z));
			// Needles of clay rise there after the heights are known.
			return context.validBiome().test(biome) && !biome.is(Biomes.ERODED_BADLANDS);
		}

		@Override
		public int sea() {
			return context.chunkGenerator().getSeaLevel();
		}
	}

	/** What feet stand on in the middle of one, from the middle of its box. */
	public static BlockPos feet(BlockPos middle) {
		return middle.below((ABOVE - UNDER + 1) / 2);
	}

	/** Where the one drawn for that chunk stands, null if there is none. */
	public static BlockPos middle(LevelReader level, ChunkPos chunk, Structure structure) {
		StructureStart start = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure);
		return start == null || !start.isValid() ? null : start.getBoundingBox().getCenter();
	}

	/** The middles of those that chunk is a part of, whichever chunk they were drawn for. */
	public static List<BlockPos> around(ServerLevel level, ChunkPos chunk, Structure structure) {
		return level.structureManager().startsForStructure(chunk.x(), chunk.z(), one -> one == structure).stream().filter(StructureStart::isValid).map(start -> start.getBoundingBox().getCenter()).toList();
	}

	private static int height(GenerationContext context, int x, int z, Heightmap.Types type) {
		return context.chunkGenerator().getFirstFreeHeight(x, z, type, context.heightAccessor(), context.randomState());
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}

	private static final class Piece extends StructurePiece {

		private final Identifier feature;
		private final BlockPos middle;
		/** From the bottom of the world: as the game measured it. */
		private final Ground land;
		private final long seed;
		/** Drawn by the first chunk that asks, for the dozen or so that follow. Not kept once the place is there. */
		private SoftReference<Sketch> sketch = new SoftReference<>(null);

		Piece(Identifier feature, BlockPos middle, Ground land, long seed) {
			super(PIECE, 0, new BoundingBox(middle.getX() - Sketch.REACH, middle.getY() - UNDER, middle.getZ() - Sketch.REACH, middle.getX() + Sketch.REACH, middle.getY() + ABOVE, middle.getZ() + Sketch.REACH));
			this.feature = feature;
			this.middle = middle;
			this.land = land;
			this.seed = seed;
		}

		Piece(CompoundTag tag) {
			super(PIECE, tag);
			this.feature = Identifier.parse(tag.getStringOr("feature", ""));
			this.middle = new BlockPos(boundingBox.minX() + Sketch.REACH, boundingBox.minY() + UNDER, boundingBox.minZ() + Sketch.REACH);
			this.land = new Ground(tag.getIntArray("land").orElseGet(() -> new int[Ground.SIDE * Ground.SIDE]), Ground.Cover.valueOf(tag.getStringOr("cover", "GRASS")));
			this.seed = tag.getLongOr("seed", 0);
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
			tag.putString("feature", feature.toString());
			tag.putIntArray("land", land.heights());
			tag.putString("cover", land.cover().name());
			tag.putLong("seed", seed);
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
			if (level.registryAccess().lookupOrThrow(Registries.FEATURE).getValue(ResourceKey.create(Registries.FEATURE, feature)) instanceof Place place) Stamp.put(sketch(place, level.getSeaLevel()), level, middle, chunk);
			else McuMod.LOGGER.error("Unknown place {}", feature);
		}

		private synchronized Sketch sketch(Place place, int sea) {
			Sketch drawn = sketch.get();
			if (drawn == null) {
				int[] around = land.heights().clone();
				for (int i = 0; i < around.length; i++) around[i] -= middle.getY();
				drawn = new Sketch(new Ground(around, land.cover()), seed);
				if (place.wet()) drawn.sea(sea - middle.getY());
				place.draw(drawn);
				sketch = new SoftReference<>(drawn);
			}
			return drawn;
		}
	}
}
