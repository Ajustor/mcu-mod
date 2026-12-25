package com.mcumod.phases.phase3.vormir;

import com.mcumod.McuMod;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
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
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** What Vormir is made of. Nobody breaks the altar. */
public final class VormirBlocks {

	public static final Block ROCK = item(block("vormir_rock", Block::new, stone(MapColor.TERRACOTTA_PURPLE)));
	public static final Block SAND = item(block("vormir_sand", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_MAGENTA).strength(0.6f).sound(SoundType.SAND)));
	public static final Block CARVED = item(block("vormir_carved", Block::new, stone(MapColor.COLOR_BLACK)));
	public static final Block ALTAR = block("soul_altar", SoulAltarBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(-1f, 3600000f).noLootTable()
			.sound(SoundType.DEEPSLATE).noOcclusion().lightLevel(s -> 9));

	private VormirBlocks() {
	}

	/** Those one can take home. */
	public static List<Block> all() {
		return List.of(ROCK, SAND, CARVED);
	}

	private static BlockBehaviour.Properties stone(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).strength(2f, 8f).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE);
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, McuMod.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static Block item(Block block) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BuiltInRegistries.BLOCK.getKey(block));
		Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(block, new Item.Properties().setId(key).useBlockDescriptionPrefix()));
		return block;
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(out ->
				all().forEach(block -> out.accept(new ItemStack(block), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS)));
	}
}
