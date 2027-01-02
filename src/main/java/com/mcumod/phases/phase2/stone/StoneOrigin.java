package com.mcumod.phases.phase2.stone;

import com.mcumod.McuMod;
import com.mcumod.phases.multiverse.UniverseRules;
import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;

/** Which universe a stone comes from. Nothing is written on ours: those of before the universes are ours. */
public final class StoneOrigin {

	private static final DataComponentType<Integer> UNIVERSE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("stone_universe"),
			DataComponentType.<Integer>builder().persistent(Codec.intRange(0, 3)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

	private StoneOrigin() {
	}

	static void bootstrap() {
	}

	public static int of(ItemStack stack) {
		return UniverseRules.orOurs(stack.getOrDefault(UNIVERSE, 0)); // whatever an item says
	}

	/** @return the same stack */
	public static ItemStack mark(ItemStack stack, int universe) {
		if (universe == 0) stack.remove(UNIVERSE);
		else stack.set(UNIVERSE, universe);
		return stack;
	}

	/** Put in a vessel, or taken out of it, it is still the same stone. */
	public static ItemStack crafted(ItemStack made, CraftingInput from) {
		if (made.isEmpty() || UniqueStones.in(made).isEmpty()) return made;
		for (ItemStack one : from.items()) if (of(one) != 0) return mark(made, of(one));
		return made;
	}

	/** Null for ours. */
	public static Component words(ItemStack stack) {
		int universe = of(stack);
		return universe == 0 ? null : Component.translatable("tooltip.mcu.stone_universe", universe + 1).withStyle(ChatFormatting.LIGHT_PURPLE);
	}
}
