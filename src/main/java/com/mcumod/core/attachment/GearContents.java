package com.mcumod.core.attachment;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/** What sits in the hero equipment slots. Immutable: the stacks are never changed in place, a slot gets a new one. */
public record GearContents(List<ItemStack> stacks) {

	public static final GearContents EMPTY = new GearContents(List.of());
	public static final Codec<GearContents> CODEC = ItemStack.OPTIONAL_CODEC.listOf().xmap(GearContents::new, GearContents::stacks);
	public static final StreamCodec<RegistryFriendlyByteBuf, GearContents> STREAM_CODEC =
			ItemStack.OPTIONAL_LIST_STREAM_CODEC.map(GearContents::new, GearContents::stacks);

	public GearContents {
		stacks = List.copyOf(stacks);
	}

	public ItemStack get(int slot) {
		return slot < stacks.size() ? stacks.get(slot) : ItemStack.EMPTY;
	}

	public GearContents with(int slot, ItemStack stack) {
		List<ItemStack> next = new ArrayList<>(stacks);
		while (next.size() <= slot) next.add(ItemStack.EMPTY);
		next.set(slot, stack.copy());
		return new GearContents(next);
	}
}
