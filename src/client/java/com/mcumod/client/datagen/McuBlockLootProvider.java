package com.mcumod.client.datagen;

import com.mcumod.village.McuVillagers;
import com.mcumod.phases.wakanda.block.WakandaBlocks;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.synth.CradleBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.asgard.AsgardBlocks;
import com.mcumod.phases.phase3.knowhere.KnowhereBlocks;
import com.mcumod.phases.phase3.nidavellir.NidavellirBlocks;
import com.mcumod.phases.phase3.space.SpaceBlocks;
import com.mcumod.phases.phase3.vormir.VormirBlocks;
import com.mcumod.phases.phase3.block.Phase3Blocks;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.jarvis.JarvisDeviceBlock;
import com.mcumod.phases.stark.jarvis.JarvisServerBlock;
import com.mcumod.phases.stark.station.SuitStationBlock;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricBlockLootSubProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** The gantry drops itself; its rack contents are dropped by the block entity, not by the loot table. */
public class McuBlockLootProvider extends FabricBlockLootSubProvider {

	public McuBlockLootProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
		super(output, registries);
	}

	@Override
	public void generate() {
		dropSelf(Phase1Blocks.ARMOR_GANTRY);
		dropSelf(Phase1Blocks.TESSERACT);
		add(Phase2Items.CRADLE, createSinglePropConditionTable(Phase2Items.CRADLE, CradleBlock.PART, BedPart.FOOT));
		dropSelf(Phase3Blocks.HEART_SHAPED_HERB);
		AsgardBlocks.all().forEach(this::dropSelf);
		NidavellirBlocks.all().forEach(this::dropSelf);
		KnowhereBlocks.all().forEach(this::dropSelf);
		dropSelf(KnowhereBlocks.SAPLING);
		dropSelf(com.mcumod.phases.cosmic.LightEngineBlock.ENGINE);
		dropSelf(com.mcumod.phases.multiverse.MultiverseModule.BREACHER);
		VormirBlocks.all().forEach(this::dropSelf);
		WakandaBlocks.all().forEach(this::dropSelf);
		dropSelf(BaseDomes.GENERATOR);
		StarkBlocks.all().stream().filter(block -> block != StarkBlocks.STATION && block != StarkBlocks.PLATFORM && block != StarkBlocks.RING && block != StarkBlocks.POD_STATION && block != StarkBlocks.LINE && block != StarkBlocks.JARVIS_SERVER && !(block instanceof JarvisDeviceBlock)).forEach(this::dropSelf);
		add(StarkBlocks.STATION, createSinglePropConditionTable(StarkBlocks.STATION, SuitStationBlock.HALF, SuitStationBlock.Half.LOWER)); // once for both halves
		add(StarkBlocks.JARVIS_SERVER, createSinglePropConditionTable(StarkBlocks.JARVIS_SERVER, JarvisServerBlock.HALF, DoubleBlockHalf.LOWER));
		dropSelf(StarkBlocks.JARVIS_SPEAKER);
		for (Block named : List.of(StarkBlocks.JARVIS_RELAY, StarkBlocks.JARVIS_SENSOR)) add(named, createNameableBlockEntityTable(named)); // with its name
		McuVillagers.all().forEach(job -> dropSelf(job.block()));
		for (Block ore : List.of(Phase1Blocks.PALLADIUM_ORE, Phase1Blocks.DEEPSLATE_PALLADIUM_ORE)) add(ore, createOreDrop(ore, Phase1Items.RAW_PALLADIUM));
		for (Block ore : List.of(Phase1Blocks.TITANIUM_ORE, Phase1Blocks.DEEPSLATE_TITANIUM_ORE)) add(ore, createOreDrop(ore, Phase1Items.RAW_TITANIUM));
		for (Block block : List.of(SpaceBlocks.ROCK, SpaceBlocks.CRUST, SpaceBlocks.COMPRESSOR)) dropSelf(block);
		add(SpaceBlocks.PALLADIUM_ORE, createOreDrop(SpaceBlocks.PALLADIUM_ORE, Phase1Items.RAW_PALLADIUM));
		add(SpaceBlocks.VIBRANIUM_ORE, createOreDrop(SpaceBlocks.VIBRANIUM_ORE, Phase1Items.RAW_VIBRANIUM));
		add(Phase1Blocks.URU_ORE, createOreDrop(Phase1Blocks.URU_ORE, Phase3Items.RAW_URU));
		add(Phase1Blocks.VIBRANIUM_ORE, createOreDrop(Phase1Blocks.VIBRANIUM_ORE, Phase1Items.RAW_VIBRANIUM));
	}
}
