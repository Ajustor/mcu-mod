package com.mcumod.phases.phase2.gear;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The equipment slots of a player as the server's menu sees them. */
final class GearContainer implements Container {

	private final ServerPlayer player;

	GearContainer(Player player) {
		this.player = (ServerPlayer) player;
	}

	@Override
	public int getContainerSize() {
		return GearSlot.values().length;
	}

	@Override
	public boolean isEmpty() {
		for (int i = 0; i < getContainerSize(); i++) if (!getItem(i).isEmpty()) return false;
		return true;
	}

	@Override
	public ItemStack getItem(int slot) {
		return Gear.get(player, GearSlot.values()[slot]);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		return amount <= 0 ? ItemStack.EMPTY : removeItemNoUpdate(slot);
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		ItemStack stack = getItem(slot);
		if (!stack.isEmpty()) setItem(slot, ItemStack.EMPTY);
		return stack;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		Gear.set(player, GearSlot.values()[slot], stack);
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}

	@Override
	public void setChanged() {
	}

	@Override
	public boolean stillValid(Player who) {
		return who == player && player.isAlive();
	}

	@Override
	public void clearContent() {
		for (int i = 0; i < getContainerSize(); i++) setItem(i, ItemStack.EMPTY);
	}
}
