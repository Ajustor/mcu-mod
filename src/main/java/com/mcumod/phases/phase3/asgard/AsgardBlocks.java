package com.mcumod.phases.phase3.asgard;

import com.mcumod.McuMod;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** What Asgard is built of. Their gold is a stone of its own: it cannot be melted into ingots. */
public final class AsgardBlocks {

	public static final Block GOLD = block("asgard_gold", Block::new, stone(MapColor.GOLD));
	public static final Block TRIM = block("asgard_trim", Block::new, stone(MapColor.GOLD));
	public static final Block PILLAR = block("asgard_pillar", Block::new, stone(MapColor.TERRACOTTA_YELLOW));
	public static final Block BRIDGE = block("rainbow_bridge", RainbowBridgeBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.DIAMOND).strength(3f, 1200f).sound(SoundType.AMETHYST).lightLevel(s -> 11));
	public static final Block LEAVES = block("golden_leaves", p -> new UntintedParticleLeavesBlock(0.02f, ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFE8B83C), AmbientLeavesBlockSoundPlayer.noAmbientSound(), p),
			BlockBehaviour.Properties.ofFullCopy(Blocks.CHERRY_LEAVES).mapColor(MapColor.GOLD));
	/** The sea of Asgard where it falls off the edge: real water would run forever at the first touch. */
	public static final Block SEA_FALL = Registry.register(BuiltInRegistries.BLOCK, key("sea_fall"), new SeaFallBlock(BlockBehaviour.Properties.of()
			.setId(key("sea_fall")).mapColor(MapColor.WATER).strength(-1f, 3600000f).noLootTable().noCollision().noOcclusion().replaceable().lightLevel(s -> 3)));

	private AsgardBlocks() {
	}

	/** Those one can take home. */
	public static List<Block> all() {
		return List.of(GOLD, TRIM, PILLAR, BRIDGE, LEAVES);
	}

	private static BlockBehaviour.Properties stone(MapColor colour) {
		return BlockBehaviour.Properties.of().mapColor(colour).strength(3f, 9f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK);
	}

	private static ResourceKey<Block> key(String name) {
		return ResourceKey.create(Registries.BLOCK, McuMod.id(name));
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		Block block = Registry.register(BuiltInRegistries.BLOCK, key(name), factory.apply(properties.setId(key(name))));
		ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, McuMod.id(name));
		Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(block, new Item.Properties().setId(item).useBlockDescriptionPrefix()));
		return block;
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(out ->
				all().forEach(block -> out.accept(new ItemStack(block), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS)));
	}
}
