package com.mcumod.phases.stark;

import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/** What comes out of the Stark machines. Ids are frozen. */
public final class StarkItems {

	/** The one Howard Stark left behind, made in a particle accelerator. */
	public static final Item NEW_ELEMENT = Phase1Items.register("new_element", Item::new,
			ItemHints.hint(new Item.Properties().stacksTo(16).fireResistant().rarity(Rarity.EPIC), "new_element"));

	private StarkItems() {
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out ->
				out.accept(new ItemStack(NEW_ELEMENT), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
	}
}
