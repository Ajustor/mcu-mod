package com.mcumod.phases.phase3.knowhere;

import com.mcumod.phases.phase3.knowhere.KnowherePlan.Mat;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;

/** Builds Knowhere after {@link KnowherePlan}: the same in every world, chunk by chunk, in any order. */
public final class KnowhereGenerator extends FlatLevelSource {

	public static final MapCodec<KnowhereGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(FlatLevelSource::settings)).apply(i, KnowhereGenerator::new));

	private static final class Palette {
		static final Map<Mat, BlockState> OF = new EnumMap<>(Mat.class);

		static {
			for (Mat mat : Mat.values()) OF.put(mat, state(mat));
		}

		private static BlockState state(Mat mat) {
			return switch (mat) {
				case AIR -> Blocks.AIR.defaultBlockState();
				case BONE -> KnowhereBlocks.BONE.defaultBlockState();
				case WORN -> KnowhereBlocks.WORN.defaultBlockState();
				case MARROW -> KnowhereBlocks.MARROW.defaultBlockState();
				case DECK -> KnowhereBlocks.DECK.defaultBlockState();
				case PAVING -> Blocks.DEEPSLATE_TILES.defaultBlockState();
				case LINE -> Blocks.DYED_TERRACOTTA.pick(DyeColor.YELLOW).defaultBlockState();
				case LAMP -> Blocks.OCHRE_FROGLIGHT.defaultBlockState();
				case NEON -> Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
				case COOL -> Blocks.SEA_LANTERN.defaultBlockState();
				case RUST -> KnowhereBlocks.RUST.defaultBlockState();
				case PATINA -> Blocks.CUT_COPPER.waxed().oxidized().defaultBlockState();
				case SHEET -> KnowhereBlocks.SHEET.defaultBlockState();
				case CLAY -> Blocks.DYED_TERRACOTTA.pick(DyeColor.BROWN).defaultBlockState();
				case GLASS -> Blocks.STAINED_GLASS.pick(DyeColor.GRAY).defaultBlockState();
				case POST -> Blocks.POLISHED_BASALT.defaultBlockState();
				case COUNTER -> Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
				case RED -> Blocks.WOOL.pick(DyeColor.RED).defaultBlockState();
				case BLUE -> Blocks.WOOL.pick(DyeColor.BLUE).defaultBlockState();
				case GREEN -> Blocks.WOOL.pick(DyeColor.GREEN).defaultBlockState();
				case PURPLE -> Blocks.WOOL.pick(DyeColor.PURPLE).defaultBlockState();
				case BARREL -> Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
				case CHAIN -> Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.X);
				case LANTERN -> Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
				case BOARD -> KnowhereBlocks.BOARD.defaultBlockState();
				case CASE -> Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE).defaultBlockState();
				case SAPLING -> KnowhereBlocks.SAPLING.defaultBlockState();
				case TABLE -> Blocks.SPRUCE_FENCE.defaultBlockState();
			};
		}
	}

	private KnowhereGenerator(FlatLevelGeneratorSettings settings) {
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
			if (KnowherePlan.isVoid(wx, wz)) continue;
			for (int y = KnowherePlan.LOWEST; y <= KnowherePlan.HIGHEST; y++) {
				Mat mat = KnowherePlan.at(wx, y, wz);
				if (mat == Mat.AIR) continue;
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

	/** Those who live there come with it. */
	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
		if (KnowherePlan.isVoid(x, z)) return level.getMinY();
		for (int y = KnowherePlan.HIGHEST; y >= KnowherePlan.LOWEST; y--) if (type.isOpaque().test(Palette.OF.get(KnowherePlan.at(x, y, z)))) return y + 1;
		return level.getMinY();
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		BlockState[] states = new BlockState[KnowherePlan.HIGHEST - KnowherePlan.LOWEST + 1];
		for (int i = 0; i < states.length; i++) states[i] = Palette.OF.get(KnowherePlan.at(x, KnowherePlan.LOWEST + i, z));
		return new NoiseColumn(KnowherePlan.LOWEST, states);
	}

	@Override
	public int getSeaLevel() {
		return KnowherePlan.LOWEST;
	}
}
