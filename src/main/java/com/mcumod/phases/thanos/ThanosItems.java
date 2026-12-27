package com.mcumod.phases.thanos;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** What Thanos leaves. Ids are frozen. */
public final class ThanosItems {

	private static final ResourceKey<Item> KEY = ResourceKey.create(Registries.ITEM, McuMod.id("thanos_blade"));
	public static final Item BLADE = Registry.register(BuiltInRegistries.ITEM, KEY, new DoubleBladeItem(ItemHints.hint(new Item.Properties().setId(KEY)
			.durability(1800).repairable(Items.NETHERITE_SCRAP).fireResistant().rarity(Rarity.EPIC)
			.attributes(ItemAttributeModifiers.builder()
					.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 10, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.8, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.build()), "thanos_blade")));

	private ThanosItems() {
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> out.accept(new ItemStack(BLADE), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
	}
}
