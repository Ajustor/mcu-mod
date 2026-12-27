package com.mcumod.phases.ultron;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** Ids are frozen. */
public final class UltronItems {

	private static final ResourceKey<Item> KEY = ResourceKey.create(Registries.ITEM, McuMod.id("ultron_core"));
	/** What is left of him, without him: a suit learns from it to mend itself. */
	public static final Item ULTRON_CORE = Registry.register(BuiltInRegistries.ITEM, KEY,
			new UltronCoreItem(ItemHints.hint(new Item.Properties().setId(KEY).stacksTo(1).fireResistant().rarity(Rarity.EPIC), "ultron_core")));

	private UltronItems() {
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> out.accept(ULTRON_CORE));
	}
}
