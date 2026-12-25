package com.mcumod.phases.phase3.nidavellir;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase3.nidavellir.NidavellirPlan.Mat;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.BlastFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;

/** Builds Nidavellir after {@link NidavellirPlan}: the same in every world, chunk by chunk, in any order. */
public final class NidavellirGenerator extends FlatLevelSource {

	public static final MapCodec<NidavellirGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(FlatLevelSource::settings)).apply(i, NidavellirGenerator::new));

	private static final class Palette {
		static final Map<Mat, BlockState> OF = new EnumMap<>(Mat.class);

		static {
			for (Mat mat : Mat.values()) OF.put(mat, state(mat));
		}

		private static BlockState state(Mat mat) {
			return switch (mat) {
				case AIR -> Blocks.AIR.defaultBlockState();
				case STAR -> NidavellirBlocks.STAR_HEART.defaultBlockState();
				case CRUST -> NidavellirBlocks.STAR_CRUST.defaultBlockState();
				case STEEL -> NidavellirBlocks.STEEL.defaultBlockState();
				case DARK -> NidavellirBlocks.PLATE.defaultBlockState();
				case RIB -> NidavellirBlocks.RIB.defaultBlockState();
				case BRICK -> NidavellirBlocks.BRICK.defaultBlockState();
				case GRATE -> Blocks.POLISHED_BASALT.defaultBlockState();
				case LAMP -> Blocks.OCHRE_FROGLIGHT.defaultBlockState();
				case EMBER -> Blocks.SHROOMLIGHT.defaultBlockState();
				case GLASS -> Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE).defaultBlockState();
				case ROCK -> Blocks.DEEPSLATE.defaultBlockState();
				case ICE -> Blocks.PACKED_ICE.defaultBlockState();
				case URU -> Phase1Blocks.URU_ORE.defaultBlockState();
				case LAVA -> Blocks.LAVA.defaultBlockState();
				case ANVIL -> Blocks.ANVIL.defaultBlockState();
				case FURNACE -> Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlastFurnaceBlock.FACING, Direction.EAST);
				case CHAIN -> Blocks.IRON_CHAIN.defaultBlockState();
				case CRUCIBLE -> NidavellirBlocks.CRUCIBLE.defaultBlockState();
				case IRIS -> NidavellirBlocks.IRIS.defaultBlockState();
				case HANDLE -> NidavellirBlocks.HANDLE.defaultBlockState();
				case CHEST -> Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
			};
		}
	}

	private NidavellirGenerator(FlatLevelGeneratorSettings settings) {
		super(settings);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structures,
			BiomeManager biomes, WorldGenRegion region, Set<Holder<Biome>> possible) {
		ChunkPos pos = chunk.getPos();
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
			int wx = pos.getBlockX(x), wz = pos.getBlockZ(z);
			if (NidavellirPlan.isVoid(wx, wz)) continue;
			for (int y = NidavellirPlan.LOWEST; y <= NidavellirPlan.HIGHEST; y++) {
				Mat mat = NidavellirPlan.at(wx, y, wz);
				if (mat == Mat.AIR || mat == Mat.CHEST) continue;
				BlockState state = Palette.OF.get(mat);
				chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, state, false);
				if (state.hasBlockEntity()) blank(chunk, wx, y, wz);
			}
		}
		for (var section : chunk.getSections()) section.recalcBlockCounts(); // Lithium keeps its own, see MirrorGenerator
		Heightmap.primeHeightmaps(chunk, EnumSet.allOf(Heightmap.Types.class));
		return CompletableFuture.completedFuture(chunk);
	}

	/** "DUMMY" is how the game's own generation asks for a new block entity. */
	private static void blank(ChunkAccess chunk, int x, int y, int z) {
		CompoundTag tag = new CompoundTag();
		tag.putInt("x", x);
		tag.putInt("y", y);
		tag.putInt("z", z);
		tag.putString("id", "DUMMY");
		chunk.setBlockEntityNbt(tag);
	}

	/** Eitri, and what is left of the dwarves' treasure. */
	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		ChunkPos pos = chunk.getPos();
		BlockPos home = Nidavellir.EITRI.pos(), chest = new BlockPos(NidavellirPlan.CHEST_X, NidavellirPlan.GROUND, NidavellirPlan.CHEST_Z);
		if (home.getX() >> 4 == pos.x() && home.getZ() >> 4 == pos.z()) level.addFreshEntityWithPassengers(Nidavellir.EITRI.settle(level.getLevel()));
		if (chest.getX() >> 4 != pos.x() || chest.getZ() >> 4 != pos.z()) return;
		level.setBlock(chest, Palette.OF.get(Mat.CHEST), 2);
		RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), chest, ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("chests/nidavellir_forge")));
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
		if (NidavellirPlan.isVoid(x, z)) return level.getMinY();
		for (int y = NidavellirPlan.HIGHEST; y >= NidavellirPlan.LOWEST; y--) if (type.isOpaque().test(Palette.OF.get(NidavellirPlan.at(x, y, z)))) return y + 1;
		return level.getMinY();
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		BlockState[] states = new BlockState[NidavellirPlan.HIGHEST - NidavellirPlan.LOWEST + 1];
		for (int i = 0; i < states.length; i++) states[i] = Palette.OF.get(NidavellirPlan.at(x, NidavellirPlan.LOWEST + i, z));
		return new NoiseColumn(NidavellirPlan.LOWEST, states);
	}

	@Override
	public int getSeaLevel() {
		return NidavellirPlan.LOWEST;
	}
}
