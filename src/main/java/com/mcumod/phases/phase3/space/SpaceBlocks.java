package com.mcumod.phases.phase3.space;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** What asteroids are made of, and what fills the bottles. */
public final class SpaceBlocks {

	public static final Block ROCK = block("asteroid_rock", Block::new, stone(MapColor.COLOR_GRAY, 2.5f));
	public static final Block CRUST = block("asteroid_crust", Block::new, stone(MapColor.COLOR_BROWN, 2f));
	public static final Block PALLADIUM_ORE = block("asteroid_palladium_ore", Block::new, stone(MapColor.COLOR_GRAY, 4f));
	/** It shines enough to be seen from a ship. */
	public static final Block VIBRANIUM_ORE = block("asteroid_vibranium_ore", Block::new, stone(MapColor.COLOR_BLUE, 25f).lightLevel(s -> 7));
	public static final Block COMPRESSOR = block("oxygen_compressor", OxygenCompressorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> s.getValue(OxygenCompressorBlock.RUNNING) ? 6 : 0), ItemHints.hint(new Item.Properties(), "oxygen_compressor"));
	public static final BlockEntityType<OxygenCompressorBlockEntity> COMPRESSOR_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("oxygen_compressor"), FabricBlockEntityTypeBuilder.create(OxygenCompressorBlockEntity::new, COMPRESSOR).build());

	private SpaceBlocks() {
	}

	public static List<Block> all() {
		return List.of(ROCK, CRUST, PALLADIUM_ORE, VIBRANIUM_ORE, COMPRESSOR);
	}

	private static BlockBehaviour.Properties stone(MapColor colour, float hardness) {
		return BlockBehaviour.Properties.of().mapColor(colour).strength(hardness, 6f).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE);
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		return block(name, factory, properties, new Item.Properties());
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties, Item.Properties ofItem) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, McuMod.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, McuMod.id(name));
		Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(block, ofItem.setId(item).useBlockDescriptionPrefix()));
		return block;
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(out ->
				all().forEach(block -> out.accept(new ItemStack(block), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS)));
	}
}
