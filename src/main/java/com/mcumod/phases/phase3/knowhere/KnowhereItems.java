package com.mcumod.phases.phase3.knowhere;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import com.mcumod.phases.story.item.EnergyWeaponItem;
import com.mcumod.phases.story.item.StoryItems;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

/** What is paid with, and what is sold, at Knowhere. Ids are frozen. */
public final class KnowhereItems {

	/** As many as the game lets one pile hold, for what is dear to be paid in one. */
	public static final int UNITS_PILE = 99;
	/** What everything is paid with out there. */
	public static final Item UNITS = register("units", Item::new, ItemHints.hint(new Item.Properties().stacksTo(UNITS_PILE), "units"));
	/** For the ship, each fitted once and for good. */
	public static final Item SHIP_PLATING = part("ship_plating"), SHIP_ENGINE = part("ship_engine"), SHIP_HOLD = part("ship_hold");
	/** Four barrels: quick, and harder than any pistol of the Earth. */
	public static final Item QUAD_BLASTER = register("quad_blaster", p -> new EnergyWeaponItem(p, new EnergyWeaponItem.Shot(7, 0, 2.3, 7, 0xFF9A3C, SoundEvents.SHULKER_SHOOT, 1.6f), EnergyWeaponItem.Grip.PISTOL),
			ItemHints.hint(new Item.Properties().durability(620).repairable(StoryItems.TESSERACT_CELL).rarity(Rarity.RARE), "energy_weapon"));
	public static final Item ORLONI_SKEWER = register("orloni_skewer", Item::new, ItemHints.hint(new Item.Properties().food(new FoodProperties.Builder().nutrition(9).saturationModifier(0.9f).build()), "orloni_skewer"));
	/** It warms one up, and goes to the head. */
	public static final Item NEBULA_BREW = register("nebula_brew", Item::new, ItemHints.hint(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.4f).alwaysEdible().build(),
			Consumables.defaultDrink().onConsume(new ApplyStatusEffectsConsumeEffect(java.util.List.of(new MobEffectInstance(MobEffects.STRENGTH, 1200), new MobEffectInstance(MobEffects.NAUSEA, 200)))).build()), "nebula_brew"));

	public static final Item CASSETTE_PLAYER = register("cassette_player", CassettePlayerItem::new, ItemHints.hint(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), "cassette_player"));

	private KnowhereItems() {
	}

	private static Item part(String name) {
		return register(name, Item::new, ItemHints.hint(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), name));
	}

	static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	static void bootstrap() {
	}
}
