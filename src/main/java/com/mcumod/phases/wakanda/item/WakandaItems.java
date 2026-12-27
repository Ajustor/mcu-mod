package com.mcumod.phases.wakanda.item;

import com.mcumod.McuMod;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyShot;
import com.mcumod.core.energy.EnergyShotItem;
import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** Items of Wakanda. Ids are frozen. */
public final class WakandaItems {

	/** What leaves the tip of a spear, whoever holds it. */
	public static final EnergyShot.Charge SPEAR_CHARGE = new EnergyShot.Charge(1.9, 6, 0, EnergyDome.BLUE_VIOLET);

	/** The guards': a long blade, and a shot of energy from its tip. */
	public static final Item SPEAR = register("wakandan_spear", ItemHints.hint(new Item.Properties().durability(650).repairable(Phase1Items.VIBRANIUM_INGOT).rarity(Rarity.RARE)
			.attributes(ItemAttributeModifiers.builder()
					.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 7, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.7, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(McuMod.id("spear_reach"), 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.build()), "wakandan_spear"));

	private WakandaItems() {
	}

	private static Item register(String name, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new EnergyShotItem(properties.setId(key), SPEAR_CHARGE, 18, SoundEvents.SHULKER_SHOOT, 1.6f));
	}

	public static void bootstrap() {
		VibraniumWeave.bootstrap();
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> out.accept(new ItemStack(SPEAR), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
	}
}
