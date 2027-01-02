package com.mcumod.phases.stark.menu;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.ReactorBay;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Whatever runs on an arc reactor: the reactor, and the palladium of those that burn some. */
public class ReactorMenu extends MachineMenu {

	public static final MenuType<ReactorMenu> TYPE = Registry.register(BuiltInRegistries.MENU, McuMod.id("arc_reactor"), new MenuType<>(ReactorMenu::new, FeatureFlags.VANILLA_SET));
	public static final int REACTOR = 0, FUEL = 1, PLACES = 2, INVENTORY_Y = 110;
	/** What it gives now and at most, minutes of palladium left, whether the reactor burns any, a redstone signal, and turns rather than current. */
	public static final int NOW = 0, MOST = 1, MINUTES = 2, BURNS = 3, HELD = 4, TURNS = 5, DATA = 6;

	/** A machine with such a bay, for its menu. */
	public interface Host {
		ReactorBay bay();

		/** 0 for none, as in its block. */
		int plugged();

		/** Puts that one in place of the other, which is up to whoever calls. */
		void plug(int which);

		void setChanged();

		boolean stillValid(Player player);

		int shown(int data);
	}

	private record Bay(Host host) implements Container {
		@Override
		public int getContainerSize() {
			return PLACES;
		}

		@Override
		public boolean isEmpty() {
			return host.plugged() == 0 && host.bay().palladium().isEmpty();
		}

		@Override
		public ItemStack getItem(int place) {
			return place == FUEL ? host.bay().palladium() : host.plugged() == 0 ? ItemStack.EMPTY : new ItemStack(Phase1Items.reactors().get(host.plugged() - 1));
		}

		@Override
		public ItemStack removeItem(int place, int count) {
			if (place == REACTOR) return count > 0 ? removeItemNoUpdate(place) : ItemStack.EMPTY;
			ItemStack out = host.bay().palladium().split(count);
			host.setChanged();
			return out;
		}

		@Override
		public ItemStack removeItemNoUpdate(int place) {
			ItemStack out = getItem(place);
			setItem(place, ItemStack.EMPTY);
			return out;
		}

		@Override
		public void setItem(int place, ItemStack stack) {
			if (place == FUEL) host.bay().setPalladium(stack);
			else {
				int which = Phase1Items.reactors().indexOf(stack.getItem()) + 1;
				if (which != host.plugged()) host.plug(which);
			}
			host.setChanged();
		}

		@Override
		public void setChanged() {
			host.setChanged();
		}

		@Override
		public boolean stillValid(Player player) {
			return host.stillValid(player);
		}

		@Override
		public void clearContent() {
			for (int i = 0; i < PLACES; i++) setItem(i, ItemStack.EMPTY);
		}
	}

	private record Shown(Host host) implements ContainerData {
		@Override
		public int get(int index) {
			return host.shown(index);
		}

		@Override
		public void set(int index, int value) {
		}

		@Override
		public int getCount() {
			return DATA;
		}
	}

	/** Client side: filled by the server. */
	ReactorMenu(int id, Inventory inventory) {
		this(id, inventory, new SimpleContainer(PLACES), new SimpleContainerData(DATA));
	}

	public ReactorMenu(int id, Inventory inventory, Host host) {
		this(id, inventory, new Bay(host), new Shown(host));
	}

	private ReactorMenu(int id, Inventory inventory, Container bay, ContainerData data) {
		super(TYPE, id, inventory, bay, data, INVENTORY_Y, 20, 38, 50, 38);
	}

	public static void bootstrap() {
	}

	@Override
	protected boolean accepts(int place, ItemStack stack) {
		return place == REACTOR ? Phase1Items.reactors().contains(stack.getItem()) : stack.is(Phase1Items.PALLADIUM_INGOT);
	}

	@Override
	protected int most(int place, ItemStack stack) {
		return place == REACTOR ? 1 : ReactorBay.STOCK;
	}

	@Override
	protected boolean releases(int place) {
		return true;
	}

	public int shown(int index) {
		return data.get(index);
	}
}
