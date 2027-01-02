package com.mcumod.phases.stark.menu;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** What is in a machine, then the inventory. The machine itself says what goes in and what may come out: the screen decides of nothing. */
public abstract class MachineMenu extends AbstractContainerMenu {

	protected final Container machine;
	protected final ContainerData data;
	private final int places;

	/** One place of a machine. */
	public class Place extends Slot {

		Place(int index, int x, int y) {
			super(machine, index, x, y);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return accepts(getContainerSlot(), stack);
		}

		@Override
		public boolean mayPickup(Player player) {
			return releases(getContainerSlot());
		}

		@Override
		public int getMaxStackSize(ItemStack stack) {
			return Math.min(stack.getMaxStackSize(), most(getContainerSlot(), stack));
		}

		@Override
		public void onTake(Player player, ItemStack stack) {
			super.onTake(player, stack);
			taken(getContainerSlot());
		}
	}

	/** @param at where each place is, two numbers each, in the order of the machine */
	protected MachineMenu(MenuType<?> type, int id, Inventory inventory, Container machine, ContainerData data, int inventoryY, int... at) {
		super(type, id);
		this.machine = machine;
		this.data = data;
		places = at.length / 2;
		checkContainerSize(machine, places);
		for (int i = 0; i < places; i++) addSlot(new Place(i, at[i * 2], at[i * 2 + 1]));
		addStandardInventorySlots(inventory, 8, inventoryY);
		addDataSlots(data);
	}

	protected abstract boolean accepts(int place, ItemStack stack);

	protected abstract boolean releases(int place);

	/** How many of that it holds. */
	protected int most(int place, ItemStack stack) {
		return machine.getMaxStackSize(stack);
	}

	/** Somebody took something out of there. */
	protected void taken(int place) {
	}

	@Override
	public boolean stillValid(Player player) {
		return machine.stillValid(player);
	}

	/** Shift-click: out of the machine, or into every place of it that still wants some. */
	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
		ItemStack stack = slot.getItem(), before = stack.copy();
		boolean moved = false;
		if (index < places) moved = moveItemStackTo(stack, places, slots.size(), true);
		else {
			for (int i = 0; i < places && !stack.isEmpty(); i++) moved |= moveItemStackTo(stack, i, i + 1, false);
			int hotbar = slots.size() - 9;
			if (!moved) moved = index < hotbar ? moveItemStackTo(stack, hotbar, slots.size(), false) : moveItemStackTo(stack, places, hotbar, false);
		}
		if (!moved) return ItemStack.EMPTY;
		slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack, before);
		slot.onTake(player, stack);
		return ItemStack.EMPTY; // once is enough: it has been everywhere it could
	}
}
