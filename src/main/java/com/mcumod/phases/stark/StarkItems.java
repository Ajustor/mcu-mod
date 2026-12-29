package com.mcumod.phases.stark;

import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.phase1.item.Phase1Items;
import java.util.List;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/** What comes out of the Stark machines, and what goes into everything electronic. Ids are frozen. */
public final class StarkItems {

	/** The one Howard Stark left behind, made in a particle accelerator. */
	public static final Item NEW_ELEMENT = Phase1Items.register("new_element", Item::new,
			ItemHints.hint(new Item.Properties().stacksTo(16).fireResistant().rarity(Rarity.EPIC), "new_element"));

	/** Three levels, each made of the one before. Every suit but the Mark I has one in each piece. */
	public static final Item CIRCUIT = circuit("circuit", Rarity.COMMON);
	public static final Item ADVANCED_CIRCUIT = circuit("advanced_circuit", Rarity.UNCOMMON);
	public static final Item STARK_CIRCUIT = circuit("stark_circuit", Rarity.RARE);

	private StarkItems() {
	}

	private static Item circuit(String name, Rarity rarity) {
		return Phase1Items.register(name, Item::new, new Item.Properties().rarity(rarity));
	}

	/** From the simplest to the best. */
	public static List<Item> circuits() {
		return List.of(CIRCUIT, ADVANCED_CIRCUIT, STARK_CIRCUIT);
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out -> {
			circuits().forEach(circuit -> out.accept(new ItemStack(circuit), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
			out.accept(new ItemStack(NEW_ELEMENT), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
		});
	}
}
