package com.mcumod.core.world;

import com.mcumod.McuMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * A small ruin drawn by one of our features, but known to the game as a structure: {@code /locate} finds it. Where they
 * stand (biomes, spacing) is data, written by tools/gen_worldgen.py.
 */
public final class RuinStructure extends Structure {

	public static final MapCodec<RuinStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			settingsCodec(i),
			Identifier.CODEC.fieldOf("feature").forGetter(s -> s.feature),
			Codec.BOOL.optionalFieldOf("in_water", false).forGetter(s -> s.inWater),
			ResourceKey.codec(Registries.STRUCTURE_SET).listOf().optionalFieldOf("apart_from", List.of()).forGetter(s -> s.apart),
			Codec.INT.optionalFieldOf("headroom", 0).forGetter(s -> s.headroom),
			Identifier.CODEC.optionalFieldOf("around").forGetter(s -> s.around)).apply(i, RuinStructure::new));

	private static final StructureType<RuinStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, McuMod.id("ruin"), () -> CODEC);
	private static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, McuMod.id("ruin"),
			(StructurePieceType.ContextlessType) Piece::new);

	private static final int APART = 4;
	/** Of those that stand around it: how many, and how far from its middle. */
	private static final int AROUND = 8, AWAY = 26;

	private final Identifier feature;
	private final boolean inWater;
	/** Others it leaves room to: the game itself only knows of one such set. */
	private final List<ResourceKey<StructureSet>> apart;
	/** Blocks there must be between the ground and the top of the world. */
	private final int headroom;
	/** Another feature, drawn all around on the ground there is: the houses of a town. */
	private final Optional<Identifier> around;

	private RuinStructure(StructureSettings settings, Identifier feature, boolean inWater, List<ResourceKey<StructureSet>> apart, int headroom, Optional<Identifier> around) {
		super(settings);
		this.feature = feature;
		this.inWater = inWater;
		this.apart = apart;
		this.headroom = headroom;
		this.around = around;
	}

	/** Forces class loading, thus registration. */
	public static void bootstrap() {
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		if (crowded(context)) return Optional.empty();
		int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
		int surface = height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
		if (surface + headroom > context.heightAccessor().getMaxY()) return Optional.empty();
		// The features refuse to stand on water: better no ruin at all than one that is announced and missing.
		if (!inWater && surface > height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG)) return Optional.empty();
		BlockPos origin = new BlockPos(x, surface, z);
		return Optional.of(new GenerationStub(origin, builder -> {
			builder.addPiece(new Piece(feature, origin, inWater));
			// On a circle, so that the middle of it all stays where it is. They look after themselves on water.
			around.ifPresent(house -> {
				for (int i = 0; i < AROUND; i++) {
					double angle = Math.PI * 2 * (i + 0.5) / AROUND;
					builder.addPiece(new Piece(house, origin.offset((int) Math.round(Math.cos(angle) * AWAY), 0, (int) Math.round(Math.sin(angle) * AWAY)), true));
				}
			});
		}));
	}

	/** Whether one of the others may stand within a few chunks. */
	private boolean crowded(GenerationContext context) {
		int x = context.chunkPos().x(), z = context.chunkPos().z();
		for (ResourceKey<StructureSet> key : apart) {
			StructureSet set = context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(key);
			if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement spread)) continue;
			for (int dx = -APART; dx <= APART; dx += APART) for (int dz = -APART; dz <= APART; dz += APART) {
				ChunkPos other = spread.getPotentialStructureChunk(context.seed(), x + dx, z + dz);
				if (Math.max(Math.abs(other.x() - x), Math.abs(other.z() - z)) <= APART) return true;
			}
		}
		return false;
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

		/** As far as a ruin may move: the widest one still fits in the chunks around, all that may be written to. */
		private static final int SHIFT = 8;

		private final Identifier feature;
		private final boolean inWater;

		Piece(Identifier feature, BlockPos origin, boolean inWater) {
			super(PIECE, 0, new BoundingBox(origin));
			this.feature = feature;
			this.inWater = inWater;
		}

		Piece(CompoundTag tag) {
			super(PIECE, tag);
			this.feature = Identifier.parse(tag.getStringOr("feature", ""));
			this.inWater = tag.getBooleanOr("in_water", true);
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
			tag.putString("feature", feature.toString());
			tag.putBoolean("in_water", inWater);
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
			drawing.place(level, generator, random, inWater ? surface(level, middle) : dryGround(level, middle));
		}

		private static BlockPos surface(WorldGenLevel level, BlockPos at) {
			return level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, at);
		}

		/**
		 * Caves are dug after the place was chosen and announced: one may have opened there, full of water. The nearest
		 * dry ground then, or the water filled up to stand on.
		 */
		private static BlockPos dryGround(WorldGenLevel level, BlockPos middle) {
			BlockPos best = null;
			for (BlockPos near : BlockPos.betweenClosed(middle.offset(-SHIFT, 0, -SHIFT), middle.offset(SHIFT, 0, SHIFT))) {
				if (best != null && flat(near, middle) >= flat(best, middle)) continue;
				BlockPos top = surface(level, near);
				if (level.getFluidState(top.below()).isEmpty()) best = top;
			}
			if (best != null) return best;
			BlockPos top = surface(level, middle);
			for (BlockPos.MutableBlockPos pos = top.below().mutable(); pos.getY() > level.getMinY() && !level.getFluidState(pos).isEmpty(); pos.move(0, -1, 0)) {
				level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
			}
			return top;
		}

		private static int flat(BlockPos a, BlockPos b) {
			int dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
			return dx * dx + dz * dz;
		}
	}
}
