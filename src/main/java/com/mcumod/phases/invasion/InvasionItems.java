package com.mcumod.phases.invasion;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.invasion.entity.Chitauri;
import com.mcumod.phases.story.item.EnergyWeaponItem;
import java.util.List;
import java.util.function.Function;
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

/** What the Chitauri leave. Ids are frozen. */
public final class InvasionItems {

	public static final Item CHITAURI_METAL = register("chitauri_metal", Item::new, ItemHints.hint(new Item.Properties().rarity(Rarity.UNCOMMON), "chitauri_metal"));
	public static final Item CHITAURI_RIFLE = register("chitauri_rifle", p -> new EnergyWeaponItem(p, new EnergyWeaponItem.Shot(7, 0, 1.7, 13, Chitauri.LIGHT, SoundEvents.SHULKER_SHOOT, 1.35f)),
			ItemHints.hint(new Item.Properties().durability(260).repairable(CHITAURI_METAL).rarity(Rarity.UNCOMMON), "energy_weapon"));
	/** A blade first, and a slow shot. */
	public static final Item CHITAURI_LANCE = register("chitauri_lance", p -> new EnergyWeaponItem(p, new EnergyWeaponItem.Shot(8, 1.8f, 1.5, 36, Chitauri.LIGHT, SoundEvents.SHULKER_SHOOT, 1f)),
			ItemHints.hint(new Item.Properties().durability(420).repairable(CHITAURI_METAL).rarity(Rarity.RARE).attributes(ItemAttributeModifiers.builder()
					.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 7, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.7, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(McuMod.id("lance_reach"), 0.75, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.build()), "energy_weapon"));
	public static final Item LEVIATHAN_TROPHY = register("leviathan_trophy", Item::new, ItemHints.hint(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC), "leviathan_trophy"));

	private InvasionItems() {
	}

	public static List<Item> all() {
		return List.of(CHITAURI_RIFLE, CHITAURI_LANCE, CHITAURI_METAL, LEVIATHAN_TROPHY);
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out ->
				all().forEach(item -> out.accept(new ItemStack(item), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS)));
	}
}
