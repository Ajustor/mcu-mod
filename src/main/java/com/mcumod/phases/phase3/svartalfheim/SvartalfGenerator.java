package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.world.AetherBlocks;
import com.mcumod.phases.phase2.world.AetherLightBlock;
import com.mcumod.phases.phase2.world.AetherLightBlockEntity;
import com.mcumod.phases.phase3.svartalfheim.SvartalfPlan.Mat;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.storage.loot.LootTable;

/** Builds the world of the Dark Elves after {@link SvartalfPlan}: the same in every world, chunk by chunk, in any order. */
public final class SvartalfGenerator extends FlatLevelSource {

	public static final MapCodec<SvartalfGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(FlatLevelSource::settings)).apply(i, SvartalfGenerator::new));

	private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("chests/svartalf_wreck"));

	private static final class Palette {
		static final Map<Mat, BlockState> OF = new EnumMap<>(Mat.class);

		static {
			for (Mat mat : Mat.values()) OF.put(mat, state(mat));
		}

		private static BlockState state(Mat mat) {
			return switch (mat) {
				case AIR -> Blocks.AIR.defaultBlockState();
				case BEDROCK -> Blocks.BEDROCK.defaultBlockState();
				case ASH -> Blocks.CONCRETE_POWDER.pick(DyeColor.BLACK).defaultBlockState();
				case ASH_GREY -> Blocks.CONCRETE_POWDER.pick(DyeColor.GRAY).defaultBlockState();
				case CRUST -> Blocks.TUFF.defaultBlockState();
				case ROCK -> Blocks.BASALT.defaultBlockState();
				case ROCK_DEEP -> Blocks.DEEPSLATE.defaultBlockState();
				case BASALT -> Blocks.SMOOTH_BASALT.defaultBlockState();
				case BASALT_DARK, RAW -> Blocks.BLACKSTONE.defaultBlockState();
				case PAVING, TILE, SEAM -> Blocks.DEEPSLATE_TILES.defaultBlockState();
				case PAVING_WORN, HULL_WORN -> Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState();
				case INLAY, STONE, FRAME -> Blocks.POLISHED_BLACKSTONE.defaultBlockState();
				case LAMP -> Blocks.LANTERN.defaultBlockState();
				case BRICK -> Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
				case BRICK_WORN -> Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
				case SIGN -> Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
				case OBSIDIAN -> Blocks.OBSIDIAN.defaultBlockState();
				case VEIN -> AetherBlocks.VEIN.defaultBlockState();
				case LIGHT, HEART -> AetherBlocks.LIGHT.defaultBlockState();
				case FLOOR, DECK, EDGE -> Blocks.POLISHED_DEEPSLATE.defaultBlockState();
				case STEP -> Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
				case SLAB -> Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState();
				case CANDLES -> Blocks.DYED_CANDLE.pick(DyeColor.BLACK).defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true);
				case CLOTH -> Blocks.CARPET.pick(DyeColor.RED).defaultBlockState();
				case ALTAR -> Svartalfheim.ALTAR.defaultBlockState();
				case HULL -> Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState();
				case POD -> Blocks.TINTED_GLASS.defaultBlockState();
				case WINDOW -> Blocks.STAINED_GLASS.pick(DyeColor.GRAY).defaultBlockState();
				case SHIP_LAMP -> Blocks.SEA_LANTERN.defaultBlockState();
				case GLIM -> Blocks.SOUL_LANTERN.defaultBlockState();
			};
		}
	}

	private SvartalfGenerator(FlatLevelGeneratorSettings settings) {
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
			SvartalfPlan.Column column = SvartalfPlan.column(wx, wz);
			for (int y = SvartalfPlan.LOWEST; y <= column.top(); y++) {
				Mat mat = column.at(y);
				if (mat != Mat.AIR) chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, Palette.OF.get(mat), false);
			}
		}
		for (var section : chunk.getSections()) section.recalcBlockCounts(); // Lithium keeps its own, see MirrorGenerator
		Heightmap.primeHeightmaps(chunk, EnumSet.allOf(Heightmap.Types.class));
		return CompletableFuture.completedFuture(chunk);
	}

	/** The guard, what lies in the ships and beside the hall, and what holds the stones that never came down. */
	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		for (BlockPos at : Svartalfheim.chests()) {
			if (!isIn(chunk, at)) continue;
			level.setBlock(at, Blocks.CHEST.defaultBlockState(), 2);
			RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), at, LOOT);
		}
		BlockPos heart = new BlockPos(0, AetherMonolith.HEART, 0);
		if (isIn(chunk, heart)) {
			level.setBlock(heart, AetherBlocks.LIGHT.defaultBlockState().setValue(AetherLightBlock.HEART, true), 2);
			if (level.getBlockEntity(heart) instanceof AetherLightBlockEntity light) light.hold(AetherMonolith.adrift().stream()
					.map(stone -> new AetherLightBlockEntity.Stone(new BlockPos(stone.x(), stone.y(), stone.z()), Palette.OF.get(stone.mat()), stone.group())).toList(), List.of());
		}
		if (isIn(chunk, Svartalfheim.SENTINEL_POST.pos())) level.addFreshEntityWithPassengers(Svartalfheim.SENTINEL_POST.settle(level.getLevel()));
	}

	private static boolean isIn(ChunkAccess chunk, BlockPos pos) {
		return pos.getX() >> 4 == chunk.getPos().x() && pos.getZ() >> 4 == chunk.getPos().z();
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
		SvartalfPlan.Column column = SvartalfPlan.column(x, z);
		for (int y = column.top(); y >= SvartalfPlan.LOWEST; y--) if (type.isOpaque().test(Palette.OF.get(column.at(y)))) return y + 1;
		return level.getMinY();
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		BlockState[] states = new BlockState[SvartalfPlan.HIGHEST - SvartalfPlan.LOWEST + 1];
		SvartalfPlan.Column column = SvartalfPlan.column(x, z);
		for (int i = 0; i < states.length; i++) states[i] = Palette.OF.get(column.at(SvartalfPlan.LOWEST + i));
		return new NoiseColumn(SvartalfPlan.LOWEST, states);
	}
}
