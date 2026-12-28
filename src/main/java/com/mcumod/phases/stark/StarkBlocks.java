package com.mcumod.phases.stark;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.stark.station.SuitStationBlock;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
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
import net.minecraft.world.level.material.PushReaction;

/** What makes current, carries it and runs on it. Ids are frozen. */
public final class StarkBlocks {

	public static final Block GENERATOR = block("arc_generator", ArcGeneratorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> s.getValue(ArcGeneratorBlock.LIT) ? 11 : 0));
	public static final Block CABLE = block("stark_cable", StarkCableBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE)
			.strength(0.6f, 3f).sound(SoundType.COPPER).noOcclusion());
	public static final BlockEntityType<ArcGeneratorBlockEntity> GENERATOR_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("arc_generator"), FabricBlockEntityTypeBuilder.create(ArcGeneratorBlockEntity::new, GENERATOR).build());

	public static final Block ACCELERATOR = block("particle_accelerator", ParticleAcceleratorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(ParticleAcceleratorBlock::light), "particle_accelerator");
	public static final BlockEntityType<ParticleAcceleratorBlockEntity> ACCELERATOR_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("particle_accelerator"), FabricBlockEntityTypeBuilder.create(ParticleAcceleratorBlockEntity::new, ACCELERATOR).build());

	public static final Block STATION = block("suit_station", SuitStationBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
			.strength(3.5f, 8f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().dynamicShape().pushReaction(PushReaction.IMMOVEABLE), "suit_station");
	public static final BlockEntityType<SuitStationBlockEntity> STATION_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			McuMod.id("suit_station"), FabricBlockEntityTypeBuilder.create(SuitStationBlockEntity::new, STATION).build());

	private StarkBlocks() {
	}

	public static List<Block> all() {
		return List.of(GENERATOR, CABLE, ACCELERATOR, STATION);
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		return block(name, factory, properties, null);
	}

	/** @param hint see {@link ItemHints}, null for none */
	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties, String hint) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, McuMod.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, McuMod.id(name));
		Item.Properties ofItem = new Item.Properties().setId(item).useBlockDescriptionPrefix();
		Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(block, hint == null ? ofItem : ItemHints.hint(ofItem, hint)));
		return block;
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(out ->
				all().forEach(block -> out.accept(new ItemStack(block), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS)));
	}
}
