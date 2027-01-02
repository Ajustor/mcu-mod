package com.mcumod.phases.phase3.space;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.stark.menu.MachineMenu;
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

/** Two bottles, and the ice for where there is no air. */
public class CompressorMenu extends MachineMenu {

	public static final MenuType<CompressorMenu> TYPE = Registry.register(BuiltInRegistries.MENU, McuMod.id("oxygen_compressor"), new MenuType<>(CompressorMenu::new, FeatureFlags.VANILLA_SET));
	public static final int ICE = OxygenCompressorBlockEntity.PLACES, PLACES = ICE + 1, INVENTORY_Y = 118;
	/** What is left of the ice, in hundredths of a bottle; whether there is current; whether there is no air. */
	public static final int MELTED = 0, CURRENT = 1, AIRLESS = 2, DATA = 3;

	/** Client side: filled by the server. */
	CompressorMenu(int id, Inventory inventory) {
		this(id, inventory, new SimpleContainer(PLACES), new SimpleContainerData(DATA));
	}

	CompressorMenu(int id, Inventory inventory, Container compressor, ContainerData data) {
		super(TYPE, id, inventory, compressor, data, INVENTORY_Y, 24, 30, 64, 30, 136, 30);
	}

	public static void bootstrap() {
	}

	@Override
	protected boolean accepts(int place, ItemStack stack) {
		return place == ICE ? OxygenCompressorBlock.ice(stack) > 0 : stack.is(Phase3Items.OXYGEN_TANK);
	}

	@Override
	protected int most(int place, ItemStack stack) {
		return place == ICE ? super.most(place, stack) : 1;
	}

	@Override
	protected boolean releases(int place) {
		return true;
	}

	public int shown(int index) {
		return data.get(index);
	}
}
