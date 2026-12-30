package com.mcumod.core.world;

import com.mcumod.McuMod;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.lang.ref.SoftReference;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A {@link Place} as the game knows it: wider than what one chunk may write to, so every chunk draws its own part, and whichever comes
 * first changes nothing. The land under it is measured before anything is announced, from the seed alone, and kept with it: a place that
 * would not fit there is refused, one that was announced is always drawn. It comes after what grows, which it can then make room in.
 */
public final class LaidStructure extends Structure {

	public static final MapCodec<LaidStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i),
			Identifier.CODEC.fieldOf("feature").forGetter(s -> s.feature)).apply(i, LaidStructure::new));

	private static final StructureType<LaidStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, McuMod.id("laid"), () -> CODEC);
	private static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, McuMod.id("laid"), (StructurePieceType.ContextlessType) Piece::new);

	/** What may be drawn above and under the middle. */
	private static final int ABOVE = 40, UNDER = 24;

	private final Identifier feature;

	private LaidStructure(StructureSettings settings, Identifier feature) {
		super(settings);
		this.feature = feature;
	}

	/** Forces class loading, thus registration. */
	public static void bootstrap() {
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		// Costs little, and most places are elsewhere.
		if (!context.couldValidBiomeExistOnTopOfChunkCenter()) return Optional.empty();
		if (!(context.registryAccess().lookupOrThrow(Registries.FEATURE).getValue(ResourceKey.create(Registries.FEATURE, feature)) instanceof Place place)) return Optional.empty();
		int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
		int high = height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
		int dry = place.dry();
		if (height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG) != high) return Optional.empty();
		for (int px = x - dry; px <= x + dry; px += 7) for (int pz = z - dry; pz <= z + dry; pz += 7) {
			if (height(context, px, pz, Heightmap.Types.WORLD_SURFACE_WG) != height(context, px, pz, Heightmap.Types.OCEAN_FLOOR_WG)) return Optional.empty();
		}
		var biome = context.biomeResolver().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(high), QuartPos.fromBlock(z));
		// Its needles of clay rise after the heights are known.
		if (biome.is(Biomes.ERODED_BADLANDS)) return Optional.empty();
		Ground.Cover cover = Place.cover(biome);
		Ground.Heights heights = (dx, dz) -> height(context, x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG);
		Ground land = Ground.measure(heights, cover);
		if (!place.suits(land)) return Optional.empty();
		int base = land.level(12);
		if (base + ABOVE > context.heightAccessor().getMaxY() || base - UNDER < context.heightAccessor().getMinY()) return Optional.empty();
		BlockPos middle = new BlockPos(x, base, z);
		return Optional.of(new GenerationStub(middle, builder -> builder.addPiece(new Piece(feature, middle, land, Place.seed(context.seed(), x, z)))));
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
			if (level.registryAccess().lookupOrThrow(Registries.FEATURE).getValue(ResourceKey.create(Registries.FEATURE, feature)) instanceof Place place) Stamp.put(sketch(place), level, middle, chunk);
			else McuMod.LOGGER.error("Unknown place {}", feature);
		}

		private synchronized Sketch sketch(Place place) {
			Sketch drawn = sketch.get();
			if (drawn == null) {
				int[] around = land.heights().clone();
				for (int i = 0; i < around.length; i++) around[i] -= middle.getY();
				drawn = new Sketch(new Ground(around, land.cover()), seed);
				place.draw(drawn);
				sketch = new SoftReference<>(drawn);
			}
			return drawn;
		}
	}
}
