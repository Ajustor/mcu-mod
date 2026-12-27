package com.mcumod.phases.outriders;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** What the assault on Wakanda leaves. Ids are frozen. */
public final class OutriderItems {

	private static final ResourceKey<Item> SPEAR_KEY = ResourceKey.create(Registries.ITEM, McuMod.id("proxima_spear")), AMPLIFIER_KEY = ResourceKey.create(Registries.ITEM, McuMod.id("dome_amplifier"));

	public static final Item SPEAR = Registry.register(BuiltInRegistries.ITEM, SPEAR_KEY, new ProximaSpearItem(ItemHints.hint(new Item.Properties().setId(SPEAR_KEY)
			.durability(1200).repairable(Phase1Items.VIBRANIUM_INGOT).fireResistant().rarity(Rarity.EPIC)
			.attributes(ItemAttributeModifiers.builder()
					.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 8, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.6, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(McuMod.id("spear_reach"), 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.build()), "proxima_spear")));

	/** Goes in the generator of one's own dome. */
	public static final Item AMPLIFIER = Registry.register(BuiltInRegistries.ITEM, AMPLIFIER_KEY,
			new Item(ItemHints.hint(new Item.Properties().setId(AMPLIFIER_KEY).stacksTo(1).fireResistant().rarity(Rarity.EPIC), "dome_amplifier")));

	private OutriderItems() {
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> out.accept(new ItemStack(SPEAR), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(out -> out.accept(new ItemStack(AMPLIFIER), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
	}
}
