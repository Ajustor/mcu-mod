package com.mcumod.phases.falcon;

import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** The plans HYDRA took, and what one makes of them. Ids are frozen. */
public final class FalconItems {

	public static final Item PLANS = Phase1Items.register("falcon_plans", FalconPlans::new, ItemHints.hint(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "falcon_plans"));
	public static final Item WINGS = Phase1Items.register("falcon_wings", Item::new, ItemHints.hint(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE), "falcon_wings"));

	private FalconItems() {
	}

	static void bootstrap() {
	}
}
