package com.mcumod.phases.phase3.nidavellir;

import com.mcumod.McuMod;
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

/** What Nidavellir is built of. The star and the forge itself cannot be taken apart. */
public final class NidavellirBlocks {

	public static final Block STEEL = item(block("dwarven_steel", Block::new, metal(MapColor.METAL)));
	public static final Block PLATE = item(block("dwarven_plate", Block::new, metal(MapColor.COLOR_GRAY)));
	public static final Block RIB = item(block("dwarven_rib", Block::new, metal(MapColor.GOLD)));
	public static final Block BRICK = item(block("dwarven_brick", Block::new, metal(MapColor.DEEPSLATE)));

	public static final Block STAR_HEART = block("star_heart", Block::new, eternal(MapColor.GOLD).lightLevel(s -> 15).sound(SoundType.AMETHYST));
	public static final Block STAR_CRUST = block("star_crust", Block::new, eternal(MapColor.COLOR_BROWN).lightLevel(s -> 6));
	public static final Block IRIS = block("forge_iris", ForgeIrisBlock::new, eternal(MapColor.METAL).noOcclusion().dynamicShape());
	public static final Block HANDLE = block("iris_handle", IrisHandleBlock::new, eternal(MapColor.METAL).noOcclusion());
	public static final Block CRUCIBLE = block("star_crucible", StarCrucibleBlock::new, eternal(MapColor.METAL).noOcclusion()
			.lightLevel(s -> s.getValue(StarCrucibleBlock.FILL) == StarCrucibleBlock.MOLTEN ? 15 : 3));
	public static final BlockEntityType<StarCrucibleBlockEntity> CRUCIBLE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, McuMod.id("star_crucible"),
			FabricBlockEntityTypeBuilder.create(StarCrucibleBlockEntity::new, CRUCIBLE).build());

	private NidavellirBlocks() {
	}

	/** Those one can take home. */
	public static List<Block> all() {
		return List.of(STEEL, PLATE, RIB, BRICK);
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
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(out ->
				all().forEach(block -> out.accept(new ItemStack(block), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS)));
	}
}
