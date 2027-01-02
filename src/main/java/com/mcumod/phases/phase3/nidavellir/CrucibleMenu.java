package com.mcumod.phases.phase3.nidavellir;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.stark.menu.MachineMenu;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The uru, and what makes of it one weapon rather than another. */
public class CrucibleMenu extends MachineMenu {

	public static final MenuType<CrucibleMenu> TYPE = Registry.register(BuiltInRegistries.MENU, McuMod.id("star_crucible"), new MenuType<>(CrucibleMenu::new, FeatureFlags.VANILLA_SET));
	public static final int METAL = 0, REST = 1, PLACES = 2, PERCENT = 0, DATA = 1, INVENTORY_Y = 122;

	/** Client side: filled by the server. */
	CrucibleMenu(int id, Inventory inventory) {
		this(id, inventory, new SimpleContainer(PLACES), new SimpleContainerData(DATA));
	}

	CrucibleMenu(int id, Inventory inventory, Container crucible, ContainerData data) {
		super(TYPE, id, inventory, crucible, data, INVENTORY_Y, 20, 34, 56, 34);
	}

	public static void bootstrap() {
	}

	/** Where that one goes. */
	static int place(Item item) {
		return item == Phase3Items.URU_INGOT ? METAL : REST;
	}

	public Map<Item, Integer> contents() {
		Map<Item, Integer> contents = new LinkedHashMap<>();
		for (int i = 0; i < PLACES; i++) if (!machine.getItem(i).isEmpty()) contents.merge(machine.getItem(i).getItem(), machine.getItem(i).getCount(), Integer::sum);
		return contents;
	}

	@Override
	protected boolean accepts(int place, ItemStack stack) {
		return percent() == 0 && place(stack.getItem()) == place && StarCrucibleBlockEntity.FORGE.accepts(contents(), stack.getItem());
	}

	@Override
	protected int most(int place, ItemStack stack) {
		return StarCrucibleBlockEntity.FORGE.all().stream().mapToInt(work -> work.cost().getOrDefault(stack.getItem(), 0)).max().orElse(0);
	}

	/** Nobody puts a hand in molten metal. */
	@Override
	protected boolean releases(int place) {
		return percent() == 0;
	}

	public int percent() {
		return data.get(PERCENT);
	}
}
