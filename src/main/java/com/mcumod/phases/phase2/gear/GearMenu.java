package com.mcumod.phases.phase2.gear;

import com.mcumod.phases.phase2.synth.NeuralLink;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.progression.HeroPowers;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Hero equipment, armour, off hand, then the inventory. */
public class GearMenu extends AbstractContainerMenu {

	public static final int ROW = 18;
	public static final int TOP = 22;
	public static final int INVENTORY_Y = 108;

	private static final int GEAR = GearSlot.values().length;
	/** Gear, four armour pieces, the off hand. */
	private static final int WORN = GEAR + 5;

	/** One of the {@link GearSlot}s. */
	public static final class Place extends Slot {

		public final GearSlot gear;
		private final Player player;

		Place(Container container, Player player, GearSlot gear, int x, int y) {
			super(container, gear.ordinal(), x, y);
			this.player = player;
			this.gear = gear;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return gear.accepts(stack) && (gear != GearSlot.TEMPLE || NeuralLink.isTunedTo(stack, player)) && (gear != GearSlot.REACTOR || HeroPowers.against(player, HeroProfile.IRON_MAN) == null);
		}

		@Override
		public boolean mayPickup(Player player) {
			return !Gear.isLocked(player, gear);
		}

		@Override
		public int getMaxStackSize() {
			return 1;
		}
	}

	/** Client side: filled by the server. */
	GearMenu(int id, Inventory inventory) {
		this(id, inventory, new SimpleContainer(GEAR));
	}

	GearMenu(int id, Inventory inventory, Container gear) {
		super(Gear.MENU, id);
		for (GearSlot slot : GearSlot.values()) {
			int i = slot.ordinal();
			addSlot(new Place(gear, inventory.player, slot, i < 4 ? 30 : i < 8 ? 128 : 150, TOP + i % 4 * ROW));
		}
		EquipmentSlot[] armour = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		Identifier[] icons = {InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
				InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS};
		for (int i = 0; i < 4; i++) addSlot(new ArmorSlot(inventory, inventory.player, armour[i], 39 - i, 8, TOP + i * ROW, icons[i]));
		addSlot(new Slot(inventory, Inventory.SLOT_OFFHAND, 150, TOP + 3 * ROW) {
			@Override
			public Identifier getNoItemIcon() {
				return InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD;
			}
		});
		addStandardInventorySlots(inventory, 8, INVENTORY_Y);
	}

	@Override
	public boolean stillValid(Player player) {
		return slots.getFirst().container.stillValid(player);
	}

	/** Shift-click: worn things to the inventory, the others where they are worn, or else between inventory and hotbar. */
	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		int end = slots.size();
		boolean moved;
		if (index < WORN) {
			moved = moveItemStackTo(stack, WORN, end, false);
		} else {
			moved = moveItemStackTo(stack, 0, WORN - 1, false);
			if (!moved) moved = index < end - 9 ? moveItemStackTo(stack, end - 9, end, false) : moveItemStackTo(stack, WORN, end - 9, false);
		}
		if (!moved) return ItemStack.EMPTY;
		slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack, before);
		slot.onTake(player, stack);
		return before;
	}
}
