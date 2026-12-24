package com.mcumod.core.world;

import com.mcumod.McuMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A small ruin drawn by one of our features, but known to the game as a structure: {@code /locate} finds it. Where they
 * stand (biomes, spacing) is data, written by tools/gen_worldgen.py.
 */
public final class RuinStructure extends Structure {

	public static final MapCodec<RuinStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			settingsCodec(i),
			Identifier.CODEC.fieldOf("feature").forGetter(s -> s.feature),
			Codec.BOOL.optionalFieldOf("in_water", false).forGetter(s -> s.inWater)).apply(i, RuinStructure::new));

	private static final StructureType<RuinStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, McuMod.id("ruin"), () -> CODEC);
	private static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, McuMod.id("ruin"),
			(StructurePieceType.ContextlessType) Piece::new);

	private final Identifier feature;
	private final boolean inWater;

	private RuinStructure(StructureSettings settings, Identifier feature, boolean inWater) {
		super(settings);
		this.feature = feature;
		this.inWater = inWater;
	}

	/** Forces class loading, thus registration. */
	public static void bootstrap() {
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
		int surface = height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
		// The features refuse to stand on water: better no ruin at all than one that is announced and missing.
		if (!inWater && surface > height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG)) return Optional.empty();
		BlockPos origin = new BlockPos(x, surface, z);
		return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new Piece(feature, origin))));
	}

	private static int height(GenerationContext context, int x, int z, Heightmap.Types type) {
		return context.chunkGenerator().getFirstFreeHeight(x, z, type, context.heightAccessor(), context.randomState());
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}

	/** Only as wide as its middle, so that it is drawn once, from the chunk it stands in. */
	private static final class Piece extends StructurePiece {

		private final Identifier feature;

		Piece(Identifier feature, BlockPos origin) {
			super(PIECE, 0, new BoundingBox(origin));
			this.feature = feature;
		}

		Piece(CompoundTag tag) {
			super(PIECE, tag);
			this.feature = Identifier.parse(tag.getStringOr("feature", ""));
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
			tag.putString("feature", feature.toString());
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
				BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
			BlockPos middle = boundingBox.getCenter();
			if (!chunk.isInside(new BlockPos(middle.getX(), chunk.minY(), middle.getZ()))) return;
			Feature drawing = level.registryAccess().lookupOrThrow(Registries.FEATURE).getValue(ResourceKey.create(Registries.FEATURE, feature));
			if (drawing == null) {
				McuMod.LOGGER.error("Unknown feature {}", feature);
				return;
			}
			drawing.place(level, generator, random, level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, middle));
		}
	}
}
