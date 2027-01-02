package com.mcumod.phases.stark.menu;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.ParticleAcceleratorBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The vibranium in the middle of the ring, four diamonds around it, and the element beside. */
public class AcceleratorMenu extends MachineMenu {

	public static final MenuType<AcceleratorMenu> TYPE = Registry.register(BuiltInRegistries.MENU, McuMod.id("particle_accelerator"), new MenuType<>(AcceleratorMenu::new, FeatureFlags.VANILLA_SET));
	public static final int PERCENT = 0, RATE = 1, STATE = 2, DATA = 3, INVENTORY_Y = 122;

	public enum State {
		EMPTY, NO_CURRENT, HELD, WORKS, DONE
	}

	/** Client side: filled by the server. */
	AcceleratorMenu(int id, Inventory inventory) {
		this(id, inventory, new SimpleContainer(ParticleAcceleratorBlockEntity.ELEMENT + 1), new SimpleContainerData(DATA));
	}

	public AcceleratorMenu(int id, Inventory inventory, Container machine, ContainerData data) {
		super(TYPE, id, inventory, machine, data, INVENTORY_Y, 46, 53, 46, 27, 72, 53, 46, 79, 20, 53, 134, 53);
	}

	public static void bootstrap() {
	}

	/** Said on both sides: the client has no machine to ask. */
	@Override
	protected boolean accepts(int place, ItemStack stack) {
		return place != ParticleAcceleratorBlockEntity.ELEMENT && machine.getItem(ParticleAcceleratorBlockEntity.ELEMENT).isEmpty() && machine.getItem(place).isEmpty()
				&& stack.is(place == ParticleAcceleratorBlockEntity.VIBRANIUM ? Phase1Items.VIBRANIUM_INGOT : Items.DIAMOND);
	}

	/** What the beam already works on stays there. */
	@Override
	protected boolean releases(int place) {
		return place == ParticleAcceleratorBlockEntity.ELEMENT || percent() == 0 && state() != State.WORKS;
	}

	public int percent() {
		return data.get(PERCENT);
	}

	public int rate() {
		return data.get(RATE);
	}

	public State state() {
		return State.values()[Math.clamp(data.get(STATE), 0, State.values().length - 1)];
	}
}
