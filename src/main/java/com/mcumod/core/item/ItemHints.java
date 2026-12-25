package com.mcumod.core.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemLore;

/** One grey line under the name of an object, for what cannot be guessed. */
public final class ItemHints {

	private ItemHints() {
	}

	/** @param key of {@code tooltip.mcu.<key>} */
	public static Item.Properties hint(Item.Properties properties, String key) {
		return properties.component(DataComponents.LORE, new ItemLore(List.of(
				Component.translatable("tooltip.mcu." + key).withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY)))));
	}
}
