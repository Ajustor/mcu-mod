package com.mcumod.phases.phase3.morag;

import com.mcumod.core.world.Scenery;
import com.mcumod.core.world.Sketch;
import com.mcumod.core.world.Touches;
import com.mcumod.phases.phase2.entity.Orloni;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.morag.LightFieldBlock;
import com.mcumod.phases.phase2.morag.MoragBlocks;
import com.mcumod.phases.phase3.morag.MoragLand.Mat;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;

/** Builds Morag after {@link MoragLand}, as it is when the sea is high: the same in every world, chunk by chunk, in any order. */
public final class MoragGenerator extends FlatLevelSource {

	public static final MapCodec<MoragGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(FlatLevelSource::settings)).apply(i, MoragGenerator::new));

	private static final class Palette {
		static final BlockState WATER = Blocks.WATER.defaultBlockState();
		static final Map<Mat, BlockState> OF = new EnumMap<>(Mat.class);

		static {
			for (Mat mat : Mat.values()) OF.put(mat, state(mat));
		}

		static BlockState at(MoragLand.Column column, int y) {
			BlockState state = OF.get(column.at(y));
			return !column.wet(y) ? state : state.isAir() ? WATER : state.trySetValue(BlockStateProperties.WATERLOGGED, true);
		}

		private static BlockState state(Mat mat) {
			return switch (mat) {
				case AIR -> Blocks.AIR.defaultBlockState();
				case BEDROCK -> Blocks.BEDROCK.defaultBlockState();
				case PRISMARINE -> Blocks.PRISMARINE.defaultBlockState();
				case TUFF -> Blocks.TUFF.defaultBlockState();
				case DEEPSLATE -> Blocks.DEEPSLATE.defaultBlockState();
				case BASALT -> Blocks.BASALT.defaultBlockState();
				case SMOOTH_BASALT -> Blocks.SMOOTH_BASALT.defaultBlockState();
				case BLACKSTONE -> Blocks.BLACKSTONE.defaultBlockState();
				case SAND -> Blocks.SAND.defaultBlockState();
				case GRAVEL -> Blocks.GRAVEL.defaultBlockState();
				case CLAY -> Blocks.CLAY.defaultBlockState();
				case MOSS -> Blocks.MOSS_BLOCK.defaultBlockState();
				case BRICK -> Blocks.PRISMARINE_BRICKS.defaultBlockState();
				case DARK -> Blocks.DARK_PRISMARINE.defaultBlockState();
				case CRACKED -> Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
				case LANTERN -> Blocks.SEA_LANTERN.defaultBlockState();
				case RUNE -> MoragBlocks.RUNE.defaultBlockState();
				case BONE_X -> Scenery.along(Blocks.BONE_BLOCK, Direction.Axis.X);
				case BONE_Y -> Blocks.BONE_BLOCK.defaultBlockState();
				case BONE_Z -> Scenery.along(Blocks.BONE_BLOCK, Direction.Axis.Z);
				case FIELD_X -> MoragBlocks.FIELD.defaultBlockState();
				case FIELD_Z -> MoragBlocks.FIELD.defaultBlockState().setValue(LightFieldBlock.AXIS, Direction.Axis.Z);
				case PLATE -> Blocks.STONE_PRESSURE_PLATE.defaultBlockState();
				case POOL -> WATER;
				case FALL -> WATER.setValue(LiquidBlock.LEVEL, 8);
				case STEP_N -> steps(Direction.NORTH);
				case STEP_S -> steps(Direction.SOUTH);
				case STEP_E -> steps(Direction.EAST);
				case STEP_W -> steps(Direction.WEST);
				case OVER_E -> Scenery.stepsUpsideDown(Blocks.DARK_PRISMARINE_STAIRS, Direction.EAST);
				case OVER_W -> Scenery.stepsUpsideDown(Blocks.DARK_PRISMARINE_STAIRS, Direction.WEST);
				case SLAB -> Blocks.DARK_PRISMARINE_SLAB.defaultBlockState();
				case SLAB_TOP -> Scenery.upper(Blocks.DARK_PRISMARINE_SLAB);
				case POST -> Blocks.PRISMARINE_WALL.defaultBlockState();
				case CHAIN -> Blocks.IRON_CHAIN.defaultBlockState();
				case SOUL_LANTERN -> Blocks.SOUL_LANTERN.defaultBlockState();
				case SOUL_HANGING -> Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
				case SKULL -> Blocks.SKELETON_SKULL.defaultBlockState();
				case WEB -> Blocks.COBWEB.defaultBlockState();
				case POT -> Blocks.DECORATED_POT.defaultBlockState();
				case LECTERN -> Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.SOUTH).setValue(LecternBlock.HAS_BOOK, true);
				case SIGN -> Blocks.WARPED_WALL_SIGN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
				case CAMPFIRE -> Blocks.SOUL_CAMPFIRE.defaultBlockState();
				case RUG -> Blocks.CARPET.pick(DyeColor.BROWN).defaultBlockState();
				case BARREL -> Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
				case CHEST -> Blocks.CHEST.defaultBlockState();
				case STAND -> Morag.STAND.defaultBlockState();
			};
		}

		private static BlockState steps(Direction up) {
			return Scenery.steps(Blocks.DARK_PRISMARINE_STAIRS, up);
		}
	}

	private MoragGenerator(FlatLevelGeneratorSettings settings) {
		super(settings);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	/** How high up rain turns to snow is counted from there. */
	@Override
	public int getSeaLevel() {
		return Tide.HIGH;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structures,
			BiomeManager biomes, WorldGenRegion region, Set<Holder<Biome>> possible) {
		ChunkPos pos = chunk.getPos();
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
			MoragLand.Column column = MoragLand.column(pos.getBlockX(x), pos.getBlockZ(z));
			for (int y = MoragLand.LOWEST; y <= Math.max(column.top(), Tide.HIGH - 1); y++) {
				BlockState state = Palette.at(column, y);
				if (!state.isAir()) chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, state, false);
			}
		}
		for (var section : chunk.getSections()) section.recalcBlockCounts(); // Lithium keeps its own, see MirrorGenerator
		Heightmap.primeHeightmaps(chunk, EnumSet.allOf(Heightmap.Types.class));
		return CompletableFuture.completedFuture(chunk);
	}

	/** What was left there, by people and by the sea, and the vermin that lives in it. */
	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		ChunkPos here = chunk.getPos();
		// Barrels, skulls and the like are only themselves once the world has put them down.
		for (int i = 0; i < chunk.getSections().length; i++) {
			var section = chunk.getSection(i);
			if (!section.maybeHas(BlockState::hasBlockEntity)) continue;
			for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
				BlockState state = section.getBlockState(x, y, z);
				if (state.hasBlockEntity()) level.setBlock(new BlockPos(here.getBlockX(x), chunk.getSectionYFromSectionIndex(i) * 16 + y, here.getBlockZ(z)), state, Block.UPDATE_CLIENTS);
			}
		}
		for (DrownedTemple.Thing thing : DrownedTemple.things()) touch(level, here, thing.x(), thing.y(), thing.z(), switch (thing.kind()) {
			case CRYPT_LOOT -> Touches.loot("morag_crypt");
			case LOOTER_LOOT -> Touches.loot("morag_looter");
			case LOG -> Touches.book("morag_tide", "Halfnut", 4);
			case SIGN -> Touches.sign("morag", DyeColor.LIGHT_BLUE, true);
			case ORLONI -> Touches.somebody(l -> new Orloni(Phase2Entities.ORLONI, l), one -> one.setHomeTo(one.blockPosition(), Orloni.ROAMS));
		});
		for (MoragLand.Ruin ruin : MoragLand.Ruin.around(here.getMiddleBlockX(), here.getMiddleBlockZ())) touch(level, here, ruin.x(), ruin.floor(), ruin.z(), Touches.loot("morag_ruin"));
	}

	private static void touch(WorldGenLevel level, ChunkPos here, int x, int y, int z, Sketch.Touch touch) {
		if (x >> 4 == here.x() && z >> 4 == here.z()) touch.apply(level, new BlockPos(x, y, z), Rotation.NONE);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
		MoragLand.Column column = MoragLand.column(x, z);
		for (int y = Math.max(column.top(), Tide.HIGH - 1); y >= MoragLand.LOWEST; y--) if (type.isOpaque().test(Palette.at(column, y))) return y + 1;
		return level.getMinY();
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		BlockState[] states = new BlockState[MoragLand.HIGHEST - MoragLand.LOWEST + 1];
		MoragLand.Column column = MoragLand.column(x, z);
		for (int i = 0; i < states.length; i++) states[i] = Palette.at(column, MoragLand.LOWEST + i);
		return new NoiseColumn(MoragLand.LOWEST, states);
	}
}
