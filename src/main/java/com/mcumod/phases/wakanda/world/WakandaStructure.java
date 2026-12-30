package com.mcumod.phases.wakanda.world;

import com.mcumod.McuMod;
import com.mcumod.core.world.LaidStructure;
import com.mcumod.phases.wakanda.WakandaPlan;
import com.mojang.serialization.MapCodec;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * The hidden city, as the game knows it: one piece ten chunks wide, drawn by each chunk for itself. It takes dry and rather even ground,
 * and yields to whatever else really stands around: nothing that was there before it moves because of it.
 */
public final class WakandaStructure extends Structure {

	public static final MapCodec<WakandaStructure> CODEC = simpleCodec(WakandaStructure::new);

	private static final StructureType<WakandaStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, McuMod.id("wakanda"), () -> CODEC);
	private static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, McuMod.id("wakanda"), (StructurePieceType.ContextlessType) Piece::new);

	/** Most the ground may rise or fall under the city, around it, and before its gate, for whoever comes on foot. */
	private static final int UNEVEN = 24, STEEP = 24, GENTLE = 11;
	/** A pond that deep is filled in. */
	private static final int POND = 6;
	/** Chunks left to others: to what is made of several pieces, and to a mere ruin. */
	private static final int APART = 9, APART_RUIN = 6;

	private WakandaStructure(StructureSettings settings) {
		super(settings);
	}

	/** Forces class loading, thus registration. */
	public static void bootstrap() {
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
		// Asked first: it costs nothing, and most places are elsewhere.
		if (!biomes().contains(context.biomeResolver().getNoiseBiome(QuartPos.fromBlock(x), 16, QuartPos.fromBlock(z)))) return Optional.empty();
		int[] under = new int[17];
		int wet = 0;
		under[0] = height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
		for (int i = 0; i < 16; i++) {
			int px = around(x, i, i < 8 ? 28 : WakandaPlan.CORE, true), pz = around(z, i, i < 8 ? 28 : WakandaPlan.CORE, false);
			under[i + 1] = height(context, px, pz, Heightmap.Types.WORLD_SURFACE_WG);
			int water = under[i + 1] - height(context, px, pz, Heightmap.Types.OCEAN_FLOOR_WG);
			if (water > POND || water > 0 && ++wet > 4) return Optional.empty();
		}
		Arrays.sort(under);
		int ground = under[8] - 1;
		if (under[16] - 1 - ground > UNEVEN || ground - under[0] + 1 > UNEVEN) return Optional.empty();
		if (ground + WakandaPlan.HIGHEST + 2 > context.heightAccessor().getMaxY() || ground + WakandaPlan.LOWEST - 8 < context.heightAccessor().getMinY()) return Optional.empty();
		int savanna = 0;
		for (int i = 0; i < 8; i++) {
			int px = around(x, i, WakandaPlan.RIM, true), pz = around(z, i, WakandaPlan.RIM, false);
			if (Math.abs(height(context, px, pz, Heightmap.Types.WORLD_SURFACE_WG) - 1 - ground) > (i == 2 ? GENTLE : STEEP)) return Optional.empty();
			if (biomes().contains(context.biomeResolver().getNoiseBiome(QuartPos.fromBlock(px), QuartPos.fromBlock(ground), QuartPos.fromBlock(pz)))) savanna++;
		}
		// Seen from the savanna, what hides it is a savanna.
		if (savanna < 5 || crowded(context)) return Optional.empty();
		BlockPos middle = new BlockPos(x, ground, z);
		return Optional.of(new GenerationStub(middle, builder -> builder.addPiece(new Piece(middle))));
	}

	private static int around(int middle, int i, int far, boolean east) {
		double angle = i * Math.PI / 4;
		return middle + (int) Math.round((east ? Math.cos(angle) : Math.sin(angle)) * far);
	}

	private static int height(GenerationContext context, int x, int z, Heightmap.Types type) {
		return context.chunkGenerator().getFirstFreeHeight(x, z, type, context.heightAccessor(), context.randomState());
	}

	/** Whether something else will really be built nearby, whoever adds it. */
	private boolean crowded(GenerationContext context) {
		int x = context.chunkPos().x(), z = context.chunkPos().z();
		for (StructureSet set : context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)) {
			if (!(set.placement() instanceof RandomSpreadStructurePlacement spread) || set.structures().stream().anyMatch(entry -> entry.structure().value() == this)) continue;
			if (set.structures().stream().noneMatch(entry -> onTheGround(entry.structure().value()))) continue;
			int step = Math.min(APART, spread.spacing());
			for (int dx = -APART; dx <= APART; dx += step) for (int dz = -APART; dz <= APART; dz += step) {
				ChunkPos other = spread.getPotentialStructureChunk(context.seed(), x + dx, z + dz);
				int away = Math.max(Math.abs(other.x() - x), Math.abs(other.z() - z));
				if (away > APART) continue;
				for (StructureSet.StructureSelectionEntry entry : set.structures()) {
					Structure structure = entry.structure().value();
					if (onTheGround(structure) && away <= (structure instanceof JigsawStructure ? APART : APART_RUIN) && structure.findValidGenerationPoint(new GenerationContext(context.registryAccess(), context.chunkGenerator(), context.biomeSource(), context.climateSampler(),
							context.randomState(), context.structureTemplateManager(), context.seed(), other, context.heightAccessor(), structure.biomes()::contains)).isPresent()) return true;
				}
			}
		}
		return false;
	}

	private static boolean onTheGround(Structure structure) {
		return structure.step() == GenerationStep.Decoration.SURFACE_STRUCTURES || structure instanceof LaidStructure;
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}

	private static final class Piece extends StructurePiece {

		private final BlockPos middle;

		Piece(BlockPos middle) {
			super(PIECE, 0, new BoundingBox(middle.getX() - WakandaPlan.RIM, middle.getY() + WakandaPlan.LOWEST, middle.getZ() - WakandaPlan.RIM,
					middle.getX() + WakandaPlan.RIM, middle.getY() + WakandaPlan.HIGHEST, middle.getZ() + WakandaPlan.RIM));
			this.middle = middle;
		}

		Piece(CompoundTag tag) {
			super(PIECE, tag);
			this.middle = middleOf(boundingBox);
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
			WakandaCity.draw(level, middle, chunk, (x, z) -> level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), random);
		}
	}

	/** The middle of the plaza of the city that fills this box. */
	public static BlockPos middleOf(BoundingBox box) {
		return new BlockPos(box.minX() + WakandaPlan.RIM, box.minY() - WakandaPlan.LOWEST, box.minZ() + WakandaPlan.RIM);
	}
}
