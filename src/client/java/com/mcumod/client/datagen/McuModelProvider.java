package com.mcumod.client.datagen;

import com.mcumod.village.McuVillagers;
import com.mcumod.McuMod;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.fabricmc.fabric.api.client.datagen.v1.provider.FabricModelProvider;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import java.util.List;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.world.item.Item;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.asgard.AsgardBlocks;
import com.mcumod.phases.phase3.asgard.RainbowBridgeBlock;
import com.mcumod.phases.phase3.nidavellir.NidavellirBlocks;
import com.mcumod.phases.phase3.nidavellir.StarCrucibleBlock;
import com.mcumod.phases.phase3.block.Phase3Blocks;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import com.mcumod.phases.phase3.item.Phase3Items;
import net.minecraft.world.level.block.Block;

/**
 * Block states + item models. Flat sprites for materials; 3D models come from the generators in {@code tools/}.
 */
public class McuModelProvider extends FabricModelProvider {

	public McuModelProvider(FabricPackOutput output) {
		super(output);
	}

	@Override
	public void generateBlockStateModels(BlockModelGenerators blocks) {
		blocks.createTrivialCube(Phase1Blocks.ARMOR_GANTRY);
		// Models written by tools/gen_hero_assets.py.
		for (Block ore : Phase1Blocks.ores()) existing(blocks, ore);
		existing(blocks, Phase1Blocks.TESSERACT);
		existing(blocks, Phase1Blocks.MJOLNIR_ROCK);
		existing(blocks, Phase3Blocks.HEART_SHAPED_HERB); // tools/gen_phase3_assets.py
		for (Block block : List.of(AsgardBlocks.GOLD, AsgardBlocks.TRIM, AsgardBlocks.PILLAR, AsgardBlocks.LEAVES, AsgardBlocks.SEA_FALL)) existing(blocks, block); // tools/gen_asgard_world.py
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(AsgardBlocks.BRIDGE).with(PropertyDispatch.initial(RainbowBridgeBlock.HUE)
				.generate(hue -> BlockModelGenerators.plainVariant(McuMod.id("block/rainbow_bridge_" + hue)))));
		// tools/gen_nidavellir.py
		NidavellirBlocks.all().forEach(block -> existing(blocks, block));
		for (Block block : List.of(NidavellirBlocks.STAR_HEART, NidavellirBlocks.STAR_CRUST, NidavellirBlocks.IRIS, NidavellirBlocks.HANDLE)) existing(blocks, block);
		blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(NidavellirBlocks.CRUCIBLE).with(PropertyDispatch.initial(StarCrucibleBlock.FILL)
				.generate(fill -> BlockModelGenerators.plainVariant(McuMod.id("block/star_crucible" + new String[]{"", "_filled", "_molten"}[fill])))));
		for (McuVillagers.Job job : McuVillagers.all()) existing(blocks, job.block()); // tools/gen_villagers.py
	}

	private static void existing(BlockModelGenerators blocks, Block block) {
		blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(block,
				BlockModelGenerators.plainVariant(ModelLocationUtils.getModelLocation(block))));
	}

	@Override
	public void generateItemModels(ItemModelGenerators items) {
		for (Item reactor : Phase1Items.reactors()) items.generateFlatItem(reactor, ModelTemplates.FLAT_ITEM);
		// 3D models written by tools/gen_shield_model.py; only the resting/guarding switch is generated here.
		items.itemModelOutput.accept(Phase1Items.VIBRANIUM_SHIELD, ItemModelUtils.conditional(ItemModelUtils.isUsingItem(),
				ItemModelUtils.plainModel(McuMod.id("item/vibranium_shield_blocking")),
				ItemModelUtils.plainModel(McuMod.id("item/vibranium_shield"))));
		for (Item flat : List.of(Phase1Items.RAW_PALLADIUM, Phase1Items.PALLADIUM_INGOT, Phase1Items.RAW_TITANIUM,
				Phase1Items.TITANIUM_INGOT, Phase1Items.GOLD_TITANIUM_INGOT, Phase1Items.RAW_VIBRANIUM,
				Phase1Items.VIBRANIUM_INGOT, Phase1Items.REPULSOR_EMITTER, Phase1Items.SUPER_SOLDIER_SERUM, Phase1Items.GAMMA_SERUM)) {
			items.generateFlatItem(flat, ModelTemplates.FLAT_ITEM);
		}
		for (Item flat : Phase2Items.all()) items.generateFlatItem(flat, ModelTemplates.FLAT_ITEM);
		items.generateFlatItem(McuVillagers.MYSTIC_TOME, ModelTemplates.FLAT_ITEM);
		for (Item flat : Phase3Items.all()) items.generateFlatItem(flat, ModelTemplates.FLAT_ITEM);
		for (Item disc : new Item[]{Phase3Items.BLUE_DISC, Phase3Items.RED_DISC}) items.generateFlatItem(disc, ModelTemplates.FLAT_ITEM);
		items.itemModelOutput.accept(AsgardBlocks.BRIDGE.asItem(), ItemModelUtils.plainModel(McuMod.id("block/rainbow_bridge_4")));
		items.itemModelOutput.accept(Phase3Blocks.HEART_SHAPED_HERB_ITEM, ItemModelUtils.plainModel(McuMod.id("item/heart_shaped_herb")));
		items.itemModelOutput.accept(Phase2Items.MARK_5_CASE, ItemModelUtils.plainModel(McuMod.id("item/mark5_case"))); // tools/gen_carriers.py
		items.itemModelOutput.accept(Phase1Items.MJOLNIR, ItemModelUtils.plainModel(McuMod.id("item/mjolnir")));
		items.itemModelOutput.accept(Phase3Items.STORMBREAKER, ItemModelUtils.plainModel(McuMod.id("item/stormbreaker"))); // tools/gen_asgard_assets.py
		for (Item piece : Phase1Items.allSuitPieces()) {
			items.generateFlatItem(piece, ModelTemplates.FLAT_ITEM);
		}
	}
}
