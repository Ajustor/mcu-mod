package com.mcumod.phases.story.item;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.story.entity.EnergyBolt;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** Items of the story. Ids are frozen. */
public final class StoryItems {

	public static final Item TESSERACT_CELL = register("tesseract_cell", Item::new, ItemHints.hint(new Item.Properties().rarity(Rarity.UNCOMMON), "tesseract_cell"));
	public static final Item HYDRA_RIFLE = gun("hydra_rifle", 220, Rarity.UNCOMMON, new EnergyWeaponItem.Shot(6, 0, 1.8, 14, EnergyBolt.TESSERACT, SoundEvents.SHULKER_SHOOT, 1.7f));
	public static final Item HYDRA_CANNON = gun("hydra_cannon", 120, Rarity.RARE, new EnergyWeaponItem.Shot(10, 2.4f, 1.2, 45, EnergyBolt.TESSERACT, SoundEvents.WARDEN_SONIC_BOOM, 1.8f));
	public static final Item HYDRA_PISTOL = gun("hydra_pistol", 180, Rarity.UNCOMMON, new EnergyWeaponItem.Shot(5, 0, 1.7, 10, EnergyBolt.TESSERACT, SoundEvents.SHULKER_SHOOT, 1.9f));
	public static final Item SHIELD_PISTOL = gun("shield_pistol", 250, Rarity.COMMON, new EnergyWeaponItem.Shot(5, 0, 2.2, 11, EnergyBolt.SHIELD, SoundEvents.FIREWORK_ROCKET_BLAST, 1.5f));
	public static final Item SKULL_PISTOL = gun("red_skull_pistol", 600, Rarity.EPIC, new EnergyWeaponItem.Shot(9, 1.6f, 2, 16, EnergyBolt.TESSERACT, SoundEvents.SHULKER_SHOOT, 1.2f));
	public static final Item FURY_PAGER = register("fury_pager", PagerItem::new, ItemHints.hint(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "fury_pager"));

	public static final Item HYDRA_INSIGNIA = register("hydra_insignia", InsigniaItem::new, ItemHints.hint(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), "hydra_insignia"));

	/** Fast, and it comes back to the hand before it has left it. */
	public static final Item LOKI_DAGGER = register("loki_dagger", LokiDaggerItem::new, ItemHints.hint(new Item.Properties().durability(500).repairable(Items.GOLD_INGOT).rarity(Rarity.EPIC)
			.attributes(ItemAttributeModifiers.builder()
					.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 5, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -1.4, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.build()), "loki_dagger"));

	private StoryItems() {
	}

	public static List<Item> all() {
		return List.of(FURY_PAGER, TESSERACT_CELL, HYDRA_RIFLE, HYDRA_CANNON, HYDRA_PISTOL, SKULL_PISTOL, SHIELD_PISTOL, LOKI_DAGGER, HYDRA_INSIGNIA);
	}

	private static Item gun(String name, int durability, Rarity rarity, EnergyWeaponItem.Shot shot) {
		return register(name, p -> new EnergyWeaponItem(p, shot), ItemHints.hint(new Item.Properties().durability(durability).repairable(TESSERACT_CELL).rarity(rarity), "energy_weapon"));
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
