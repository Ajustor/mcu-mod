package com.mcumod.phases.octopus;

import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.phase1.item.Phase1Items;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Four mechanical arms on a harness, and what they are made of. For anybody. Ids are frozen. */
public final class OctopusItems {

	public static final Item MECHANICAL_ARM = Phase1Items.register("mechanical_arm", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	public static final Item HARNESS = Phase1Items.register("arm_harness", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	public static final Item ARMS = Phase1Items.register("octopus_arms", Arms::new,
			ItemHints.hint(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE), "octopus_arms"));

	private OctopusItems() {
	}

	private static final class Arms extends Item {

		Arms(Properties properties) {
			super(properties);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
			lines.accept(Component.translatable("tooltip.mcu.suit_charge", OctopusCharge.percent(stack)).withStyle(ChatFormatting.AQUA));
		}
	}

	static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> out.accept(new ItemStack(ARMS), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out -> {
			out.accept(new ItemStack(MECHANICAL_ARM), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
			out.accept(new ItemStack(HARNESS), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
		});
	}
}
