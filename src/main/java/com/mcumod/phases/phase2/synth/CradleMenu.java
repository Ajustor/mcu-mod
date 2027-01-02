package com.mcumod.phases.phase2.synth;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.StoneOrigin;
import com.mcumod.phases.stark.menu.MachineMenu;
import com.mcumod.phases.multiverse.Universes;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The body that lies there, and the stone on its forehead. */
public class CradleMenu extends MachineMenu {

	public static final MenuType<CradleMenu> TYPE = Registry.register(BuiltInRegistries.MENU, McuMod.id("cradle"), new MenuType<>(CradleMenu::new, FeatureFlags.VANILLA_SET));
	public static final int BODY = 0, STONE = 1, PLACES = 2, INVENTORY_Y = 122;

	private final Level level;

	/** Client side: filled by the server. */
	CradleMenu(int id, Inventory inventory) {
		this(id, inventory, new SimpleContainer(PLACES));
	}

	CradleMenu(int id, Inventory inventory, Container cradle) {
		super(TYPE, id, inventory, cradle, new SimpleContainerData(0), INVENTORY_Y, 20, 30, 50, 30);
		level = inventory.player.level();
	}

	public static void bootstrap() {
	}

	/** As its block says it. */
	public int content() {
		ItemStack body = machine.getItem(BODY);
		return body.isEmpty() ? CradleBlock.EMPTY : body.is(Phase2Items.ULTRON_BODY) ? CradleBlock.ULTRON : machine.getItem(STONE).isEmpty() ? CradleBlock.BODY : CradleBlock.STONE;
	}

	/** Only a stone of this universe wakes anybody here. */
	@Override
	protected boolean accepts(int place, ItemStack stack) {
		return place == BODY ? content() == CradleBlock.EMPTY && (stack.is(Phase2Items.VIBRANIUM_BODY) || stack.is(Phase2Items.ULTRON_BODY))
				: content() == CradleBlock.BODY && stack.is(Phase2Items.MIND_STONE) && StoneOrigin.of(stack) == Universes.of(level);
	}

	@Override
	protected int most(int place, ItemStack stack) {
		return 1;
	}

	/** The last thing put in comes out first. */
	@Override
	protected boolean releases(int place) {
		return place == STONE || content() != CradleBlock.STONE;
	}
}
