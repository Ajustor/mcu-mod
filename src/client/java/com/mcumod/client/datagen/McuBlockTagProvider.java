package com.mcumod.client.datagen;

import com.mcumod.McuMod;
import com.mcumod.phases.invasion.InvasionBlocks;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase3.asgard.AsgardBlocks;
import com.mcumod.phases.phase3.knowhere.KnowhereBlocks;
import com.mcumod.phases.phase3.nidavellir.NidavellirBlocks;
import com.mcumod.phases.phase3.space.SpaceBlocks;
import com.mcumod.phases.phase3.vormir.VormirBlocks;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.wakanda.block.WakandaBlocks;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mcumod.village.McuVillagers;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagsProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class McuBlockTagProvider extends FabricTagsProvider.BlockTagsProvider {

	public McuBlockTagProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	protected void addTags(HolderLookup.Provider registries) {
		builder(BlockTags.MINEABLE_WITH_PICKAXE).add(Phase1Blocks.ARMOR_GANTRY_KEY);
		builder(BlockTags.NEEDS_IRON_TOOL).add(Phase1Blocks.ARMOR_GANTRY_KEY);
		for (Block ore : Phase1Blocks.ores()) {
			builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(ore));
			builder(ore == Phase1Blocks.VIBRANIUM_ORE || ore == Phase1Blocks.URU_ORE ? BlockTags.NEEDS_DIAMOND_TOOL : BlockTags.NEEDS_IRON_TOOL).add(key(ore));
		}
		builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(Phase1Blocks.TESSERACT)).add(key(Phase1Blocks.WORLD_TREE)).add(key(com.mcumod.phases.phase2.morag.MoragBlocks.FIELD)).add(key(com.mcumod.phases.phase2.morag.MoragBlocks.RUNE)).add(key(com.mcumod.phases.phase2.item.Phase2Items.CRADLE)).add(key(McuVillagers.STARK_ENGINEER.block()));
		builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(Phase1Blocks.VIOLET_VEIN)).add(key(com.mcumod.phases.phase2.world.AetherBlocks.VEIN));
		for (Block block : com.mcumod.phases.story.world.HydraBlocks.all()) builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(block));
		for (Block block : AsgardBlocks.all()) builder(block == AsgardBlocks.LEAVES ? BlockTags.LEAVES : BlockTags.MINEABLE_WITH_PICKAXE).add(key(block));
		builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(VormirBlocks.ROCK)).add(key(VormirBlocks.CARVED));
		builder(BlockTags.MINEABLE_WITH_SHOVEL).add(key(VormirBlocks.SAND));
		builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(com.mcumod.phases.cosmic.LightEngineBlock.ENGINE)).add(key(com.mcumod.phases.multiverse.MultiverseModule.BREACHER));
		for (Block block : KnowhereBlocks.all()) builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(block));
		for (Block block : NidavellirBlocks.all()) builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(block));
		builder(BlockTags.MINEABLE_WITH_PICKAXE).addOptional(ResourceKey.create(Registries.BLOCK, McuMod.id("arc_motor"))); // only with Create
		for (Block block : SpaceBlocks.all()) builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(block));
		for (Block block : StarkBlocks.all()) builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(block));
		builder(BlockTags.NEEDS_IRON_TOOL).add(key(SpaceBlocks.PALLADIUM_ORE));
		builder(BlockTags.NEEDS_DIAMOND_TOOL).add(key(SpaceBlocks.VIBRANIUM_ORE));
		builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(InvasionBlocks.PORTAL_DEVICE)).add(key(com.mcumod.phases.ultron.block.UltronBlocks.SHELL));
		builder(BlockTags.NEEDS_IRON_TOOL).add(key(InvasionBlocks.PORTAL_DEVICE));
		for (Block block : WakandaBlocks.all()) builder(block == WakandaBlocks.THATCH ? BlockTags.MINEABLE_WITH_HOE : BlockTags.MINEABLE_WITH_PICKAXE).add(key(block));
		builder(BlockTags.STAIRS).add(key(WakandaBlocks.STAIRS));
		// Whoever may take it digs it out; nothing else moves or eats it.
		builder(BlockTags.MINEABLE_WITH_PICKAXE).add(key(BaseDomes.GENERATOR));
		builder(BlockTags.WITHER_IMMUNE).add(key(BaseDomes.GENERATOR));
		builder(BlockTags.DRAGON_IMMUNE).add(key(BaseDomes.GENERATOR));
		builder(net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags.RELOCATION_NOT_SUPPORTED).add(key(BaseDomes.GENERATOR));
		naturalGround();
		builder(BlockTags.MINEABLE_WITH_AXE).add(key(McuVillagers.MYSTIC_MASTER.block())).add(key(McuVillagers.WAKANDAN_TRADER.block()));
	}

	/** What the land is made of: a dome over a base carries it inwards, and looks through all the rest. */
	private void naturalGround() {
		var ground = builder(com.mcumod.core.energy.GroundSurvey.NATURAL);
		for (var tag : java.util.List.of(BlockTags.DIRT, BlockTags.GRASS_BLOCKS, BlockTags.MUD, BlockTags.MOSS_BLOCKS, BlockTags.SAND, BlockTags.BADLANDS_TERRACOTTA, BlockTags.BASE_STONE_OVERWORLD,
				BlockTags.BASE_STONE_NETHER, BlockTags.NYLIUM, BlockTags.ORES, BlockTags.ICE)) ground.addOptionalTag(tag);
		for (Block block : new Block[] {Blocks.PODZOL, Blocks.MYCELIUM, Blocks.GRAVEL, Blocks.SUSPICIOUS_GRAVEL, Blocks.CLAY, Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW,
				Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK, Blocks.SULFUR, Blocks.CINNABAR, Blocks.SMOOTH_BASALT, Blocks.SOUL_SAND, Blocks.SOUL_SOIL, Blocks.MAGMA_BLOCK, Blocks.OBSIDIAN, Blocks.END_STONE, Blocks.SCULK,
				Blocks.INFESTED_STONE, Blocks.INFESTED_DEEPSLATE, Blocks.BEDROCK, VormirBlocks.ROCK, VormirBlocks.SAND, SpaceBlocks.ROCK, SpaceBlocks.CRUST}) ground.add(key(block));
	}

	private static ResourceKey<Block> key(Block block) {
		return BuiltInRegistries.BLOCK.getResourceKey(block).orElseThrow();
	}
}
