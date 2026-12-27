package com.mcumod.phases.wakanda.block;

import com.mcumod.McuMod;
import com.mcumod.phases.wakanda.dome.BaseDomes;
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
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** What Wakanda is built of: red earth, carved bands, and a dark metal with light running through it. Ids are frozen. */
public final class WakandaBlocks {

	public static final Block CLAY = block("wakandan_clay", Block::new, stone(MapColor.TERRACOTTA_ORANGE, SoundType.PACKED_MUD));
	public static final Block DARK_CLAY = block("wakandan_dark_clay", Block::new, stone(MapColor.TERRACOTTA_BROWN, SoundType.PACKED_MUD));
	public static final Block CARVING = block("wakandan_carving", Block::new, stone(MapColor.TERRACOTTA_ORANGE, SoundType.PACKED_MUD));
	public static final Block METAL = block("wakandan_metal", Block::new, stone(MapColor.COLOR_BLACK, SoundType.NETHERITE_BLOCK));
	public static final Block VEIN = block("wakandan_vein", Block::new, stone(MapColor.COLOR_PURPLE, SoundType.NETHERITE_BLOCK).lightLevel(s -> 9));
	public static final Block PAVING = block("wakandan_paving", Block::new, stone(MapColor.TERRACOTTA_WHITE, SoundType.STONE));
	public static final Block LIT_PAVING = block("wakandan_lit_paving", Block::new, stone(MapColor.TERRACOTTA_WHITE, SoundType.STONE).lightLevel(s -> 9));
	public static final Block THATCH = block("wakandan_thatch", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.6f).sound(SoundType.GRASS).ignitedByLava());
	public static final Block WINDOW = block("wakandan_window", Block::new, stone(MapColor.COLOR_ORANGE, SoundType.GLASS).lightLevel(s -> 10));
	public static final Block LAMP = block("wakandan_lamp", Block::new, stone(MapColor.COLOR_ORANGE, SoundType.LANTERN).lightLevel(s -> 15));
	public static final Block SCREEN = block("wakandan_screen", Block::new, stone(MapColor.COLOR_LIGHT_BLUE, SoundType.GLASS).lightLevel(s -> 8));
	public static final Block STAIRS = block("wakandan_stairs", p -> new Steps(CLAY, p), stone(MapColor.TERRACOTTA_ORANGE, SoundType.PACKED_MUD));
	/** Improves suits of vibranium. */
	public static final Block BENCH = block("shuri_bench", ShuriBenchBlock::new, stone(MapColor.COLOR_BLACK, SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 7));
	/** Feeds the dome. Nobody carries it away. */
	public static final Block GENERATOR = block("dome_generator", DomeGeneratorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(-1f, 3600000f)
			.noLootTable().noOcclusion().sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> s.getValue(DomeGeneratorBlock.ON) ? 14 : 2));

	private WakandaBlocks() {
	}

	/** Those one can take home. */
	public static List<Block> all() {
		return List.of(CLAY, DARK_CLAY, CARVING, METAL, VEIN, PAVING, LIT_PAVING, THATCH, WINDOW, LAMP, SCREEN, STAIRS, BENCH);
	}

	/** Drawn as plain cubes. */
	public static List<Block> cubes() {
		return List.of(CLAY, DARK_CLAY, CARVING, METAL, VEIN, PAVING, LIT_PAVING, THATCH, WINDOW, LAMP, SCREEN);
	}

	/** The game keeps its constructor to itself. */
	private static final class Steps extends StairBlock {
		Steps(Block of, BlockBehaviour.Properties properties) {
			super(of.defaultBlockState(), properties);
		}
	}

	private static BlockBehaviour.Properties stone(MapColor colour, SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(colour).strength(2f, 9f).requiresCorrectToolForDrops().sound(sound);
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, McuMod.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, McuMod.id(name));
		Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(block, new Item.Properties().setId(item).useBlockDescriptionPrefix()));
		return block;
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(out ->
				cubes().forEach(block -> out.accept(new ItemStack(block), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS)));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(out -> out.accept(new ItemStack(STAIRS), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(out -> {
			for (Block block : List.of(BENCH, GENERATOR, BaseDomes.GENERATOR)) out.accept(new ItemStack(block), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
		});
	}
}
