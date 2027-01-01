package com.mcumod.client.assistant;

import com.mcumod.assistant.ThingUnderstanding;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** What everything is called in the language of this game. */
public final class ThingNames {

	/** Sent for one sentence. */
	static final int MOST = 64;

	private static Language language;
	private static ThingUnderstanding.Names names;

	private ThingNames() {
	}

	/** Gone through again when the language is another one. */
	static synchronized ThingUnderstanding.Names all() {
		Language now = Language.getInstance();
		if (names != null && language == now) return names;
		names = new ThingUnderstanding.Names();
		for (Item item : BuiltInRegistries.ITEM) if (item != Items.AIR) names.add(BuiltInRegistries.ITEM.getKey(item).toString(), name(item));
		language = now;
		return names;
	}

	public static List<String> names() {
		return BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).map(ThingNames::name).distinct().toList();
	}

	private static String name(Item item) {
		return Component.translatable(item.getDescriptionId()).getString();
	}

	static String name(String id) {
		return Identifier.tryParse(id) instanceof Identifier key ? name(BuiltInRegistries.ITEM.getValue(key)) : id;
	}
}
