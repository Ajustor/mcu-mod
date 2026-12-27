package com.mcumod.phases.invasion;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Ids are frozen. */
public final class InvasionBlocks {

	private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, McuMod.id("portal_device"));
	/** No explosion moves it: what is in it must not be lost to a creeper. */
	public static final Block PORTAL_DEVICE = Registry.register(BuiltInRegistries.BLOCK, KEY, new PortalDeviceBlock(BlockBehaviour.Properties.of().setId(KEY)
			.mapColor(MapColor.METAL).strength(4f, 3600000f).requiresCorrectToolForDrops().noOcclusion().randomTicks().sound(SoundType.NETHERITE_BLOCK).pushReaction(PushReaction.IMMOVEABLE)
			.lightLevel(s -> s.getValue(PortalDeviceBlock.ACTIVE) ? 15 : s.getValue(PortalDeviceBlock.CONTENT) == PortalDeviceBlock.Content.EMPTY ? 0 : 9)));
	private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, McuMod.id("portal_device"));
	public static final Item PORTAL_DEVICE_ITEM = Registry.register(BuiltInRegistries.ITEM, ITEM_KEY,
			new BlockItem(PORTAL_DEVICE, new Item.Properties().setId(ITEM_KEY).useBlockDescriptionPrefix().rarity(Rarity.RARE)));

	private InvasionBlocks() {
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(out -> out.accept(PORTAL_DEVICE_ITEM));
	}
}
