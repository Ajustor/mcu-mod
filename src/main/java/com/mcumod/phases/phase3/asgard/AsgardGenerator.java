package com.mcumod.phases.phase3.asgard;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase3.asgard.AsgardPlan.Mat;
import com.mcumod.phases.phase3.realm.RealmKeeper;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;

/** Builds Asgard after {@link AsgardPlan}: the same in every world, chunk by chunk, in any order. */
public final class AsgardGenerator extends FlatLevelSource {

	public static final MapCodec<AsgardGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(FlatLevelSource::settings)).apply(i, AsgardGenerator::new));

	private static final class Palette {
		static final Map<Mat, BlockState> OF = new EnumMap<>(Mat.class);

		static {
			for (Mat mat : Mat.values()) OF.put(mat, state(mat));
		}

		private static BlockState state(Mat mat) {
			return switch (mat) {
				case AIR -> Blocks.AIR.defaultBlockState();
				case WATER -> Blocks.WATER.defaultBlockState();
				case FALLS -> AsgardBlocks.SEA_FALL.defaultBlockState();
				case ROCK -> Blocks.STONE.defaultBlockState();
				case URU -> Phase1Blocks.URU_ORE.defaultBlockState();
				case DIRT -> Blocks.DIRT.defaultBlockState();
				case GRASS -> Blocks.GRASS_BLOCK.defaultBlockState();
				case SAND -> Blocks.SANDSTONE.defaultBlockState();
				case FLOWER -> Blocks.ALLIUM.defaultBlockState();
				case LOG -> Blocks.BIRCH_LOG.defaultBlockState();
				case LEAVES -> AsgardBlocks.LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
				case MARBLE -> Blocks.SMOOTH_QUARTZ.defaultBlockState();
				case PAVING -> Blocks.CALCITE.defaultBlockState();
				case GOLD -> AsgardBlocks.GOLD.defaultBlockState();
				case TRIM -> AsgardBlocks.TRIM.defaultBlockState();
				case PILLAR, NEEDLE -> AsgardBlocks.PILLAR.defaultBlockState();
				case GLASS -> Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE).defaultBlockState();
				case LAMP -> Blocks.OCHRE_FROGLIGHT.defaultBlockState();
				case BRAZIER -> Blocks.SHROOMLIGHT.defaultBlockState();
				case CARPET -> Blocks.WOOL.pick(DyeColor.RED).defaultBlockState();
				case THRONE -> Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
				case SHELF -> Blocks.BOOKSHELF.defaultBlockState();
				case LAVA -> Blocks.LAVA.defaultBlockState();
				case ANVIL -> Blocks.ANVIL.defaultBlockState();
				case FORGE -> Blocks.BLAST_FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.BlastFurnaceBlock.FACING, Direction.EAST);
				case BENCH -> Blocks.QUARTZ_SLAB.defaultBlockState();
				case RED, ORANGE, YELLOW, GREEN, CYAN, BLUE, VIOLET ->
						AsgardBlocks.BRIDGE.defaultBlockState().setValue(RainbowBridgeBlock.HUE, mat.ordinal() - Mat.RED.ordinal());
			};
		}
	}

	private AsgardGenerator(FlatLevelGeneratorSettings settings) {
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
			AsgardPlan.Column column = AsgardPlan.column(pos.getBlockX(x), pos.getBlockZ(z));
			if (column.isVoid()) continue;
			Mat below = Mat.AIR;
			for (int y = AsgardPlan.LOWEST; y <= AsgardPlan.HIGHEST; y++) {
				Mat mat = column.at(y);
				if (mat == Mat.FLOWER && below != Mat.GRASS) mat = Mat.AIR;
				below = mat;
				if (mat == Mat.AIR) continue;
				BlockState state = Palette.OF.get(mat);
				chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, state, false);
				if (state.hasBlockEntity()) blank(chunk, pos.getBlockX(x), y, pos.getBlockZ(z));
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

	/** Inhabitants and chests. */
	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		ChunkPos pos = chunk.getPos();
		for (RealmKeeper.Post post : Asgard.TOWNSFOLK) {
			if (post.pos().getX() >> 4 == pos.x() && post.pos().getZ() >> 4 == pos.z()) level.addFreshEntityWithPassengers(post.settle(level.getLevel()));
		}
		int[] chest = AsgardPlan.chest(AsgardPlan.isleIn(pos.x(), pos.z()));
		if (chest == null) return;
		BlockPos at = new BlockPos(chest[0], chest[1], chest[2]);
		level.setBlock(at, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), 2);
		RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), at, ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("chests/asgard_temple")));
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
		AsgardPlan.Column column = AsgardPlan.column(x, z);
		for (int y = AsgardPlan.HIGHEST; y >= AsgardPlan.LOWEST; y--) if (type.isOpaque().test(Palette.OF.get(column.at(y)))) return y + 1;
		return level.getMinY();
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		AsgardPlan.Column column = AsgardPlan.column(x, z);
		BlockState[] states = new BlockState[AsgardPlan.HIGHEST - AsgardPlan.LOWEST + 1];
		for (int i = 0; i < states.length; i++) states[i] = Palette.OF.get(column.at(AsgardPlan.LOWEST + i));
		return new NoiseColumn(AsgardPlan.LOWEST, states);
	}

	@Override
	public int getSeaLevel() {
		return AsgardPlan.SEA;
	}
}
