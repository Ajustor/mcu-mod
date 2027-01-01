package com.mcumod.phases.phase3.knowhere;

import com.mcumod.McuMod;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** What Nidavellir is built of. The star and the forge itself cannot be taken apart. */
public final class KnowhereBlocks {

	/** What the head is made of, and what still glows in its cracks. */
	public static final Block BONE = item(block("celestial_bone", Block::new, bone(MapColor.TERRACOTTA_WHITE)));
	public static final Block WORN = item(block("worn_celestial_bone", Block::new, bone(MapColor.TERRACOTTA_GRAY)));
	public static final Block MARROW = item(block("celestial_marrow", Block::new, bone(MapColor.GOLD).lightLevel(s -> 11)));
	/** What the city is made of. */
	public static final Block DECK = item(block("dock_plate", Block::new, metal(MapColor.COLOR_GRAY)));
	public static final Block SHEET = item(block("salvaged_plate", Block::new, metal(MapColor.METAL)));
	public static final Block RUST = item(block("rusty_salvaged_plate", Block::new, metal(MapColor.TERRACOTTA_ORANGE)));
	public static final Block BOARD = block("bounty_board", BountyBoardBlock::new, eternal(MapColor.WOOD).noOcclusion());

	public static final Block SAPLING = item(block("dancing_sapling", DancingSaplingBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.4f).noOcclusion().sound(SoundType.CHERRY_SAPLING)));

	private KnowhereBlocks() {
	}

	/** Those one can take home. */
	public static List<Block> all() {
		return List.of(BONE, WORN, MARROW, DECK, SHEET, RUST);
	}

	private static BlockBehaviour.Properties bone(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).strength(3f, 9f).requiresCorrectToolForDrops().sound(SoundType.BONE_BLOCK);
	}

	private static BlockBehaviour.Properties metal(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).strength(4f, 12f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK);
	}

	private static BlockBehaviour.Properties eternal(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).strength(-1f, 3600000f).noLootTable().sound(SoundType.NETHERITE_BLOCK);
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
	}
}
