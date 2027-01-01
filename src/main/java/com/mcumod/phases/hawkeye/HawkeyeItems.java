package com.mcumod.phases.hawkeye;

import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.core.item.ItemHints;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** The bow of Hawkeye, his quiver, and what goes in it. Ids are frozen. */
public final class HawkeyeItems {

	public static final Item BOW = Phase1Items.register("hawkeye_bow", HawkeyeBow::new, ItemHints.hint(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "hawkeye_bow"));
	/** On the back: plain arrows never run out. */
	public static final Item QUIVER = Phase1Items.register("hawkeye_quiver", Item::new, ItemHints.hint(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), "hawkeye_quiver"));
	public static final Item EXPLOSIVE = arrow("explosive_arrow"), SHOCK = arrow("shock_arrow"), NET = arrow("net_arrow"), GRAPPLE = arrow("grapple_arrow"), PARASITE = arrow("parasite_arrow");
	/** A program that gets into machines: in what HYDRA hides. */
	public static final Item DISC = Phase1Items.register("parasite_core", Item::new, ItemHints.hint(new Item.Properties().rarity(Rarity.RARE), "parasite_core"));

	private HawkeyeItems() {
	}

	private static Item arrow(String name) {
		return Phase1Items.register(name, Item::new, ItemHints.hint(new Item.Properties(), name));
	}

	/** All but the bow, which is held like one. */
	public static List<Item> flat() {
		return List.of(QUIVER, EXPLOSIVE, SHOCK, NET, GRAPPLE, PARASITE, DISC);
	}

	static void bootstrap() {
	}
}
