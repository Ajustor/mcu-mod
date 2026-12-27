package com.mcumod.phases.dormammu;

import com.mcumod.McuMod;
import com.mcumod.core.item.ItemHints;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/** Ids are frozen. */
public final class DormammuItems {

	/** One of those that protect the world. Broken, it lets a breach open there. */
	public static final Item SEAL = register("sanctum_seal", SealItem::new, new Item.Properties().stacksTo(4).rarity(Rarity.UNCOMMON));
	/** What Kaecilius tore out of the book: they open the way to the dark, as often as one likes. */
	public static final Item PAGES = register("stolen_pages", PagesItem::new, new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE));
	/** The Book of Cagliostro, whole again. */
	public static final Item BOOK = register("cagliostro_book", BookItem::new, new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));

	private DormammuItems() {
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, McuMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(ItemHints.hint(properties.setId(key), name)));
	}

	/** In their bag, or at their feet when it is full. */
	public static void give(ServerPlayer player, ItemStack stack) {
		player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
	}

	public static void bootstrap() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> {
			out.accept(SEAL);
			out.accept(PAGES);
			out.accept(BOOK);
		});
	}
}
